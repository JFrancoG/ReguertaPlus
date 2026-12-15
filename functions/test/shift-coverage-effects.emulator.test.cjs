"use strict";
const assert = require("node:assert/strict");
const {test, before, beforeEach, after} = require("node:test");
const {Firestore, Timestamp} = require("@google-cloud/firestore");
const {createProvisionalShiftCoverageStore} = require("../lib/shift-coverage-provisional-store.js");
const {createProvisionalCoverageEffectsWorker} = require("../lib/shift-coverage-effects-worker.js");
const {createFirestoreShiftCoverageEffectsWorker} = require("../lib/shift-coverage-effects-worker.js");
const {createShiftCoverageStore} = require("../lib/shift-coverage-store.js");
const {coverageSheetRow} = require("../lib/shift-coverage-effects.js");
const {createShiftSheetsConfig} = require("../lib/shift-sheets-config.js");
const {createShiftSheetsAdapter} = require("../lib/shift-sheets.js");
const {readShiftSheetsImport} = require("../lib/shift-sheets-import.js");
const {clone, content, setCell, sheetsService} = require("./shift-sheets-api-fixture.cjs");
const {materialize, initialTime, activeDigest} = require("./shift-coverage-fixture.cjs");
const enabled = Boolean(process.env.FIRESTORE_EMULATOR_HOST);
const run = (name, fn) => test(name, {skip: !enabled}, fn);
const root = "develop/plus-collections", projectId = "demo-reguerta-hu084-coverage";
const config = createShiftSheetsConfig({environment: "develop", workbooks: {develop: "coverage-rehearsal-book"}});
const members = ["a", "b", "c", "d", "e", "admin"].map((userId, i) =>
  ({userId, names: [`Member ${userId}`], phones: [`60000000${i}`], eligibleTypes: ["delivery", "market"]}));
let db, store, worker, sheets, tabs, now, sequence;
const ref = (collection, id) => db.doc(`${root}/${collection}/${id}`);
const read = async (collection, id) => (await ref(collection, id).get()).data();
const inbox = async () => (await db.collectionGroup("notificationInbox").get()).docs.map((d) => [d.ref.path, d.data()]);
const command = async (action, actor = "admin", extra = {}) => {
  const state = (await read("shiftCoverageCases", "case-1"))?.value;
  const shift = await read("shifts", extra.shiftId ?? state.shiftId);
  const value = {schemaVersion: 1, environment: "develop", caseId: "case-1", operationId: `effects-${++sequence}`,
    expectedRevision: state?.revision ?? 0, expectedShiftRevision: shift.documentRevision, action, ...extra};
  await store.execute(value, actor); return value;
};
const accept = async (type = "delivery") => {
  await command("open", "a", {shiftId: type === "delivery" ? "shift_delivery_20270901" : "shift_market_20270904",
    absentUserId: "a", reason: "Private reason must never reach notifications"});
  await command("offer", "admin", {userId: "d", reason: "Private arrangement", expiresAtMillis: now + 10_000});
  return command("accept", "d");
};
const sheet = (title) => sheets.state.sheets.find((s) => s.properties.title === title);
const currentRows = async () => (await db.collection(`${root}/shifts`).get()).docs.map((d) => coverageSheetRow(d.id, d.data()));
const sharedFixture = async (environment, publishedAt = initialTime - 1_000_000) => {
  const namespace = `${environment}/plus-collections`;
  await db.recursiveDelete(db.doc(namespace));
  const scoped = (collection, id) => db.doc(`${namespace}/${collection}/${id}`);
  const scopedConfig = createShiftSheetsConfig({environment, workbooks: {[environment]: `${environment}-shared-book`}});
  const api = sheetsService(scopedConfig.workbookId);
  await scoped("shiftPlanningState", "current").set({schemaVersion: 1, stateRevision: 1, writeEpoch: 1,
    maintenanceStatus: "open", activeRevision: "active-1", activeDigest, intakeBarrier: null, lastTransitionId: "initial"});
  for (const member of members) {
    await scoped("users", member.userId).set({roles: member.userId === "admin" ? ["admin", "member"] : ["member"],
      isActive: true, isCommonPurchaseManager: false, displayName: member.names[0], phoneNumber: member.phones[0], authUid: `auth-${member.userId}`});
    await scoped("authLinks", `auth-${member.userId}`).set({memberId: member.userId});
  }
  for (const [id, date, assigned, helper] of [
    ["shift_delivery_20270825", "2027-08-25", ["b"], "a"],
    ["shift_delivery_20270901", "2027-09-01", ["a"], "c"],
    ["shift_delivery_20270908", "2027-09-08", ["c"], "e"],
  ]) await scoped("shifts", id).set(materialize(id, "delivery", date, assigned, helper, 1, environment, publishedAt));
  for (const [weekKey, date] of [["2027-W34", "2027-08-25"], ["2027-W35", "2027-09-01"], ["2027-W36", "2027-09-08"]]) {
    await scoped("deliveryCalendar", weekKey).set({deliveryDate: Timestamp.fromDate(new Date(`${date}T00:00:00Z`))});
  }
  const rows = (await db.collection(`${namespace}/shifts`).get()).docs.map((d) => coverageSheetRow(d.id, d.data()));
  await createShiftSheetsAdapter({config: scopedConfig, sheets: api}).reconcile({operationId: "baseline", rows,
    generationRows: rows.map((r) => ({id: r.id, visibleDate: r.date,
      assignees: r.assignedUserIds.map((userId) => { const member = members.find((m) => m.userId === userId);
        return {userId, name: member.names[0], phone: member.phones[0]}; }),
      helper: r.helperUserId ? {userId: r.helperUserId, name: members.find((m) => m.userId === r.helperUserId).names[0]} : null})),
    authorizeMutation: async () => {}});
  const scopedTabs = api.state.sheets.map((sheet) => ({title: sheet.properties.title, type: "delivery",
    seasonStartYear: sheet.properties.title.includes("2026") ? 2026 : 2027, layout: "delivery_human",
    decorations: [{rowNumber: 1, cells: sheet.data[0].rowData[0].values.map((cell) => cell.userEnteredValue.stringValue)}]}));
  await scoped("shiftPlanningState", "sourcePolicy").set({environment, sync: {partitions:
    Object.fromEntries(["delivery", "market"].map((type) => [type, {workbookId: scopedConfig.workbookId,
      workbookRevision: "1", partitionKey: type, stateRevision: 1, epoch: 0, lease: null}]))}});
  await scoped("shiftPlanningState", "fixtureWorkerAdmission").set({enabled: true});
  const context = {environment, requireReady: async (tx) => {
    const state = await tx.get(scoped("shiftPlanningState", "fixtureWorkerAdmission"));
    if (state.data()?.enabled !== true) throw Object.assign(new Error("Fixture closed"), {code: "coverage_unavailable"});
  }};
  const sharedStore = createShiftCoverageStore({firestore: db, context, nowMillis: () => now, maximumOfferWindowMillis: 60_000});
  let next = 0;
  const execute = async (action, actor, extra = {}) => {
    const state = (await scoped("shiftCoverageCases", "shared-case").get()).data()?.value;
    const shift = (await scoped("shifts", "shift_delivery_20270901").get()).data();
    const command = {schemaVersion: 1, environment, caseId: "shared-case", operationId: `shared-${++next}`,
      expectedRevision: state?.revision ?? 0, expectedShiftRevision: shift.documentRevision, action, ...extra};
    await sharedStore.execute(command, {uid: `auth-${actor}`}); return command;
  };
  await execute("open", "a", {shiftId: "shift_delivery_20270901", absentUserId: "a", reason: "Private fixture absence"});
  await execute("offer", "admin", {userId: "d", reason: "Fixture agreement", expiresAtMillis: now + 10_000});
  const accepted = await execute("accept", "d");
  const sharedWorker = createFirestoreShiftCoverageEffectsWorker({firestore: db, context, config: scopedConfig,
    sheets: api, tabs: scopedTabs, readWorkbookVersion: async () => String(api.revision), nowMillis: () => now,
    leaseDurationMillis: 60_000});
  return {scoped, api, accepted, sharedWorker, context, config: scopedConfig, tabs: scopedTabs};
};
require("./shift-coverage-acceptance-reconciliation-cases.cjs")({
  run, sharedFixture, database: () => db, nowMillis: () => now, advance: (millis) => { now += millis; },
});

