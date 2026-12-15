"use strict";

const assert = require("node:assert/strict");
const {createHash} = require("node:crypto");
const {FILE, PARENT, OWNER} = require("./develop-original-writer-provider.cjs");
const {createShiftPlanningDigest: digest} = require("../lib/shift-planning-digest.js");
const {verifyCoverageWorkbookScope} = require("../lib/shift-coverage-workbook-fence.js");
const {createCoverageWorkbookFenceController} = require("../lib/shift-coverage-workbook-fence-controller.js");
const {runDevelopCoverageAcceptanceOperator} = require("../lib/shift-coverage-acceptance-operator.js");
const {createShiftSheetsAdapter} = require("../lib/shift-sheets.js");
const {readShiftSheetsWorkerConfig} = require("../lib/shift-sheets-config.js");
const {createShiftSheetsWorkbookVersionReader} = require("../lib/shift-planning-sheets-consumer.js");

const PROJECT = "reguerta-9f27f";
const ROOT = "develop/plus-collections/shiftCoverageEffects";
const writeRoles = new Set(["owner", "organizer", "fileOrganizer", "writer"]);
const readRoles = new Set(["reader", "commenter"]);
const assertId = (value) => assert.match(value, /^[a-zA-Z0-9_-]{1,128}$/);
const instant = (value) => Number.isSafeInteger(value) ? value : Date.parse(value);
const present = (value) => typeof value === "string" && value.trim() === value && value.length > 0;
const missing = (code) => { throw Object.assign(new Error(code), {code}); };

// Keep principal-bearing reports private. A file view, including one capable of
// listing permissions, is not an owner's observation of file and parent.
function driveInventory(input, readAt) {
  const data = input.metadata ?? input;
  const {file, parent, filePermissions, parentPermissions} = data;
  assert.equal(file.id, FILE);
  assert.equal(file.mimeType, "application/vnd.google-apps.spreadsheet");
  assert.equal(file.trashed, false);
  assert.match(file.version, /^\d+$/);
  const fromOwner = input.mode !== "reader" && file.owners?.length === 1 &&
    file.owners[0].emailAddress === OWNER && file.owners[0].me === true;
  if (input.environment !== undefined) assert.equal(input.environment, "develop");
  if (input.mode !== undefined) assert.ok(["owner", "reader"].includes(input.mode));
  let ownerView = false;
  if (fromOwner && parent && Array.isArray(parentPermissions)) {
    assert.deepEqual(file.parents, [PARENT]);
    assert.equal(parent.id, PARENT);
    assert.equal(parent.mimeType, "application/vnd.google-apps.folder");
    assert.equal(parent.trashed, false);
    assert.ok(!file.driveId && !parent.driveId);
    assert.ok(parent.owners?.some((o) => o.me === true && o.emailAddress === OWNER));
    ownerView = true;
  }
  const writers = [];
  const unresolved = [];
  const principals = [];
  function readPermissions(entries, on) {
    assert.ok(Array.isArray(entries));
    const ids = new Set();
    for (const permission of entries) {
      assert.ok(present(permission.id) && !ids.has(permission.id));
      ids.add(permission.id);
      if (permission.deleted) continue;
      const {role, type} = permission;
      if (!(writeRoles.has(role) || readRoles.has(role))) unresolved.push(on + ":unknown-role");
      if (permission.pendingOwner) unresolved.push(on + ":pending-owner");
      const email = permission.emailAddress?.toLowerCase() ?? null;
      const principal = {on, id: permission.id, type, role, email,
        expiration: permission.expirationTime ?? null, pendingOwner: permission.pendingOwner === true,
        permissionDetails: permission.permissionDetails ?? []};
      principals.push(principal);
      if (!writeRoles.has(role)) continue;
      writers.push(principal);
      if (type !== "user" || !email) unresolved.push(on + ":non-individual-writer");
    }
  }
  readPermissions(filePermissions, "file");
  if (parent && Array.isArray(parentPermissions)) readPermissions(parentPermissions, "parent");
  if (ownerView) {
    for (const on of ["file", "parent"]) {
      const owners = writers.filter((entry) => entry.on === on && entry.role === "owner");
      assert.equal(owners.length, 1);
      assert.equal(owners[0].email, OWNER);
      assert.equal(owners[0].id, file.owners[0].permissionId);
    }
  }
  const sharing = {};
  for (const [on, resource] of [["file", file], ["parent", parent]]) {
    const observed = input.sharing?.[on] ?? resource;
    if (input.sharing?.[on]) {
      assert.equal(observed.id, resource?.id);
      // The parent directory can change for unrelated files. Only its owner and
      // sharing authority are bound. The book version must match the ACL read.
      if (on === "file") assert.equal(observed.version, file.version);
    }
    sharing[on] = {writersCanShare: observed?.writersCanShare ?? null};
    if (typeof sharing[on].writersCanShare !== "boolean") unresolved.push(on + ":sharing-authority-unknown");
  }
  const byPrincipal = (a, b) => (a.on + "/" + a.id).localeCompare(b.on + "/" + b.id, "en");
  return {observedAt: input.observedAt ?? readAt, ownerView, version: file.version,
    sharing, writers: writers.sort(byPrincipal), principals: principals.sort(byPrincipal),
    unresolved: [...new Set(unresolved)].sort()};
}