run("completion delivered out of order verifies one Sheets batch and admin recovers one rejected member push", async () => {
  const {createFirestoreShiftCoverageDelivery, createShiftCoverageDeliveryEventHandler} =
    require("../lib/shift-coverage-delivery.js");
  const {createFirestoreShiftCoverageService} = require("../lib/shift-coverage-live.js");
  const {executeShiftCoverageRequest} = require("../lib/shift-coverage-live-http.js");
  const {createFirebaseShiftCoverageNotificationTransport, createFirestoreShiftCoveragePushDispatcher} =
    require("../lib/shift-coverage-push.js");
  const {writeProof} = require("./shift-coverage-bootstrap-proof-fixture.cjs");
  const {SHIFT_COVERAGE_POLICY_REVISION: revision} = require("../lib/shift-coverage.js");
  const {createDevelopCoverageAdmission} = require("../lib/shift-coverage-activation.js");
  const {allows: operationalReady, participants} = createDevelopCoverageAdmission({SHIFT_COVERAGE_DEVELOP_ENABLED: "true",
    SHIFT_COVERAGE_DEVELOP_MEMBERS: JSON.stringify(["admin", "a", "b", "c", "d", "e"])});
  const environment = "develop";
  const {scoped, accepted, config, tabs, api} = await sharedFixture(environment);
  await scoped("shiftPlanningState", "sourcePolicy").set({
    coverage: {enabled: true, environment, policyRevision: revision,
      ratificationReference: "test assembly", maximumOfferWindowMillis: 60_000},
    creditLedger: {enabled: true, policyRevision: revision},
    deliverySpacing: {version: "hu089-delivery-spacing-v1"},
  }, {merge: true});
  await writeProof(db, environment, {uid: "auth-admin", memberId: "admin", now});
  await scoped("users", "d").collection("devices").doc("phone").set({fcmToken: "old-token"});
  const attemptedTokens = [], delivered = [];
  const deliveryFor = (context) => createFirestoreShiftCoverageDelivery({firestore: db, context,
    sheetsWorker: () => createFirestoreShiftCoverageEffectsWorker({firestore: db, context, config,
      sheets: api, tabs, readWorkbookVersion: async () => String(api.revision),
      nowMillis: () => now, leaseDurationMillis: 60_000}),
    push: createFirestoreShiftCoveragePushDispatcher({firestore: db, context, nowMillis: () => now,
      transport: createFirebaseShiftCoverageNotificationTransport({sendEachForMulticast: async (message) => {
        attemptedTokens.push(...message.tokens);
        if (message.tokens.includes("old-token")) return {successCount: 0, failureCount: 1,
          responses: [{success: false, error: {code: "messaging/registration-token-not-registered"}}]};
        delivered.push(message.data.eventId);
        return {successCount: 1, failureCount: 0, responses: [{success: true}]};
      }}, () => now)})});
  const service = createFirestoreShiftCoverageService({firestore: db, environment,
    operationalReady: operationalReady(environment), participants, nowMillis: () => now, effectDeliveryFor: deliveryFor});
  const call = (body, uid = "auth-admin") => executeShiftCoverageRequest({method: "POST", query: {},
    body: {schemaVersion: 1, environment, ...body}}, {verifyIdentity: async () => ({uid}),
    resolveEnvironment: async () => environment, serviceFor: () => service});
  const route = createShiftCoverageDeliveryEventHandler({firestore: db, operationalReady, deliveryFor, participants});
  const caseId = "shared-case", operationId = "member-completion";
  const shift = await scoped("shifts", "shift_delivery_20270901").get();
  now = shift.get("date").toMillis() + 1000;
  const complete = {action: "complete", operationId, caseId,
    expectedRevision: (await scoped("shiftCoverageCases", caseId).get()).get("value.revision"),
    expectedShiftRevision: shift.get("documentRevision")};
  const limited = new Set(["admin"]);
  const limitedService = createFirestoreShiftCoverageService({firestore: db, environment, operationalReady: true,
    participants: limited, nowMillis: () => now, effectDeliveryFor: deliveryFor});
  assert.equal((await limitedService.resolveAccess({uid: "auth-d"})).enabled, false);
  await assert.rejects(limitedService.execute({schemaVersion: 1, environment, ...complete}, {uid: "auth-admin"}),
    {code: "coverage_participant_out_of_scope"});
  assert.equal((await scoped("shiftCoverageOperations", operationId).get()).exists, false);
  const excludedEvent = createShiftCoverageDeliveryEventHandler({firestore: db, operationalReady,
    participants: limited, deliveryFor});
  const beforeExcluded = api.mutations.length;
  await excludedEvent({kind: "effect", environment, operationId: accepted.operationId});
  assert.equal(api.mutations.length, beforeExcluded);
  assert.equal((await call(complete)).replayed, false);
  assert.equal((await call(complete)).replayed, true);
  const before = api.mutations.length;
  api.loseAcknowledgement = true;
  const completionEvent = {kind: "effect", environment, operationId};
  await route(completionEvent);
  await route({kind: "effect", environment, operationId: accepted.operationId});
  await route(completionEvent);
  assert.equal(api.mutations.length, before + 1);
  const rows = api.state.sheets;
  assert.equal(content(rows.find((s) => s.properties.title === "turnos-reparto 2027-28"), 1, 1).stringValue, "Member d");
  assert.equal(content(rows.find((s) => s.properties.title === "turnos-reparto 2026-27"), 1, 5).stringValue, "Member d");
  const notices = scoped("users", "d").collection("notificationInbox");
  const userInbox = await notices.get();
  assert.equal(userInbox.size, 1);
  const [notice] = userInbox.docs;
  assert.equal(notice.get("coverageOperationId"), operationId);
  const inboxEvent = {kind: "inbox", environment, memberId: "d", eventId: notice.id, coverageOperationId: operationId};
  await excludedEvent(inboxEvent);
  assert.equal(attemptedTokens.length, 0);
  await route(inboxEvent);
  await route(inboxEvent);
  assert.deepEqual(attemptedTokens, ["old-token"]);
  const query = {action: "deliveryIncidents"};
  await assert.rejects(call(query, "auth-d"), {code: "coverage_actor_forbidden"});
  const incident = (await call(query)).incidents.find((item) => item.memberId === "d");
  assert.equal(incident.mode, "retryPush");
  await scoped("users", "d").collection("devices").doc("phone").update({fcmToken: "replacement"});
  const retry = {action: "retryDelivery", mode: incident.mode, effectOperationId: operationId, memberId: "d",
    eventId: notice.id, expectedAttemptId: incident.expectedAttemptId, operationId: "recover-member-push"};
  assert.equal((await call(retry)).state, "accepted");
  assert.equal((await call(retry)).replayed, true);
  await route(inboxEvent);
  assert.deepEqual(attemptedTokens, ["old-token", "replacement"]);
  assert.deepEqual(delivered, [notice.id]);
  assert.deepEqual((await notices.doc(notice.id).get()).updateTime, notice.updateTime);
  assert.equal((await notices.get()).size, 1);
  assert.equal((await scoped("shiftCoverageCredits", caseId).parent.get()).size, 1);
  assert.equal(api.mutations.length, before + 1);
  assert.equal((await call(query)).incidents.some((item) => item.memberId === "d"), false);
});

before(() => {
  if (!enabled) return;
  assert.equal(process.env.FIRESTORE_EMULATOR_HOST, "127.0.0.1:8798");
  assert.equal(process.env.GCLOUD_PROJECT, projectId);
  db = new Firestore({projectId, host: "127.0.0.1:8798", ssl: false});
  store = createProvisionalShiftCoverageStore({nowMillis: () => now, maximumOfferWindowMillis: 60_000});
});
after(async () => { if (worker) await worker.close(); if (store) await store.close(); if (db) await db.terminate(); });
beforeEach(async () => {
  if (!enabled) return;
  if (worker) await worker.close();
  assert.equal((await fetch(`http://127.0.0.1:8798/emulator/v1/projects/${projectId}/databases/(default)/documents`, {method: "DELETE"})).ok, true);
  now = initialTime; sequence = 0;
  await ref("shiftPlanningState", "current").set({schemaVersion: 1, stateRevision: 1, writeEpoch: 1,
    maintenanceStatus: "open", activeRevision: "active-1", activeDigest, intakeBarrier: null, lastTransitionId: "initial"});
  for (const member of members) await ref("users", member.userId).set({roles: member.userId === "admin" ? ["admin", "member"] : ["member"],
    isActive: true, isCommonPurchaseManager: false, displayName: member.names[0], phoneNumber: member.phones[0]});
  for (const [id, type, date, assigned, helper] of [
    ["shift_delivery_20270825", "delivery", "2027-08-25", ["b"], "a"],
    ["shift_delivery_20270901", "delivery", "2027-09-01", ["a"], "c"],
    ["shift_delivery_20270908", "delivery", "2027-09-08", ["c"], "e"],
    ["shift_market_20270904", "market", "2027-09-04", ["a", "b", "c"], null],
  ]) await ref("shifts", id).set(materialize(id, type, date, assigned, helper));
  for (const [weekKey, date] of [["2027-W34", "2027-08-25"], ["2027-W35", "2027-09-01"], ["2027-W36", "2027-09-08"]]) {
    await ref("deliveryCalendar", weekKey).set({deliveryDate: Timestamp.fromDate(new Date(`${date}T00:00:00Z`))});
  }
  const rows = await currentRows(); sheets = sheetsService(config.workbookId);
  assert.equal((await createShiftSheetsAdapter({config, sheets}).reconcile({operationId: "baseline", rows,
    generationRows: rows.map((r) => ({id: r.id, visibleDate: r.date,
      assignees: r.assignedUserIds.map((userId) => { const m = members.find((m) => m.userId === userId);
        return {userId, name: m.names[0], phone: m.phones[0]}; }),
      helper: r.helperUserId ? {userId: r.helperUserId, name: members.find((m) => m.userId === r.helperUserId).names[0]} : null})),
    authorizeMutation: async () => {}})).kind, "verified");
  tabs = sheets.state.sheets.map((s) => { const type = s.properties.title.includes("reparto") ? "delivery" : "market";
    return {title: s.properties.title, type, seasonStartYear: s.properties.title.includes("2026") ? 2026 : 2027,
      layout: `${type}_human`, decorations: [{rowNumber: 1, cells: s.data[0].rowData[0].values.map((c) => c.userEnteredValue.stringValue)}]}; });
  await ref("shiftPlanningState", "sourcePolicy").set({environment: "develop", sync: {partitions:
    Object.fromEntries(["delivery", "market"].map((type) => [type, {workbookId: config.workbookId,
      workbookRevision: "1", partitionKey: type, stateRevision: 1, epoch: 0, lease: null}]))}});
  worker = createProvisionalCoverageEffectsWorker({config, sheets, tabs,
    readWorkbookVersion: async () => String(sheets.revision), nowMillis: () => now});
});

run("atomic acceptance outbox projects cross-season helper and lead before releasing generic inbox exactly once", async () => {
  const before = await currentRows();
  setCell(sheet("turnos-reparto 2027-28"), 1, 3, {userEnteredValue: {formulaValue: "=1+2"}, note: "Keep note"});
  setCell(sheet("turnos-reparto 2027-28"), 1, 4, {userEnteredValue: {stringValue: "Bring crates"}});
  const preserved = clone(sheet("turnos-reparto 2027-28").data[0].rowData[1].values.slice(3, 5));
  const value = await accept();
  const effects = await read("shiftCoverageEffects", value.operationId);
  assert.equal(effects.value.changes.length, 2);
  assert.equal((await read("shiftCoverageOperations", value.operationId)).effectsDigest, effects.value.effectsDigest);
  assert.deepEqual(await inbox(), []);
  assert.deepEqual(await worker.drain(value.operationId), {state: "completed", replayed: false});
  assert.equal(content(sheet("turnos-reparto 2027-28"), 1, 1).stringValue, "Member d");
  assert.equal(content(sheet("turnos-reparto 2026-27"), 1, 5).stringValue, "Member d");
  assert.deepEqual(sheet("turnos-reparto 2027-28").data[0].rowData[1].values.slice(3, 5), preserved);
  const delivered = await inbox(); assert.equal(delivered.length, 4);
  assert.equal(JSON.stringify(delivered).includes("Private"), false);
  assert.equal((await db.collection(`${root}/notificationEvents`).get()).size, 0, "no dispatch trigger");
  assert.deepEqual((await currentRows()).map((r) => r.rotationOwnerUserIds), before.map((r) => r.rotationOwnerUserIds));
  assert.equal((await db.collection(`${root}/shiftCoverageCredits`).get()).size, 0);
  const mutations = sheets.mutations.length;
  assert.equal((await store.execute(value, "d")).replayed, true);
  assert.deepEqual(await worker.drain(value.operationId), {state: "completed", replayed: true});
  assert.deepEqual(await inbox(), delivered); assert.equal(sheets.mutations.length, mutations);
});

run("market replacement keeps three ordered distinct members, notes and readable import", async () => {
  setCell(sheet("turnos-mercado 2027-28"), 3, 2, {userEnteredValue: {formulaValue: "=7"}, note: "Keep"});
  const value = await accept("market"); await worker.drain(value.operationId);
  const market = sheet("turnos-mercado 2027-28");
  assert.deepEqual([2, 3, 4].map((i) => content(market, i, 0).stringValue), ["Member d", "Member b", "Member c"]);
  assert.equal(content(market, 3, 2).formulaValue, "=7");
  const observation = await readShiftSheetsImport({config, sheets, tabs, baseline: await currentRows(), members,
    deliveryCalendar: [{weekKey: "2027-W34", date: "2027-08-25"}, {weekKey: "2027-W35", date: "2027-09-01"}, {weekKey: "2027-W36", date: "2027-09-08"}],
    readWorkbookVersion: async () => "1"});
  assert.deepEqual(observation.assignments.find((r) => r.id === "shift_market_20270904").assignedUserIds, ["d", "b", "c"]);
  assert.deepEqual(observation.missingIds, []);
});

run("unknown acknowledgement freezes its shared submission and never retries I/O after expiry", async () => {
  const value = await accept(); sheets.loseAcknowledgement = true;
  sheets.onMutation = async () => { sheets.failRead = true; assert.deepEqual(await inbox(), []); };
  assert.deepEqual(await worker.drain(value.operationId), {state: "reconciliationRequired", replayed: false});
  const pending = await read("shiftCoverageEffects", value.operationId);
  const pointer = await read("shiftPlanningState", "sheetsSubmission");
  assert.ok(pending.submission); assert.ok(pointer.batch);
  assert.equal(pointer.operationId, value.operationId); assert.equal(pointer.evidence, null);
  assert.deepEqual(await inbox(), []); const count = sheets.mutations.length, reads = sheets.reads.length;
  sheets.failRead = false; sheets.onMutation = null; now += 120_000;
  assert.deepEqual(await worker.drain(value.operationId), {state: "reconciliationRequired", replayed: true});
  assert.deepEqual(await worker.inspect(value.operationId), {state: "reconciliationRequired", replayed: true});
  assert.equal(sheets.mutations.length, count); assert.equal(sheets.reads.length, reads);
  assert.deepEqual(await read("shiftPlanningState", "sheetsSubmission"), pointer);
  assert.deepEqual((await read("shiftCoverageEffects", value.operationId)).submission, pending.submission);
});

run("manual replacement conflicts preserve workbook and withhold inbox", async () => {
  const value = await accept();
  setCell(sheet("turnos-reparto 2027-28"), 1, 1, {userEnteredValue: {stringValue: "Member e"}});
  setCell(sheet("turnos-reparto 2027-28"), 1, 2, {userEnteredValue: {stringValue: members.find((m) => m.userId === "e").phones[0]}});
  const before = clone(sheets.state), count = sheets.mutations.length;
  await assert.rejects(worker.drain(value.operationId), {code: "coverage_effects_manual_conflict"});
  assert.deepEqual(clone(sheets.state), before); assert.equal(sheets.mutations.length, count);
  assert.deepEqual(await inbox(), []); assert.equal(await read("shiftPlanningState", "sheetsSubmission"), undefined);
});

run("a legacy completion received first projects its acceptance and only releases current notices", async () => {
  const accepted = await accept();
  const caseRef = ref("shiftCoverageCases", "case-1");
  const {acceptanceOperationId, ...legacyCase} = (await caseRef.get()).data();
  assert.equal(acceptanceOperationId, accepted.operationId);
  await caseRef.set(legacyCase);
  now = Date.parse("2027-09-01T01:00:00Z");
  const complete = await command("complete");
  const outbox = await read("shiftCoverageEffects", complete.operationId);
  assert.equal(outbox.value.projectionOperationId, undefined);
  const before = sheets.mutations.length;
  assert.equal((await worker.drain(complete.operationId)).state, "completed");
  assert.equal(content(sheet("turnos-reparto 2027-28"), 1, 1).stringValue, "Member d");
  assert.equal((await worker.drain(accepted.operationId)).replayed, true);
  assert.equal((await worker.drain(complete.operationId)).replayed, true);
  assert.equal(sheets.mutations.length, before + 1);
  assert.deepEqual((await read("shiftCoverageEffects", accepted.operationId)).deliveredTo, []);
  const expected = outbox.value.notifications.map((n) => n.push.data.eventId).sort();
  assert.deepEqual((await inbox()).map(([path]) => path.split("/").pop()).sort(), expected);
});