function completeGlobalList(list, kind) {
  return list?.kind === kind && list.read === true && list.exhausted === true &&
    Number.isSafeInteger(list.pages) && list.pages > 0 && list.complete === true && Array.isArray(list.unreachable) &&
    !list.unreachable.length && Number.isSafeInteger(list.total) && list.total >= 0 &&
    Array.isArray(list.resources) && list.resources.length === list.total &&
    list.resources.every((row) => present(row.name) && present(row.location) && present(row.runtimeAccount)) &&
    new Set(list.resources.map(runKey)).size === list.total;
}
const runKey = (row) => row.location + "/" + row.name.slice(row.name.lastIndexOf("/") + 1);

function serviceInventory(input) {
  assert.equal(input.schemaVersion, 1);
  assert.equal(input.kind, "develop-workbook-services-iam-inventory");
  assert.equal(input.projectId, PROJECT);
  assert.equal(input.readOnly, true);
  assert.equal(input.releaseAllowed, false);
  assert.equal(input.workbookHash, createHash("sha256").update(FILE).digest("hex"));
  assert.ok(Array.isArray(input.functions.resources));
  const services = input.functions.resources.map((resource) => {
    assert.ok(present(resource.name) && present(resource.location));
    assert.ok([true, false, null].includes(resource.bookMatch));
    return {name: resource.name, location: resource.location,
      runtimeAccount: resource.runtimeAccount?.toLowerCase() ?? null,
      route: resource.route ?? null, bookMatch: resource.bookMatch,
      revision: resource.revision ?? null, sourceGeneration: resource.sourceGeneration ?? null,
      secretBookSetting: resource.usesSecretWorkbookSetting === true, trigger: resource.trigger ?? null};
  }).sort((a, b) => (a.location + a.name).localeCompare(b.location + b.name, "en"));
  const {identities, projectIam, eventarc, run} = input;
  const incomplete = [];
  if (!input.functions.complete) incomplete.push("function-inventory");
  if (!projectIam?.read || !Array.isArray(projectIam.rolesUnread) || projectIam.rolesUnread.length) {
    incomplete.push("project-IAM-roles");
  }
  if (!Array.isArray(identities) || !identities.length || identities.some((account) =>
    !account.found || !account.policy?.read || !account.keys?.read)) incomplete.push("service-account-IAM");
  // A complete cross-region v1 result can cover a refused v2 region. Require
  // the full list and reconcile both surfaces. The selected services still
  // need a read of all revisions and all actively routed identities.
  const relevantAccounts = new Set(identities?.filter((entry) => entry.found).map((entry) => entry.email));
  const globalJobs = completeGlobalList(run?.globalJobs, "JobList");
  const globalServices = completeGlobalList(run?.globalServices, "ServiceList");
  const pools = completeGlobalList(run?.globalPools, "WorkerPoolList");
  const executions = completeGlobalList(run?.globalExecutions, "ExecutionList");
  if (!pools || !executions) incomplete.push("worker-pools-or-executions");
  const reportedServices = new Map((run?.services ?? []).map((row) => [runKey(row), row]));
  const agreement = run?.servicesAgreement;
  const servicesMatch = globalServices && agreement?.allV2NamesInV1 && agreement.matchedIdentity &&
    agreement.verifiedV1Count === run.globalServices.total && agreement.verifiedV2Count === run.serviceCount &&
    Array.isArray(agreement.supplementalRevisionsUnavailable) && !agreement.supplementalRevisionsUnavailable.length &&
    run.globalServices.total >= run.serviceCount &&
    [...reportedServices.values()].every((known) => run.globalServices.resources.some((row) =>
      runKey(row) === runKey(known) && row.runtimeAccount === known.runtimeAccount)) &&
    run.globalServices.resources.filter((row) => relevantAccounts.has(row.runtimeAccount))
      .every((row) => reportedServices.has(runKey(row)));
  const regionalServices = Array.isArray(run?.serviceRegionsUnavailable) &&
    run.serviceRegionsUnavailable.every((row) => row.read && Array.isArray(row.additionalRuntime) &&
      !row.additionalRuntime.length);
  const regionalJobs = run?.regionsRead && Array.isArray(run.jobListing) && run.jobListing.length === run.regionCount &&
    run.jobListing.every((row) => row.read);
  if (!run?.servicesRead || !(regionalServices || servicesMatch) || !(regionalJobs || globalJobs) ||
      !Array.isArray(run.services) || run.services.some((service) => !Array.isArray(service.revisions))) {
    incomplete.push("run-revisions-or-jobs");
  }
  if (!eventarc?.read || !Array.isArray(eventarc.unreachable) || eventarc.unreachable.length) {
    incomplete.push("eventarc");
  }
  // The native privilege snapshot is part of the binding, including revision
  // identities, traffic tags, impersonation, user-managed keys and regrants.
  const controlPlane = {identities: identities ?? null, projectIam: projectIam ?? null,
    serviceRegionsUnavailable: run?.serviceRegionsUnavailable ?? null, services: run?.services ?? null,
    jobs: run?.jobListing?.map((row) => ({location: row.location, read: row.read, jobs: row.jobs ?? null})) ?? null,
    globalServices: globalServices ? run.globalServices.resources.filter((row) =>
      reportedServices.has(runKey(row)) || relevantAccounts.has(row.runtimeAccount)) : null,
    globalJobs: globalJobs ? run.globalJobs.resources.filter((row) => relevantAccounts.has(row.runtimeAccount)) : null,
    pools: pools ? run.globalPools.resources.filter((row) => relevantAccounts.has(row.runtimeAccount)) : null,
    executions: executions ? run.globalExecutions.resources.filter((row) => relevantAccounts.has(row.runtimeAccount)) : null,
    triggerRegionsUnavailable: eventarc?.unreachable ?? null, triggers: eventarc?.targets ?? null,
    functionRegionsUnavailable: input.functions.unreachable ?? []};
  // The selected Run resources and Eventarc destinations are already scoped by
  // the native collector. Volatile counts of unrelated project resources are
  // excluded. A new function using an editor is selected at the Drive join.
  const nativeTopologyDigest = digest(controlPlane);
  return {observedAt: input.observedAt, services, nativeTopologyDigest, incomplete, globalJobs,
    globalServices: Boolean(servicesMatch), globalPools: pools, globalExecutions: executions, identityAccounts: [...relevantAccounts].sort(),
    limitations: input.limitations, missingFunctions: input.functions.missingWriterFunctions ?? []};
}