run("an already notified historical completion repairs its unsent projection without rewriting inbox entries", async () => {
  const accepted = await accept();
  const caseRef = ref("shiftCoverageCases", "case-1");
  const {acceptanceOperationId, ...legacyCase} = (await caseRef.get()).data();
  assert.equal(acceptanceOperationId, accepted.operationId);
  await caseRef.set(legacyCase);
  now = Date.parse("2027-09-01T01:00:00Z");
  const complete = await command("complete");
  // Before the dependency was introduced the completion could release its
  // inbox and finish while its acceptance was still waiting for Sheets.
  const {releaseCoverageInbox} = require("../lib/shift-coverage-inbox.js");
  await db.runTransaction(async (tx) => {
    const effect = await tx.get(ref("shiftCoverageEffects", complete.operationId));
    const users = await tx.get(db.collection(root + "/users"));
    const deliveredTo = releaseCoverageInbox({db, tx, users, value: effect.get("value"), now});
    tx.update(effect.ref, {state: "completed", completedAt: Timestamp.fromMillis(now), projection: null, deliveredTo});
  });
  const notifications = async () => (await db.collectionGroup("notificationInbox").get()).docs
    .map((doc) => [doc.ref.path, doc.updateTime]);
  const delivered = await notifications(); assert.equal(delivered.length, 2);
  const {createFirestoreShiftCoveragePushDispatcher} = require("../lib/shift-coverage-push.js");
  const completion = ref("shiftCoverageEffects", complete.operationId);
  const notices = (await completion.get()).get("value.notifications");
  const eventId = (memberId) => notices.find((item) => item.userId === memberId).push.data.eventId;
  let sends = 0;
  const dispatcher = createFirestoreShiftCoveragePushDispatcher({firestore: db,
    context: {environment: "develop", requireReady: async () => {}}, nowMillis: () => now,
    transport: {submit: async () => { sends++; return {outcome: "accepted", acceptedTargetCount: 1}; }}});
  const push = completion.collection("pushes").doc("d");
  await ref("users", "d").collection("devices").doc("phone").set({fcmToken: "fixture-token"});
  await assert.rejects(dispatcher.submit("d", eventId("d")), {code: "coverage_effects_readback_required"});
  assert.equal((await push.get()).exists, false);
  const existing = completion.collection("pushes").doc("a");
  await existing.set({state: "accepted", eventId: eventId("a"), attemptId: "historical",
    result: {outcome: "accepted", acceptedTargetCount: 1}});
  const recorded = await existing.get();
  assert.deepEqual(await dispatcher.submit("a", eventId("a")), {state: "accepted", replayed: true});
  assert.deepEqual((await existing.get()).updateTime, recorded.updateTime);
  assert.equal(sends, 0);
  const before = sheets.mutations.length;
  assert.equal((await worker.drain(complete.operationId)).replayed, true);
  assert.equal((await worker.drain(complete.operationId)).replayed, true);
  assert.equal(sheets.mutations.length, before + 1);
  assert.deepEqual(await notifications(), delivered);
  assert.deepEqual(await dispatcher.submit("d", eventId("d")), {state: "accepted", replayed: false});
  assert.deepEqual(await dispatcher.submit("d", eventId("d")), {state: "accepted", replayed: true});
  assert.equal(sends, 1);
});

run("completion after a lost Sheets acknowledgement inspects the exact prior batch and releases its notice once", async () => {
  const accepted = await accept();
  const before = sheets.mutations.length;
  let stopped = false;
  const firstWorker = createFirestoreShiftCoverageEffectsWorker({config, sheets, tabs, firestore: db,
    context: {environment: "develop", requireReady: async () => {
      if (stopped) throw new Error("worker stopped after Sheets commit");
    }}, leaseDurationMillis: 60_000, readWorkbookVersion: async () => String(sheets.revision), nowMillis: () => now});
  sheets.loseAcknowledgement = true;
  sheets.onMutation = async () => { stopped = true; sheets.failRead = true; };
  await assert.rejects(firstWorker.drain(accepted.operationId), /worker stopped after Sheets commit/);
  assert.equal((await read("shiftCoverageEffects", accepted.operationId)).state, "pending");
  now = Date.parse("2027-09-01T01:00:00Z");
  const complete = await command("complete");
  assert.deepEqual(await inbox(), []);
  sheets.onMutation = null; sheets.failRead = false;
  const results = await Promise.all([worker.inspect(complete.operationId), worker.inspect(complete.operationId)]);
  assert.ok(results.every((result) => result.state === "completed"));
  assert.equal((await worker.drain(complete.operationId)).replayed, true);
  assert.equal(sheets.mutations.length, before + 1);
  const pointer = await read("shiftPlanningState", "sheetsSubmission");
  assert.equal(pointer.operationId, accepted.operationId);
  assert.equal(pointer.evidence.workbookRevision, String(sheets.revision));
  const outbox = await read("shiftCoverageEffects", complete.operationId);
  assert.equal(outbox.value.projectionOperationId, accepted.operationId);
  const expected = outbox.value.notifications.map((n) => n.push.data.eventId).sort();
  assert.deepEqual((await inbox()).map(([path]) => path.split("/").pop()).sort(), expected);
});

run("inspection of an unobserved recorded batch keeps the claim and completion notice pending", async () => {
  const accepted = await accept();
  sheets.rejectBeforeApply = true;
  assert.equal((await worker.drain(accepted.operationId)).state, "reconciliationRequired");
  now = Date.parse("2027-09-01T01:00:00Z");
  const complete = await command("complete");
  sheets.rejectBeforeApply = false;
  const writes = sheets.mutations.length, attempts = sheets.rejectedBatches;
  const pointer = await read("shiftPlanningState", "sheetsSubmission");
  for (const drain of [worker.inspect, worker.drain]) {
    assert.equal((await drain(complete.operationId)).state, "reconciliationRequired");
  }
  assert.equal(sheets.mutations.length, writes); assert.equal(sheets.rejectedBatches, attempts);
  assert.deepEqual(await read("shiftPlanningState", "sheetsSubmission"), pointer);
  assert.deepEqual(await inbox(), []);
});

run("source drift after ambiguous submission blocks re-preparation and notifications", async () => {
  const value = await accept(); sheets.onMutation = async () => { sheets.failRead = true; };
  await worker.drain(value.operationId); const pending = await read("shiftCoverageEffects", value.operationId);
  sheets.failRead = false; sheets.onMutation = null; const count = sheets.mutations.length;
  await ref("users", "d").update({isActive: false});
  assert.equal((await worker.drain(value.operationId)).state, "reconciliationRequired");
  assert.equal(sheets.mutations.length, count); assert.deepEqual(await inbox(), []);
  assert.deepEqual((await read("shiftCoverageEffects", value.operationId)).submission, pending.submission);
});

run("authority drift at external acknowledgement withholds inbox", async () => {
  const value = await accept();
  sheets.onMutation = async () => { await ref("shiftPlanningState", "current").update({stateRevision: 2, writeEpoch: 2}); };
  await assert.rejects(worker.drain(value.operationId), {code: "coverage_effects_authority_changed"});
  assert.deepEqual(await inbox(), []);
  assert.equal((await read("shiftCoverageEffects", value.operationId)).state, "pending");
});

run("expired and superseded offers do not notify; completion does not re-project or duplicate credit", async () => {
  await command("open", "a", {shiftId: "shift_delivery_20270901", absentUserId: "a", reason: "Unavailable"});
  const offer = await command("offer", "admin", {userId: "d", reason: "Agreement", expiresAtMillis: now + 10_000});
  now += 10_000;
  await assert.rejects(worker.drain(offer.operationId), {code: "coverage_effects_expired"});
  now -= 10_000; const accepted = await command("accept", "d");
  await assert.rejects(worker.drain(offer.operationId), {code: "coverage_effects_superseded"});
  await worker.drain(accepted.operationId); const count = sheets.mutations.length;
  now = Date.parse("2027-09-01T01:00:00Z"); const complete = await command("complete");
  const credit = await read("shiftCoverageCredits", "case-1");
  await worker.drain(complete.operationId); await worker.drain(complete.operationId);
  assert.deepEqual(await read("shiftCoverageCredits", "case-1"), credit); assert.equal(sheets.mutations.length, count);
  assert.equal((await read("shiftCoverageLedgerState", "delivery")).revision, 1);
});

run("inactive offer recipient is excluded and replay cannot duplicate the inbox", async () => {
  await command("open", "a", {shiftId: "shift_delivery_20270901", absentUserId: "a", reason: "Unavailable"});
  const offer = await command("offer", "admin", {userId: "d", reason: "Agreement", expiresAtMillis: now + 10_000});
  await ref("users", "d").update({isActive: false});
  assert.equal((await worker.drain(offer.operationId)).state, "completed"); assert.deepEqual(await inbox(), []);
});

run("concurrent notification-only drains create one generic inbox entry", async () => {
  await command("open", "a", {shiftId: "shift_delivery_20270901", absentUserId: "a", reason: "Unavailable"});
  const offer = await command("offer", "admin", {userId: "d", reason: "Agreement", expiresAtMillis: now + 10_000});
  const results = await Promise.all([worker.drain(offer.operationId), worker.drain(offer.operationId)]);
  assert.ok(results.every((r) => r.state === "completed")); assert.equal((await inbox()).length, 1);
  assert.equal(results.filter((r) => r.replayed).length, 1); assert.equal(sheets.mutations.length, 1);
});

run("tampered receipt and reserved workbook stop before external effects", async () => {
  const value = await accept();
  await ref("shiftPlanningState", "sheetsSubmission").set({operationId: "other-operation"});
  await assert.rejects(worker.drain(value.operationId), {code: "invalid_planning_sync_command"});
  await ref("shiftPlanningState", "sheetsSubmission").delete();
  await ref("shiftCoverageOperations", value.operationId).update({effectsDigest: "forged"});
  await assert.rejects(worker.drain(value.operationId), {code: "coverage_effects_changed"});
  assert.equal(sheets.mutations.length, 1); assert.deepEqual(await inbox(), []);
});

run("an unresolved HU-083 import reservation blocks coverage before Sheets I/O", async () => {
  const value = await accept();
  const {createShiftPlanningDigest: digest} = require("../lib/shift-planning-digest.js");
  const pointer = {schemaVersion: 1, kind: "importWriteBack", environment: "develop", workbookId: config.workbookId,
    operationId: "sheets-import-prior", resultDigest: digest("result"), planDigest: digest("plan"),
    beforeWorkbookRevision: "1", batch: null, evidence: null};
  await ref("shiftPlanningState", "sheetsSubmission").set(pointer);
  const reads = sheets.reads.length;
  await assert.rejects(worker.drain(value.operationId), {code: "coverage_effects_workbook_reserved"});
  assert.equal(sheets.mutations.length, 1); assert.equal(sheets.reads.length, reads);
  assert.deepEqual(await read("shiftPlanningState", "sheetsSubmission"), pointer);
});

test("effects worker rejects any workbook outside the fixed local rehearsal", () => {
  assert.throws(() => createProvisionalCoverageEffectsWorker({config: {...config, workbookId: "shared-book"}}),
    {code: "coverage_effects_local_workbook_required"});
});

run("manual helper edits and ambiguous new labels stop before overwriting human cells", async () => {
  const value = await accept();
  setCell(sheet("turnos-reparto 2026-27"), 1, 5, {userEnteredValue: {stringValue: "Member e"}});
  await assert.rejects(worker.drain(value.operationId), {code: "coverage_effects_manual_conflict"});
  assert.equal(content(sheet("turnos-reparto 2026-27"), 1, 5).stringValue, "Member e");
  setCell(sheet("turnos-reparto 2026-27"), 1, 5, {userEnteredValue: {stringValue: "Member a"}});
  await ref("users", "e").update({displayName: "Member d"});
  await assert.rejects(worker.drain(value.operationId), /unknown or ambiguous/);
  assert.equal(sheets.mutations.length, 1); assert.deepEqual(await inbox(), []);
});

run("uncertain transport before apply retains the possible batch without resubmitting", async () => {
  const value = await accept(); sheets.rejectBeforeApply = true;
  assert.equal((await worker.drain(value.operationId)).state, "reconciliationRequired");
  const pending = await read("shiftCoverageEffects", value.operationId);
  assert.deepEqual(await inbox(), []); const count = sheets.mutations.length;
  sheets.rejectBeforeApply = false; now += 120_000;
  assert.equal((await worker.drain(value.operationId)).state, "reconciliationRequired");
  assert.equal(sheets.mutations.length, count);
  assert.deepEqual((await read("shiftCoverageEffects", value.operationId)).workbookSubmission, pending.workbookSubmission);
  assert.equal(content(sheet("turnos-reparto 2027-28"), 1, 1).stringValue, "Member a");
});

run("concurrent acceptance drains converge on the stored submission and one inbox per recipient", async () => {
  const value = await accept();
  const results = await Promise.all([worker.drain(value.operationId), worker.drain(value.operationId)]);
  assert.ok(results.every((r) => ["completed", "pending"].includes(r.state)));
  assert.equal((await worker.drain(value.operationId)).state, "completed");
  assert.equal((await inbox()).length, 4);
  assert.equal(content(sheet("turnos-reparto 2027-28"), 1, 1).stringValue, "Member d");
  assert.equal(content(sheet("turnos-reparto 2026-27"), 1, 5).stringValue, "Member d");
});

run("a recorded batch surviving a crash before I/O is inspect-only after TTL", async () => {
  const value = await accept(); sheets.rejectBeforeApply = true;
  await worker.drain(value.operationId);
  const receipt = (await read("shiftCoverageEffects", value.operationId)).workbookSubmission;
  assert.ok(receipt.batch);
  // The crash boundary leaves the durable batch but cannot leave a terminal
  // uncertainty state. Restore precisely that persisted intermediate state.
  await ref("shiftCoverageEffects", value.operationId).update({state: "pending"});
  sheets.rejectBeforeApply = false; now += 120_000;
  const count = sheets.mutations.length;
  assert.equal((await worker.drain(value.operationId)).state, "reconciliationRequired");
  assert.equal(sheets.mutations.length, count); assert.deepEqual(await inbox(), []);
  assert.deepEqual((await read("shiftCoverageEffects", value.operationId)).workbookSubmission, receipt);
});

run("a recorded batch surviving a crash after apply completes by inspection after TTL", async () => {
  const value = await accept(); sheets.onMutation = async () => { sheets.failRead = true; };
  await worker.drain(value.operationId);
  await ref("shiftCoverageEffects", value.operationId).update({state: "pending"});
  sheets.onMutation = null; sheets.failRead = false; now += 120_000;
  const count = sheets.mutations.length;
  assert.equal((await worker.drain(value.operationId)).state, "completed");
  assert.equal(sheets.mutations.length, count); assert.equal((await inbox()).length, 4);
  assert.ok((await read("shiftPlanningState", "sheetsSubmission")).evidence);
});

run("an expired pre-batch claim fences its paused worker after another drain takes ownership", async () => {
  const value = await accept(), originalGet = sheets.get;
  let release, signal;
  const paused = new Promise((resolve) => { signal = resolve; });
  const resume = new Promise((resolve) => { release = resolve; });
  let blocked = false;
  sheets.get = async (...args) => {
    const result = await originalGet(...args);
    const receipt = (await read("shiftCoverageEffects", value.operationId)).workbookSubmission;
    if (!blocked && args[0].ranges && receipt && !receipt.batch) { blocked = true; signal(); await resume; }
    return result;
  };
  const first = worker.drain(value.operationId);
  const firstResult = first.then(() => null, (error) => error);
  await paused;
  const oldEpoch = (await read("shiftPlanningState", "sourcePolicy")).sync.partitions.delivery.epoch;
  now += 120_000;
  assert.equal((await worker.drain(value.operationId)).state, "completed");
  release();
  assert.equal((await firstResult).code, "coverage_effects_lease_changed");
  assert.equal(sheets.mutations.length, 2);
  const partition = (await read("shiftPlanningState", "sourcePolicy")).sync.partitions.delivery;
  assert.ok(partition.epoch > oldEpoch); assert.equal(partition.lease, null);
  assert.equal((await inbox()).length, 4);
});

run("shared effects isolate real SDK namespaces and retain verified workbook receipts", async () => {
  for (const environment of ["develop", "production"]) {
    const fixture = await sharedFixture(environment);
    assert.equal((await fixture.sharedWorker.drain(fixture.accepted.operationId)).state, "completed");
    const pointer = (await fixture.scoped("shiftPlanningState", "sheetsSubmission").get()).data();
    assert.equal(pointer.kind, "coverageWriteBack"); assert.equal(pointer.environment, environment);
    assert.equal(pointer.workbookId, fixture.config.workbookId); assert.equal(pointer.evidence.workbookRevision, "2");
    const policy = (await fixture.scoped("shiftPlanningState", "sourcePolicy").get()).data();
    assert.equal(policy.sync.partitions.delivery.lease, null);
    assert.equal(policy.sync.partitions.delivery.workbookRevision, "2");
    assert.equal((await fixture.scoped("users", "d").collection("notificationInbox").get()).size, 1);
    assert.equal((await fixture.scoped("shiftCoverageProjectionState", "workbook").get()).exists, false);
  }
});

run("shared effects close before Sheets reads on readiness loss and reject another partition's lease", async () => {
  const fixture = await sharedFixture("production"), count = fixture.api.mutations.length, reads = fixture.api.reads.length;
  await fixture.scoped("shiftPlanningState", "fixtureWorkerAdmission").update({enabled: false});
  await assert.rejects(fixture.sharedWorker.drain(fixture.accepted.operationId), {code: "coverage_unavailable"});
  assert.equal(fixture.api.mutations.length, count); assert.equal(fixture.api.reads.length, reads);
  await fixture.scoped("shiftPlanningState", "fixtureWorkerAdmission").update({enabled: true});
  const policy = (await fixture.scoped("shiftPlanningState", "sourcePolicy").get()).data();
  policy.sync.partitions.market.lease = {ownerOperationId: "canonical-sync", leaseEpoch: 1, state: "claimed",
    acquiredAtMillis: now, deadlineAtMillis: now + 60_000};
  policy.sync.partitions.market.epoch = 1;
  await fixture.scoped("shiftPlanningState", "sourcePolicy").set(policy);
  await assert.rejects(fixture.sharedWorker.drain(fixture.accepted.operationId), {code: "coverage_effects_lease_changed"});
  assert.equal(fixture.api.mutations.length, count);
  assert.equal((await fixture.scoped("shiftPlanningState", "sheetsSubmission").get()).exists, false);
});