function drainInventory(input) {
  assert.equal(input.schemaVersion, 1);
  assert.equal(input.environment, "develop");
  assert.equal(input.projectId, PROJECT);
  assert.equal(input.workbookId, FILE);
  assert.equal(input.readOnly, true);
  for (const field of ["knownApplied", "observedPending", "unresolved"]) assert.ok(Array.isArray(input[field]));
  assert.ok(["complete", "unknown"].includes(input.historicalCompleteness));
  const pending = input.observedPending.filter((item) => {
    assert.ok(present(item.source) && present(item.kind) && Number.isSafeInteger(item.count) && item.count >= 0);
    return item.count > 0;
  });
  return {observedAt: input.observedAt, historicalCompleteness: input.historicalCompleteness,
    knownApplied: input.knownApplied, observedPending: pending, unresolved: input.unresolved};
}

function createDevelopWorkbookReadiness({readOwnerMetadata, readServicesIam, readDevelopWorkbookDrain,
  nowMillis = Date.now}) {
  async function inspect({operationId}) {
    assertId(operationId);
    const started = nowMillis();
    const request = {environment: "develop", projectId: PROJECT, workbookId: FILE, operationId};
    const readers = {
      drive: async () => driveInventory(await readOwnerMetadata(request), nowMillis()),
      cloud: async () => serviceInventory(await readServicesIam(request)),
      drain: async () => drainInventory(await readDevelopWorkbookDrain(request)),
    };
    const sources = {};
    const blockers = [];
    await Promise.all(Object.entries(readers).map(async ([name, read]) => {
      try {
        const value = await read();
        assert.ok(Number.isSafeInteger(instant(value.observedAt)));
        sources[name] = value;
      } catch (error) {
        const status = error?.httpStatus ?? error?.response?.status;
        sources[name] = {unavailable: true, httpStatus: Number.isInteger(status) ? status : null};
      }
    }));
    const ended = nowMillis();
    // Reports may deliberately use earlier private receipts for diagnosis. The
    // controller below requires each source to have observed this challenge.
    for (const [name, value] of Object.entries(sources)) {
      if (value.unavailable) blockers.push(name + ":source-unavailable");
      else if (instant(value.observedAt) < started || instant(value.observedAt) > ended) {
        blockers.push(name + ":fresh-read-required");
      }
    }
    const {drive, cloud, drain} = sources;
    if (!drive.unavailable) {
      if (!drive.ownerView) blockers.push("drive:owner-and-parent-required");
      blockers.push(...drive.unresolved.map((item) => "drive:" + item));
    }
    if (!cloud.unavailable) {
      blockers.push(...cloud.incomplete.map((item) => "cloud:unread-" + item));
      const accounts = drive.writers?.filter((entry) => entry.email?.endsWith(".gserviceaccount.com")) ?? [];
      if (accounts.some((entry) => !cloud.identityAccounts.includes(entry.email))) {
        blockers.push("cloud:editor-identity-unreviewed");
      }
    }
    if (!drain.unavailable) {
      if (drain.historicalCompleteness !== "complete" || drain.unresolved.length) {
        blockers.push("drain:unresolved-submissions");
      }
      if (drain.observedPending.length) blockers.push("drain:pending-submissions");
      if (!drain.knownApplied.some((item) => item.operationId === operationId)) {
        blockers.push("drain:original-application-unverified");
      }
    }
    const writerAccounts = new Set((drive.writers ?? []).map((p) => p.email).filter(Boolean));
    // Many read-only services share the same environment variables. Configuration
    // identifies the target, while the effective ACL or a reviewed write route
    // identifies services to account for. IAM and regrant paths stay in scope.
    const cloudRoutes = (cloud.services ?? []).filter((service) => service.route ||
      writerAccounts.has(service.runtimeAccount)).map((service) => ({...service,
        listedWriter: writerAccounts.has(service.runtimeAccount)}));
    const topologyDigest = drive.ownerView && !cloud.unavailable ? digest({environment: "develop",
      projectId: PROJECT, workbookId: FILE, permissions: drive.principals, sharing: drive.sharing,
      cloudRoutes, nativeTopologyDigest: cloud.nativeTopologyDigest}) : null;
    const preparationFindings = blockers.filter((reason) => !reason.endsWith(":fresh-read-required")).sort();
    const refreshAtExecution = blockers.filter((reason) => reason.endsWith(":fresh-read-required")).sort();
    return {schemaVersion: 1, topologyDigest, preparationFindings, refreshAtExecution, environment: "develop", projectId: PROJECT, workbookId: FILE,
      operationId, startedAt: new Date(started).toISOString(), observedAt: new Date(ended).toISOString(),
      sources, cloudRoutes, blockers: blockers.sort(), readOnly: true, releaseAllowed: false};
  }

  // Called by the separately installed authority. Inventory never constructs a
  // writer exclusion or substitutes for native control and settlement receipts.
  function connectProviders({operator, readBearerAuthorization, retained}) {
    const {firestore: db} = operator;
    assert.equal(db.projectId, PROJECT);
    assert.equal(db.databaseId, "(default)");
    assert.ok(!process.env.FIREBASE_AUTH_EMULATOR_HOST && !process.env.FIRESTORE_EMULATOR_HOST);
    const config = readShiftSheetsWorkerConfig("develop", operator.settings);
    assert.equal(config.workbookId, FILE);
    for (const method of ["readRetainedWriter", "readOwnerAgreement", "restoreGeneration"]) {
      if (typeof retained?.[method] !== "function") missing("native_writer_controls_unavailable");
    }
    const sheets = createShiftSheetsAdapter({config, sheets: {
      get: operator.sheets.get.bind(operator.sheets),
      batchUpdate: () => missing("read_only_sheets"),
    }});
    const version = createShiftSheetsWorkbookVersionReader({workbookId: FILE, files: operator.files});
    // The issuer passes one request object to all controls for a challenge.
    // Neither the next challenge nor another generation can reuse this capture.
    const samples = new WeakMap();
    const sample = (request) => {
      if (!samples.has(request)) samples.set(request, inspect(request.scope).then((report) => {
        if (report.blockers.length || !report.topologyDigest || nowMillis() - request.requestedAtMillis > 60000) {
          throw Object.assign(new Error("live_writer_inventory_incomplete"), {blockers: report.blockers});
        }
        const applied = report.sources.drain.knownApplied.find((entry) => entry.operationId === request.scope.operationId);
        if (applied?.projectionDigest !== request.scope.projectionDigest) missing("applied_projection_changed");
        return report;
      }));
      return samples.get(request);
    };
    const providers = {
      async approvedScope({actorId, operationId, recoveryId}) {
        const prepared = await runDevelopCoverageAcceptanceOperator(operator, await readBearerAuthorization(),
          {mode: "prepare", operationId, recoveryId});
        assert.equal(prepared.scope.actorId, actorId);
        const auth = await db.doc(prepared.authorizationPath).get();
        if (!auth.exists || digest(auth.data()) !== digest(prepared.authorization)) missing("exact_authorization_required");
        return prepared.scope;
      },
      async readWorkbookImage({scope}) {
        verifyCoverageWorkbookScope(scope);
        assert.equal(scope.workbookId, FILE);
        const record = await db.doc(ROOT + "/" + scope.operationId).get();
        const submission = record.get("submission");
        assert.equal(digest(submission), scope.submissionDigest);
        const before = await version();
        const result = await sheets.inspect(submission);
        const after = await version();
        assert.equal(before, after);
        assert.ok(BigInt(after) > BigInt(record.get("workbookSubmission.beforeWorkbookRevision")));
        assert.equal(result.kind, "verified");
        assert.equal(result.operationId, scope.operationId);
        assert.equal(result.projectionDigest, scope.projectionDigest);
        assert.equal(result.readBackDigest, scope.projectionDigest);
        return {workbookRevision: after, workbookDigest: result.readBackDigest};
      },
      async readRetainedWriter(request, writerId) {
        const [report, receipt] = await Promise.all([sample(request), retained.readRetainedWriter(request, writerId)]);
        // Read the binding from the independent holding system. Sending this
        // digest over as an argument and merely getting it echoed is not proof.
        const expected = {writerId, generation: request.generation,
          scopeDigest: digest(request.scope), topologyDigest: report.topologyDigest};
        if (!receipt?.binding || digest(receipt.binding) !== digest(expected) ||
            receipt.control?.writerId !== writerId) missing("held_writer_inventory_changed");
        const control = receipt.control;
        assert.match(control.controlDigest, /^shift-planning:v1:sha256:[a-f0-9]{64}$/);
        return {...control, controlDigest: digest({nativeControl: control.controlDigest, binding: expected})};
      },
      readOwnerAgreement: retained.readOwnerAgreement.bind(retained),
      restoreGeneration: retained.restoreGeneration.bind(retained),
    };
    return providers;
  }
  function connectController(installation) {
    return createCoverageWorkbookFenceController({firestore: installation.operator.firestore,
      privateKey: installation.privateKey, providers: connectProviders(installation), nowMillis});
  }
  return {inspect, connectController, connectProviders};
}

module.exports = {createDevelopWorkbookReadiness};