for (const type of ["delivery", "market"]) run(`delivered ${type} colleague reference grants only current minimal case projection`, async () => {
  await ref("users", "b").update({authUid: "auth-b"});
  await ref("authLinks", "auth-b").set({memberId: "b"});
  const value = await accept(type); await worker.drain(value.operationId);
  const entry = (await ref("users", "b").collection("notificationInbox").get()).docs[0];
  assert.ok(entry);
  const snapshot = await store.readClient({schemaVersion: 1, environment: "develop", action: "notification", eventId: entry.id}, {uid: "auth-b"});
  assert.equal(snapshot.cases[0].status, "accepted");
  assert.equal(snapshot.cases[0].administration, null);
  assert.equal(snapshot.cases[0].offer, null);
  assert.equal(snapshot.credits.length, 0);
  assert.equal(JSON.stringify(snapshot).includes("Private reason"), false);
  await ref("users", "b").update({isActive: false});
  await assert.rejects(store.readClient({schemaVersion: 1, environment: "develop", action: "notification", eventId: entry.id}, {uid: "auth-b"}));
});

const {createProvisionalCoveragePushDispatcher} = require("../lib/shift-coverage-push.js");
const {createFirebaseShiftPlanningNotificationTransport} = require("../lib/shift-planning-firebase-notification-transport.js");
const pushFixture = async (send, resolve) => {
  await command("open", "a", {shiftId: "shift_delivery_20270901", absentUserId: "a", reason: "Private reason"});
  const offered = await command("offer", "admin", {userId: "d", reason: "Private agreement", expiresAtMillis: now + 10_000});
  const eventId = (await read("shiftCoverageEffects", offered.operationId)).value.notifications[0].push.data.eventId;
  const dispatcher = createProvisionalCoveragePushDispatcher({nowMillis: () => now,
    resolveTargets: resolve ?? (async (memberId) => { assert.equal(memberId, "d"); return {fcmTokens: ["fake-d-token"], firebaseInstallationIds: []}; }),
    transport: createFirebaseShiftPlanningNotificationTransport({sendEachForMulticast: send}, () => now)});
  return {dispatcher, offered, eventId};
};
const acceptedPush = () => ({responses: [{success: true, messageId: "local-accepted"}], successCount: 1, failureCount: 0});

run("coverage dispatch requires verified inbox, sends generic SDK payload once and retains only destination digest", async () => {
  const messages = [];
  const {dispatcher, offered, eventId} = await pushFixture(async (message) => { messages.push(message); return acceptedPush(); });
  try {
    await assert.rejects(dispatcher.submit("d", eventId), {code: "coverage_notification_unavailable"});
    await worker.drain(offered.operationId);
    await assert.rejects(dispatcher.submit("c", eventId), {code: "coverage_notification_unavailable"});
    assert.deepEqual(await dispatcher.submit("d", eventId), {state: "accepted", replayed: false});
    assert.deepEqual(await dispatcher.submit("d", eventId), {state: "accepted", replayed: true});
    assert.equal(messages.length, 1);
    assert.equal(Buffer.byteLength(messages[0].apns.headers["apns-collapse-id"]), 64);
    assert.deepEqual(messages[0].data, {eventId, type: "shift_updated", target: "users"});
    assert.equal(messages[0].notification.title, "Turnos actualizados");
    assert.equal(messages[0].notification.body, "Consulta la aplicación para ver la información actualizada.");
    assert.equal(JSON.stringify(messages).includes("Private"), false);
    const receipt = (await ref("shiftCoverageEffects", offered.operationId).collection("pushes").doc("d").get()).data();
    assert.equal(receipt.result.acceptedTargetCount, 1);
    assert.equal(JSON.stringify(receipt).includes("fake-d-token"), false);
    assert.equal((await inbox()).length, 1);
  } finally { await dispatcher.close(); }
});

run("coverage uncertain acknowledgement and concurrent worker never cause automatic duplicate sends", async () => {
  let calls = 0, release, began;
  const entered = new Promise((resolve) => { began = resolve; });
  const suspended = new Promise((resolve) => { release = resolve; });
  const {dispatcher, offered, eventId} = await pushFixture(async () => {
    calls++; began(); await suspended; throw new Error("SDK acknowledgement lost");
  });
  try {
    await worker.drain(offered.operationId);
    const first = dispatcher.submit("d", eventId);
    await entered;
    assert.deepEqual(await dispatcher.submit("d", eventId), {state: "submitting", replayed: true});
    release();
    assert.deepEqual(await first, {state: "unknown", replayed: false});
    assert.deepEqual(await dispatcher.submit("d", eventId), {state: "unknown", replayed: true});
    assert.equal(calls, 1);
  } finally { release(); await dispatcher.close(); }
});

run("coverage destination lookup cannot race inactive membership or writer authority into a send", async () => {
  for (const drift of ["member", "writer"]) {
    let sends = 0;
    const {dispatcher, offered, eventId} = await pushFixture(async () => { sends++; return acceptedPush(); }, async () => {
      if (drift === "member") await ref("users", "d").update({isActive: false});
      else await ref("shiftPlanningState", "current").update({writeEpoch: 2});
      return {fcmTokens: ["fake-d-token"], firebaseInstallationIds: []};
    });
    try {
      await worker.drain(offered.operationId);
      await assert.rejects(dispatcher.submit("d", eventId));
      assert.equal(sends, 0);
      assert.equal((await ref("shiftCoverageEffects", offered.operationId).collection("pushes").get()).size, 0);
    } finally { await dispatcher.close(); }
    // The second branch uses a fresh case under the same preserved fixture.
    if (drift === "member") {
      await ref("users", "d").update({isActive: true});
      await command("cancel", "admin", {reason: "Fixture reset"});
      await ref("shiftCoverageCases", "case-1").delete();
    }
  }
});

run("expired coverage offer and absent destinations never submit to Messaging", async () => {
  let sends = 0;
  const {dispatcher, offered, eventId} = await pushFixture(async () => { sends++; return acceptedPush(); },
    async () => ({fcmTokens: [], firebaseInstallationIds: []}));
  try {
    await worker.drain(offered.operationId);
    assert.deepEqual(await dispatcher.submit("d", eventId), {state: "noTargets", replayed: false});
    now += 10_000;
    await assert.rejects(dispatcher.submit("d", eventId), {code: "coverage_push_stale"});
    assert.equal(sends, 0);
  } finally { await dispatcher.close(); }
});

run("coverage replay retains SDK outcome after destinations and case change", async () => {
  let lookups = 0, sends = 0;
  const {dispatcher, offered, eventId} = await pushFixture(async () => { sends++; return acceptedPush(); }, async () => {
    lookups++;
    return {fcmTokens: lookups === 1 ? ["fake-d-token"] : [], firebaseInstallationIds: []};
  });
  try {
    await worker.drain(offered.operationId);
    await dispatcher.submit("d", eventId);
    await command("accept", "d");
    assert.deepEqual(await dispatcher.submit("d", eventId), {state: "accepted", replayed: true});
    assert.equal(sends, 1);
    assert.equal(lookups, 1);
  } finally { await dispatcher.close(); }
});

const {createProvisionalCoverageRecovery} = require("../lib/shift-coverage-recovery.js");
const {scope: barrierScope, evidence: barrierEvidence} = require("./shift-planning-barrier-fixture.cjs");
const {createShiftPlanningTrustedIntakeBarrierCheckpoint: checkpoint,
  createShiftPlanningIntakeBarrierFailureClosureRecord: failureRecord} =
  require("../lib/shift-planning-trusted-intake-barrier-adapter.js");
const {createShiftPlanningDigest: recoveryDigest} = require("../lib/shift-planning-digest.js");

// Trusted control-plane simulation only. This fixture installs no IAM/Drive fence.
const prepareRecovery = async (operationId, options = {}) => {
  const recoveryId = options.recoveryId ?? "recover-1";
  const maintenance = await read("shiftPlanningState", "current");
  await ref("shiftPlanningState", "current").set({...maintenance, maintenanceStatus: "closed",
    stateRevision: maintenance.stateRevision + 1, writeEpoch: maintenance.writeEpoch + 1,
    intakeBarrier: {revision: "recovery-closed", digest: recoveryDigest("closed"), verifiedAtMillis: now}});
  let held, failed = null, controls = 0, readBacks = 0;
  const recovery = createProvisionalCoverageRecovery({config, sheets: {get: (...args) => sheets.get(...args)},
    readWorkbookVersion: async () => String(sheets.revision),
    nowMillis: () => now, controlPlane: {
      closeAndCollect: async () => { controls++; await options.onClose?.(); return held; },
      readBackClosed: async () => { readBacks++; await options.onReadBack?.(readBacks); return held; },
    }, failurePersistence: {
      readExistingFailure: async () => failed,
      retainFailureAndReadBack: async (request) => (failed = failureRecord(request, now)),
    }});
  try {
    const inspected = await recovery.inspect(operationId, "admin"), state = inspected.maintenance;
    const scope = barrierScope({transitionId: recoveryId, expectedAuthoritativeDigest: inspected.evidenceDigest,
      expectedStateRevision: state.stateRevision, expectedWriteEpoch: state.writeEpoch,
      expectedActiveRevision: state.activeRevision, expectedActiveDigest: state.activeDigest,
      expectedWorkbookFileId: config.workbookId, expectedWorkbookDigest: recoveryDigest(clone(sheets.state))});
    const payload = barrierEvidence().payload;
    const shiftTimes = (value) => {
      for (const [key, item] of Object.entries(value)) {
        if (item && typeof item === "object") shiftTimes(item);
        else if (key.endsWith("AtMillis")) value[key] += now - 520;
      }
    };
    shiftTimes(payload);
    payload.transition = {transitionId: recoveryId, expectedAuthoritativeDigest: inspected.evidenceDigest,
      expectedStateRevision: state.stateRevision, expectedWriteEpoch: state.writeEpoch,
      expectedActiveRevision: state.activeRevision, expectedActiveDigest: state.activeDigest};
    payload.workbook.fileId = config.workbookId;
    payload.workbook.digest = payload.workbook.readBackDigest = scope.expectedWorkbookDigest;
    options.mutateEvidence?.(payload, scope);
    held = checkpoint({scope, holdRevision: "local-held-1", evidence: {payload, digest: recoveryDigest(payload)}});
    const authorization = {schemaVersion: 1, actorId: "admin", evidenceDigest: inspected.evidenceDigest, scope};
    const auth = ref("shiftCoverageEffects", operationId).collection("recoveryAuthorizations").doc(recoveryId);
    await auth.set(authorization);
    return {recovery, auth, authorization, get failed() { return failed; }, get controls() { return controls; },
      run: (actorId = "admin") => recovery.reconcile(operationId, recoveryId, actorId)};
  } catch (error) { await recovery.close(); throw error; }
};
const ambiguousProjection = async () => {
  const value = await accept(); sheets.onMutation = async () => { sheets.failRead = true; };
  assert.equal((await worker.drain(value.operationId)).state, "reconciliationRequired");
  sheets.onMutation = null; sheets.failRead = false; return value;
};

run("controlled recovery of a completion waits for its frozen acceptance, then releases the notice exactly once", async () => {
  const accepted = await ambiguousProjection();
  now = Date.parse("2027-09-01T01:00:00Z");
  const complete = await command("complete");
  const count = sheets.mutations.length;
  let recovery = await prepareRecovery(complete.operationId, {recoveryId: "first-completion"});
  try {
    await assert.rejects(recovery.run(), {code: "coverage_effects_readback_required"});
    assert.deepEqual(await inbox(), []);
  } finally { await recovery.recovery.close(); }
  recovery = await prepareRecovery(accepted.operationId, {recoveryId: "accepted-rows"});
  try {
    const result = await recovery.run();
    assert.equal(result.state, "retired");
    assert.equal(result.projection.kind, "verified");
    assert.deepEqual(await inbox(), []);
  } finally { await recovery.recovery.close(); }
  recovery = await prepareRecovery(complete.operationId, {recoveryId: "completion-after-proof"});
  try {
    const result = await recovery.run();
    assert.equal(result.state, "completed");
    assert.deepEqual(await recovery.run(), {...result, replayed: true});
    assert.equal((await inbox()).length, 2);
    assert.equal(sheets.mutations.length, count);
  } finally { await recovery.recovery.close(); }
});

run("governed recovery verifies projection after writer and roster drift without another Sheets write", async () => {
  const value = await ambiguousProjection();
  await ref("users", "e").update({displayName: "Updated unrelated member"});
  const pending = await read("shiftCoverageEffects", value.operationId);
  const recovery = await prepareRecovery(value.operationId), rows = await currentRows(), count = sheets.mutations.length;
  try {
    const result = await recovery.run();
    assert.equal(result.state, "completed"); assert.equal(result.projection.kind, "verified");
    assert.equal(result.replayed, false); assert.equal((await inbox()).length, 4);
    assert.deepEqual(await currentRows(), rows); assert.equal(sheets.mutations.length, count);
    assert.equal((await db.collection(`${root}/shiftCoverageCredits`).get()).size, 0);
    assert.ok((await read("shiftPlanningState", "sheetsSubmission")).evidence);
    assert.equal((await read("shiftPlanningState", "sourcePolicy")).sync.partitions.delivery.lease, null);
    assert.deepEqual((await read("shiftCoverageEffects", value.operationId)).submission, pending.submission);
    assert.equal((await read("shiftPlanningState", "current")).maintenanceStatus, "closed");
    now += 1000;
    assert.deepEqual(await recovery.run(), {...result, replayed: true});
    assert.equal(recovery.controls, 1); assert.equal((await inbox()).length, 4);
    assert.equal((await worker.drain(value.operationId)).replayed, true);
  } finally { await recovery.recovery.close(); }
});

run("recovery preserves conflicting workbook and reservation and journals the closed failure", async () => {
  const value = await ambiguousProjection();
  setCell(sheet("turnos-reparto 2027-28"), 1, 1, {userEnteredValue: {stringValue: "Manual replacement"}});
  const recovery = await prepareRecovery(value.operationId);
  const before = clone(sheets.state), pending = await read("shiftCoverageEffects", value.operationId);
  try {
    await assert.rejects(recovery.run(), {code: "coverage_effects_readback_required"});
    assert.deepEqual(sheets.state, before); assert.deepEqual(await read("shiftCoverageEffects", value.operationId), pending);
    assert.equal((await read("shiftPlanningState", "sheetsSubmission")).operationId, value.operationId);
    assert.deepEqual(await inbox(), []); assert.equal(recovery.failed.phase, "operation");
    await assert.rejects(recovery.run(), {code: "coverage_recovery_barrier_failed"});
  } finally { await recovery.recovery.close(); }
});

run("recovery preserves push history and marks interrupted sends unknown without resending", async () => {
  const value = await accept(); await worker.drain(value.operationId);
  const effects = await read("shiftCoverageEffects", value.operationId), states = ["accepted", "unknown", "failed", "submitting"];
  for (const [i, userId] of effects.deliveredTo.entries()) {
    const intent = effects.value.notifications.find((n) => n.userId === userId);
    await ref("shiftCoverageEffects", value.operationId).collection("pushes").doc(userId).set({
      eventId: intent.push.data.eventId, attemptId: `interrupted-${i}`, state: states[i],
      sourceDigest: recoveryDigest("source"), targetsDigest: recoveryDigest("private-destinations"),
      startedAt: Timestamp.fromMillis(now - 1000),
      ...(states[i] === "submitting" ? {} : {result: {outcome: states[i]}, completedAt: Timestamp.fromMillis(now - 500)}),
    });
  }
  const recovery = await prepareRecovery(value.operationId), count = sheets.mutations.length, delivered = await inbox();
  try {
    const result = await recovery.run();
    assert.deepEqual(result.pushes.map((p) => p.disposition), ["accepted", "unknown", "failed", "unknown"]);
    assert.deepEqual(await inbox(), delivered); assert.equal(sheets.mutations.length, count);
    const interrupted = await ref("shiftCoverageEffects", value.operationId).collection("pushes").doc(effects.deliveredTo[3]).get();
    assert.equal(interrupted.data().state, "unknown"); assert.equal(interrupted.data().attemptId, "interrupted-3");
    assert.equal(interrupted.data().result.failureCode, "coverage_submission_interrupted");
    let sends = 0;
    const dispatcher = createProvisionalCoveragePushDispatcher({nowMillis: () => now,
      resolveTargets: async () => { throw Error("Must not resolve destinations"); },
      transport: {submit: async () => { sends++; return {outcome: "accepted"}; }}});
    try {
      for (const push of result.pushes) assert.equal((await dispatcher.submit(push.memberId, push.eventId)).replayed, true);
      assert.equal(sends, 0);
    } finally { await dispatcher.close(); }
  } finally { await recovery.recovery.close(); }
});

run("governed recovery keeps no-target receipts and binds an interrupted administrator retry to its own history", async () => {
  const accepted = await accept(); await worker.drain(accepted.operationId);
  const effect = ref("shiftCoverageEffects", accepted.operationId), data = (await effect.get()).data();
  const [withoutDevice, recipient] = data.deliveredTo;
  const push = (id) => effect.collection("pushes").doc(id);
  const eventId = (id) => data.value.notifications.find((n) => n.userId === id).push.data.eventId;
  const createdAt = Timestamp.fromMillis(now - 100);
  await push(withoutDevice).set({state: "noTargets", eventId: eventId(withoutDevice), attemptId: "no-device",
    startedAt: createdAt, completedAt: createdAt, result: {outcome: "noTargets"}});
  const commandId = "operator-push-retry", attemptId = "interrupted-retry";
  const submission = {state: "submitting", eventId: eventId(recipient), retryOperationId: commandId, attemptId,
    sourceDigest: recoveryDigest("source"), targetsDigest: recoveryDigest("destinations"), startedAt: createdAt};
  const previousAttempt = {eventId: eventId(recipient), attemptId: "rejected", state: "failed",
    result: {outcome: "failed", failureCode: "all_targets_rejected"}};
  const history = ref("shiftCoverageProjectionState", "pushRetries").collection("operations").doc(commandId);
  await push(recipient).set(submission);
  await history.set({...submission, operationId: commandId, actorUid: "admin-uid",
    commandDigest: recoveryDigest("administrative-intent"), previousAttempt});
  const untouched = await push(withoutDevice).get();
  const recovery = await prepareRecovery(accepted.operationId);
  try {
    const result = await recovery.run();
    assert.deepEqual(result.pushes.map((item) => item.disposition), ["noTargets", "unknown"]);
    const recorded = (await history.get()).data();
    assert.equal(recorded.state, "unknown"); assert.equal(recorded.result.failureCode, "coverage_submission_interrupted");
    assert.equal(recorded.attemptId, attemptId); assert.deepEqual(recorded.previousAttempt, previousAttempt);
    assert.equal((await push(recipient).get()).get("retryOperationId"), commandId);
    assert.ok((await push(withoutDevice).get()).updateTime.isEqual(untouched.updateTime));
    assert.equal((await recovery.run()).replayed, true);
  } finally { await recovery.recovery.close(); }
});

run("superseded notification-only effects retire without reopening old offers", async () => {
  await command("open", "a", {shiftId: "shift_delivery_20270901", absentUserId: "a", reason: "Unavailable"});
  const offer = await command("offer", "admin", {userId: "d", reason: "Agreement", expiresAtMillis: now + 10_000});
  await command("accept", "d"); const recovery = await prepareRecovery(offer.operationId);
  try {
    assert.equal((await recovery.run()).state, "retired"); assert.deepEqual(await inbox(), []);
    await assert.rejects(worker.drain(offer.operationId), {code: "coverage_effects_retired"});
    assert.equal((await read("shiftCoverageCases", "case-1")).value.status, "accepted");
  } finally { await recovery.recovery.close(); }
});

run("recovery requires backend allowlisting and the current active administrator", async () => {
  const value = await ambiguousProjection(), recovery = await prepareRecovery(value.operationId);
  try {
    await assert.rejects(recovery.run("a"), {code: "coverage_admin_required"});
    await recovery.auth.delete(); await assert.rejects(recovery.run(), {code: "coverage_recovery_authorization_required"});
    await recovery.auth.set({...recovery.authorization, evidenceDigest: recoveryDigest("forged")});
    await assert.rejects(recovery.run(), {code: "coverage_recovery_authorization_changed"});
    await recovery.auth.set(recovery.authorization); await ref("users", "admin").update({isActive: false});
    await assert.rejects(recovery.run(), {code: "coverage_admin_required"});
    assert.equal(recovery.controls, 0); assert.deepEqual(await inbox(), []);
  } finally { await recovery.recovery.close(); }
});

for (const [name, mutateEvidence] of [
  ["in-flight writers", (p) => { p.writerControls[0].inFlightWorkCount = 1; }],
  ["wrong workbook", (p, s) => { p.workbook.fileId = s.expectedWorkbookFileId = "another-workbook"; }],
]) run(`recovery rejects ${name} instead of trusting closed maintenance alone`, async () => {
  const value = await ambiguousProjection(); let recovery;
  try {
    await assert.rejects(async () => { recovery = await prepareRecovery(value.operationId, {mutateEvidence}); await recovery.run(); });
    assert.deepEqual(await inbox(), []);
    assert.equal((await read("shiftPlanningState", "sheetsSubmission")).operationId, value.operationId);
  } finally { if (recovery) await recovery.recovery.close(); }
});

run("recovery rejects stale barrier evidence and source drift during inspection", async () => {
  const value = await ambiguousProjection();
  const expired = await prepareRecovery(value.operationId, {onClose: async () => { now += 200; }});
  try { await assert.rejects(expired.run()); assert.deepEqual(await inbox(), []); }
  finally { await expired.recovery.close(); }
  const recovery = await prepareRecovery(value.operationId, {recoveryId: "recover-2"}), get = sheets.get;
  sheets.get = async (...args) => { const result = await get(...args); await ref("users", "d").update({isActive: false}); return result; };
  try {
    await assert.rejects(recovery.run(), {code: "coverage_recovery_authorization_changed"});
    assert.deepEqual(await inbox(), []); assert.equal((await read("shiftCoverageEffects", value.operationId)).state, "reconciliationRequired");
  } finally { sheets.get = get; await recovery.recovery.close(); }
});

run("concurrent recovery creates one receipt and one inbox release", async () => {
  const value = await ambiguousProjection(), recovery = await prepareRecovery(value.operationId);
  try {
    const results = await Promise.all([recovery.run(), recovery.run()]);
    assert.equal(results.filter((r) => r.replayed).length, 1);
    assert.equal((await ref("shiftCoverageEffects", value.operationId).collection("recoveries").get()).size, 1);
    assert.equal((await inbox()).length, 4);
  } finally { await recovery.recovery.close(); }
});

run("post-commit barrier failure retains result but does not report clean recovery on retry", async () => {
  const value = await ambiguousProjection();
  const recovery = await prepareRecovery(value.operationId, {onReadBack: async (index) => {
    if (index === 2) throw Error("Lost final control-plane response");
  }});
  try {
    await assert.rejects(recovery.run(), /Lost final control-plane response/);
    assert.equal((await inbox()).length, 4); assert.equal(recovery.failed.phase, "finalReadBack");
    await assert.rejects(recovery.run(), {code: "coverage_recovery_barrier_failed"});
    assert.equal((await ref("shiftCoverageEffects", value.operationId).collection("recoveries").get()).size, 1);
    assert.equal((await read("shiftPlanningState", "current")).maintenanceStatus, "closed");
  } finally { await recovery.recovery.close(); }
});

run("recovery never releases a projection reservation when canonical assignments have moved on", async () => {
  const value = await ambiguousProjection();
  await ref("shifts", "shift_delivery_20270901").set(materialize("shift_delivery_20270901", "delivery", "2027-09-01", ["e"], "c"));
  const recovery = await prepareRecovery(value.operationId), count = sheets.mutations.length;
  try {
    await assert.rejects(recovery.run(), {code: "coverage_effects_source_changed"});
    assert.equal(sheets.mutations.length, count); assert.deepEqual(await inbox(), []);
    assert.equal((await read("shiftPlanningState", "sheetsSubmission")).operationId, value.operationId);
  } finally { await recovery.recovery.close(); }
});

run("authorization revoked during workbook inspection rejects before inbox or receipt writes", async () => {
  const value = await ambiguousProjection(), recovery = await prepareRecovery(value.operationId), get = sheets.get;
  sheets.get = async (...args) => { const result = await get(...args); await recovery.auth.delete(); return result; };
  try {
    await assert.rejects(recovery.run(), {code: "coverage_recovery_authorization_changed"});
    assert.deepEqual(await inbox(), []);
    assert.equal((await ref("shiftCoverageEffects", value.operationId).collection("recoveries").get()).size, 0);
  } finally { sheets.get = get; await recovery.recovery.close(); }
});

run("malformed terminal push evidence cannot turn an unknown result into accepted", async () => {
  const value = await accept(); await worker.drain(value.operationId);
  const effect = await read("shiftCoverageEffects", value.operationId), intent = effect.value.notifications[0];
  await ref("shiftCoverageEffects", value.operationId).collection("pushes").doc(intent.userId).set({
    eventId: intent.push.data.eventId, attemptId: "bad-terminal", state: "accepted", result: {outcome: "unknown"},
    startedAt: Timestamp.fromMillis(now - 500), completedAt: Timestamp.fromMillis(now),
  });
  await assert.rejects(prepareRecovery(value.operationId), {code: "coverage_recovery_push_changed"});
});

run("recovery reports recipients without submissions but does not dispatch them", async () => {
  const value = await accept(); await worker.drain(value.operationId);
  const effect = await read("shiftCoverageEffects", value.operationId), recovery = await prepareRecovery(value.operationId);
  try {
    const result = await recovery.run();
    assert.deepEqual(result.pushes, []); assert.deepEqual(result.unsubmittedMemberIds, effect.deliveredTo);
    assert.equal((await ref("shiftCoverageEffects", value.operationId).collection("pushes").get()).size, 0);
  } finally { await recovery.recovery.close(); }
});
