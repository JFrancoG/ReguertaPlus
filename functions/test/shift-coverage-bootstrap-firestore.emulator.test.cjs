"use strict";
const assert = require("node:assert/strict");
const {test, before, beforeEach, after} = require("node:test");
const {Firestore} = require("@google-cloud/firestore");
const {createFirestoreShiftCoverageBootstrap, readVerifiedShiftCoverageBootstrap} =
  require("../lib/shift-coverage-bootstrap-firestore.js");
const {decodeShiftPlanningFirestoreDocument} = require("../lib/shift-planning-publication-contract.js");
const {createShiftPlanningDigest: digest} = require("../lib/shift-planning-digest.js");
const {scope: barrierScope, evidence: barrierEvidence} = require("./shift-planning-barrier-fixture.cjs");
const {createShiftPlanningTrustedIntakeBarrierCheckpoint: checkpoint,
  createShiftPlanningIntakeBarrierFailureClosureRecord: failureRecord} =
  require("../lib/shift-planning-trusted-intake-barrier-adapter.js");
const fixture = require("./shift-coverage-bootstrap-fixture.cjs");
const projectId = "demo-reguerta-hu084-coverage";
const enabled = process.env.GCLOUD_PROJECT === projectId && process.env.FIRESTORE_EMULATOR_HOST === "127.0.0.1:8798";
const run = (name, body) => test(name, {skip: !enabled}, body);
const identity = {uid: "bootstrap-admin", email: null, emailVerified: true};
let db, now;
const ref = (environment, path) => db.doc(`${environment}/plus-collections/${path}`);

before(() => {
  if (enabled) db = new Firestore({projectId, host: "127.0.0.1:8798", ssl: false});
});
after(async () => { if (db) await db.terminate(); });
beforeEach(async () => {
  if (!enabled) return;
  assert.equal((await fetch(`http://127.0.0.1:8798/emulator/v1/projects/${projectId}/databases/(default)/documents`,
    {method: "DELETE"})).ok, true);
  now = fixture.initialTime;
});

const seed = async (environment) => {
  for (const document of fixture.snapshot(environment).documents) {
    if (document.value !== null) await db.doc(document.path).set(decodeShiftPlanningFirestoreDocument(document.value));
  }
  await ref(environment, "users/admin").update({authUid: identity.uid});
  await ref(environment, `authLinks/${identity.uid}`).set({memberId: "admin"});
};

const governed = async (environment = "develop", options = {}) => {
  await seed(environment);
  await options.afterSeed?.();
  let held, failed = null, controls = 0, readBacks = 0;
  const service = createFirestoreShiftCoverageBootstrap({firestore: options.firestore ?? db, environment,
    nowMillis: () => now, controlPlane: {
      closeAndCollect: async () => { controls++; await options.onClose?.(); return held(); },
      readBackClosed: async () => { readBacks++; await options.onReadBack?.(readBacks);
        return held((payload) => options.mutateReadBackEvidence?.(payload, readBacks)); },
    }, failurePersistence: {
      readExistingFailure: async () => failed,
      retainFailureAndReadBack: async (request) => (failed = failureRecord(request, now)),
    }});
  const decision = fixture.decision(environment);
  const plan = await service.preview(decision);
  assert.deepEqual(plan.blockers, []);
  const state = (await ref(environment, "shiftPlanningState/current").get()).data();
  const scope = barrierScope({environment, transitionId: decision.operationId,
    expectedAuthoritativeDigest: plan.sourceDigest, expectedStateRevision: state.stateRevision,
    expectedWriteEpoch: state.writeEpoch, expectedActiveRevision: state.activeRevision, expectedActiveDigest: state.activeDigest,
    expectedWorkbookFileId: "coverage-rehearsal-book", expectedWorkbookRevision: "1"});
  const payload = barrierEvidence().payload;
  const shiftTimes = (value) => {
    for (const [key, item] of Object.entries(value)) {
      if (item && typeof item === "object") shiftTimes(item);
      else if (key.endsWith("AtMillis")) value[key] += now - 520;
    }
  };
  shiftTimes(payload);
  payload.environment = environment;
  payload.transition = {transitionId: decision.operationId, expectedAuthoritativeDigest: plan.sourceDigest,
    expectedStateRevision: state.stateRevision, expectedWriteEpoch: state.writeEpoch,
    expectedActiveRevision: state.activeRevision, expectedActiveDigest: state.activeDigest};
  payload.workbook.fileId = scope.expectedWorkbookFileId;
  payload.workbook.revision = payload.workbook.readBackRevision = "1";
  options.mutateEvidence?.(payload);
  held = (mutate) => {
    const observed = structuredClone(payload);
    mutate?.(observed);
    return checkpoint({scope, holdRevision: "bootstrap-local-held", evidence: {payload: observed, digest: digest(observed)}});
  };
  const request = {decision, expectedPlanDigest: plan.planDigest, identity, scope};
  return {service, request, plan, get controls() { return controls; }, get failed() { return failed; },
    apply: (overrides = {}) => service.apply({...request, ...overrides})};
};

const readProof = (environment) => db.runTransaction((tx) => readVerifiedShiftCoverageBootstrap(db, tx, environment));
const stableSources = async (environment) => {
  const root = `${environment}/plus-collections`;
  const result = [];
  for (const collection of ["users", "shifts", "shiftRotations", "shiftPlanningState"]) {
    const docs = await db.collection(`${root}/${collection}`).orderBy("__name__").get();
    result.push([collection, docs.docs.map((doc) => [doc.id, doc.data(), doc.updateTime])]);
  }
  return result;
};

run("SDK bootstrap isolates environments, creates exact private baseline atomically and preserves public sources", async () => {
  for (const environment of ["develop", "production"]) {
    const f = await governed(environment), before = await stableSources(environment);
    const inspected = await f.service.inspect();
    assert.equal(inspected.environment, environment);
    const result = await f.apply();
    assert.equal(result.state, "completed"); assert.equal(result.replayed, false);
    assert.deepEqual(await stableSources(environment), before);
    const receipt = await readProof(environment);
    assert.equal(receipt.planDigest, f.plan.planDigest); assert.equal(receipt.actor.memberId, "admin");
    const pointer = await ref(environment, "shiftCoverageMigrations/current").get();
    const operation = await ref(environment, `shiftCoverageMigrations/${f.request.decision.operationId}`).get();
    assert.ok(pointer.createTime.isEqual(operation.createTime));
    for (const type of ["delivery", "market"]) {
      assert.deepEqual((await ref(environment, `shiftCoverageLedgerState/${type}`).get()).data(), {revision: 0});
    }
    assert.equal((await db.collection(`${environment}/plus-collections/shiftCoverageCredits`).get()).size, 0);
    assert.equal((await db.collection(`${environment}/plus-collections/shiftCoverageReserves`).get()).size, 0);
    assert.equal((await ref(environment, "shiftMembershipState/admin").get()).data().value.revision, 1);
    assert.deepEqual(await f.apply(), {...result, replayed: true});
  }
});

run("baseline accepts an earlier eligibility commit and requires reconciliation after an unseen leave and return", async () => {
  const {captureShiftMembershipPlanningSource} = require("../lib/shift-membership-planning.js");
  const member = ref("develop", "users/a");
  const state = ref("develop", "shiftMembershipState/a");
  const {writeMembershipEligibility} = require("./shift-coverage-fixture.cjs");
  const transition = (active, reason) => writeMembershipEligibility(member, {isActive: active}, active, reason);
  const bootstrap = await governed("develop", {afterSeed: async () => {
    await transition(false);
    await transition(true, "excusedDeparture");
  }});
  await bootstrap.apply();
  assert.equal(Object.hasOwn((await state.get()).data().value, "eligibilityChangedAt"), false);
  const capture = () => db.runTransaction((tx) => captureShiftMembershipPlanningSource(db, tx));
  assert.equal((await capture()).records.length, 7);
  await transition(false);
  await transition(true, "excusedDeparture");
  await assert.rejects(capture(), {code: "membership_source_not_reconciled"});
});

run("exact replay retains later private history and still requires reciprocal current administrator", async () => {
  const f = await governed(); await f.apply();
  await ref("develop", "shiftCoverageLedgerState/delivery").update({revision: 3});
  const memberRef = ref("develop", "shiftMembershipState/admin"), original = (await memberRef.get()).data();
  const value = {...original.value, revision: 2};
  await memberRef.set({value, digest: digest(value)});
  assert.equal((await f.apply()).replayed, true);
  assert.equal((await ref("develop", "shiftCoverageLedgerState/delivery").get()).data().revision, 3);
  assert.equal((await memberRef.get()).data().value.revision, 2);
  await ref("develop", "users/admin").update({roles: ["member"]});
  await assert.rejects(f.apply(), {status: 403, code: "coverage_actor_forbidden"});
});

run("source query phantoms after preview reject every initial create", async () => {
  const f = await governed("production", {onClose: async () => {
    await ref("production", "users/late-phantom").set({isActive: true, roles: ["member"], isCommonPurchaseManager: false});
  }});
  await assert.rejects(f.apply(), {code: "coverage_bootstrap_plan_changed"});
  assert.equal((await ref("production", "shiftCoverageMigrations/current").get()).exists, false);
  assert.equal((await db.collection("production/plus-collections/shiftMembershipState").get()).size, 0);
  assert.equal((await ref("production", "shiftCoverageLedgerState/delivery").get()).exists, false);
  assert.equal(f.failed.phase, "operation");
});

run("rebound canonical identity after preflight cannot initialize under a different administrator", async () => {
  const f = await governed("develop", {onClose: async () => {
    await ref("develop", "users/other-admin").set({isActive: true, roles: ["member", "admin"],
      isCommonPurchaseManager: false, authUid: identity.uid});
    await ref("develop", `authLinks/${identity.uid}`).set({memberId: "other-admin"});
  }});
  await assert.rejects(f.apply(), {code: "coverage_session_changed"});
  assert.equal((await ref("develop", "shiftCoverageMigrations/current").get()).exists, false);
  assert.equal((await db.collection("develop/plus-collections/shiftMembershipState").get()).size, 0);
});

run("wrong scope, changed decision and a future cutoff stop before barrier or writes", async () => {
  const f = await governed();
  await assert.rejects(f.apply({scope: {...f.request.scope, expectedWriteEpoch: 99}}), {code: "coverage_bootstrap_scope_changed"});
  await assert.rejects(f.apply({decision: {...f.request.decision, confirmationReference: "Another intent"}}),
    {code: "coverage_bootstrap_plan_changed"});
  await assert.rejects(f.apply({decision: {...f.request.decision, effectiveAtMillis: now + 1}}),
    {code: "coverage_bootstrap_intent_invalid"});
  assert.equal(f.controls, 0);
  assert.equal((await ref("develop", "shiftCoverageMigrations/current").get()).exists, false);
});

run("a terminal workbook pointer from another book or typed environment cannot admit bootstrap", async () => {
  const f = await governed();
  const {coverageWorkbookSubmission} = require("./shift-coverage-fixture.cjs");
  for (const overrides of [{workbookId: "foreign-book"}, {environment: "production"}]) {
    const receipt = coverageWorkbookSubmission({now: now - 60_000, ...overrides});
    const projectionDigest = `shift-sheets:v1:sha256:${"a".repeat(64)}`;
    receipt.batch = {projectionDigest, requestDigest: `shift-sheets:v1:sha256:${"b".repeat(64)}`,
      submittedAt: fixture.Timestamp.fromMillis(now - 1)};
    receipt.evidence = {workbookRevision: "2", partitionDigest: digest({projectionDigest})};
    await ref("develop", "shiftPlanningState/sheetsSubmission").set(receipt);
    const blocked = await f.service.preview(f.request.decision);
    assert.ok(blocked.blockers.length > 0); assert.deepEqual(blocked.creates, []);
    await assert.rejects(f.apply(), {code: "coverage_bootstrap_plan_changed"});
  }
  assert.equal(f.controls, 0);
  assert.equal((await ref("develop", "shiftCoverageMigrations/current").get()).exists, false);
});

run("concurrent initialization commits one baseline and one immutable receipt", async () => {
  const f = await governed();
  const results = await Promise.all([f.apply(), f.apply()]);
  assert.equal(results.filter((result) => result.replayed).length, 1);
  assert.equal((await db.collection("develop/plus-collections/shiftCoverageMigrations").get()).size, 2);
  assert.deepEqual((await ref("develop", "shiftCoverageLedgerState/delivery").get()).data(), {revision: 0});
});

run("a lost Firestore acknowledgement resolves the committed proof without another business write", async () => {
  let armed = true;
  const sdk = new Proxy(db, {get(target, key) {
    if (key === "runTransaction") return async (...args) => {
      const result = await target.runTransaction(...args);
      if (armed && result?.state === "completed" && result.replayed === false) {
        armed = false; throw new Error("Injected lost commit acknowledgement");
      }
      return result;
    };
    const value = Reflect.get(target, key, target);
    return typeof value === "function" ? value.bind(target) : value;
  }});
  const f = await governed("production", {firestore: sdk});
  const result = await f.apply();
  assert.equal(result.replayed, true); assert.equal(f.failed, null);
  assert.equal((await db.collection("production/plus-collections/shiftCoverageMigrations").get()).size, 2);
  assert.ok(await readProof("production"));
});

run("rewritten or malformed bootstrap evidence closes readiness while SDK errors propagate", async () => {
  const f = await governed(); await f.apply();
  const pointerRef = ref("develop", "shiftCoverageMigrations/current");
  const pointer = (await pointerRef.get()).data();
  await pointerRef.set({...pointer, temporarilyChanged: true});
  await pointerRef.set(pointer);
  assert.equal(await readProof("develop"), null, "restoring fields after a real change does not restore the creation proof");
  await pointerRef.set({...pointer, unknown: true});
  assert.equal(await readProof("develop"), null);
  const failure = new Error("Injected SDK read failure");
  await assert.rejects(readVerifiedShiftCoverageBootstrap(db, {get: async () => { throw failure; }}, "develop"),
    (error) => error === failure);
});

run("in-flight writer evidence keeps the barrier closed and cannot create any baseline state", async () => {
  const f = await governed("develop", {mutateReadBackEvidence: (payload, index) => {
    if (index === 1) payload.writerControls[0].inFlightWorkCount = 1;
  }});
  await assert.rejects(f.apply());
  assert.equal((await ref("develop", "shiftCoverageMigrations/current").get()).exists, false);
  assert.equal((await ref("develop", "shiftCoverageLedgerState/delivery").get()).exists, false);
  assert.ok(f.failed);
  assert.equal(f.failed.phase, "initialReadBack");
});

run("lost final barrier read-back retains the committed baseline and prevents clean retry or restoration", async () => {
  const f = await governed("develop", {onReadBack: async (index) => {
    if (index === 2) throw new Error("Injected final control-plane acknowledgement loss");
  }});
  await assert.rejects(f.apply(), /Injected final control-plane acknowledgement loss/);
  const receipt = await readProof("develop");
  assert.ok(receipt); assert.equal(receipt.planDigest, f.plan.planDigest);
  assert.equal(f.failed.phase, "finalReadBack");
  const marker = await ref("develop", "shiftCoverageMigrations/current").get();
  assert.equal((await ref("develop", "shiftMembershipState/admin").get()).data().value.revision, 1);
  await ref("develop", "shiftCoverageLedgerState/delivery").update({revision: 8});
  await assert.rejects(f.apply());
  assert.equal((await ref("develop", "shiftCoverageLedgerState/delivery").get()).data().revision, 8);
  assert.deepEqual(await readProof("develop"), receipt);
  assert.ok((await ref("develop", "shiftCoverageMigrations/current").get()).updateTime.isEqual(marker.updateTime));
  assert.equal(f.controls, 1, "a durably failed held scope is not reopened by receipt replay");
});


const {developCoverageBootstrapAuthorityDigest} = require("../lib/shift-coverage-bootstrap-firestore.js");
const {createDevelopCoverageBootstrapHistoricalBarrierCheckpoint: historicalCheckpoint} =
  require("../lib/shift-planning-trusted-intake-barrier-adapter.js");
const historicalContract = require("../lib/shift-coverage-bootstrap-historical-risk.js");
const {coverageBootstrapHistoricalFixture} = require("./develop-coverage-bootstrap-historical-risk-fixture.cjs");

async function historicalBootstrap(t, {changePhase, seedSource, verifyIdentity, realPins = false} = {}) {
  assert.equal(db.projectId, "demo-reguerta-hu084-coverage");
  assert.equal(process.env.FIRESTORE_EMULATOR_HOST, "127.0.0.1:8798");
  const original = historicalContract.DEVELOP_COVERAGE_BOOTSTRAP_RISK_TARGET;
  t.after(() => { historicalContract.DEVELOP_COVERAGE_BOOTSTRAP_RISK_TARGET = original; });
  await seed("develop");
  now = 530;
  const stateRef = ref("develop", "shiftPlanningState/current");
  await stateRef.update({"intakeBarrier.verifiedAtMillis": 10, stateRevision: 1});
  const state = (await stateRef.get()).data();
  const policyRef = ref("develop", "shiftPlanningState/sourcePolicy");
  await policyRef.update({"sync.partitions.delivery.workbookRevision": "313", "sync.partitions.market.workbookRevision": "313"});
  const extra = db.batch();
  for (let i = 0; i < 41; i++) extra.create(ref("develop", "users/inactive-" + i), {isActive: false, roles: ["member"], isCommonPurchaseManager: false});
  await extra.commit();
  if (seedSource) await seedSource();
  let observed, held, failure = null;
  const phases = [];
  const controlPlane = {
    closeAndCollect: async () => held,
    readBackClosed: async () => held,
    readBackOwnerObservation: async () => { throw Error("Unexpected unbound owner read"); },
    readBackAdministratorObservation: async () => { throw Error("Unexpected unbound administrator read"); },
    readBackCooperativeObservation: async (scope, phase) => {
      assert.deepEqual(scope, observed.scope);
      phases.push(phase.phase);
      now++;
      const value = {checkpoint: held,
        ownerObservation: {...observed.evidence.payload.ownerObservation, observedAtMillis: now},
        administratorObservation: {...observed.evidence.payload.administratorObservation, observedAtMillis: now}};
      return changePhase ? await changePhase(value, phase) : value;
    },
  };
  const settings = {environment: "develop", barrierMode: "develop-coverage-initialization", firestore: db,
    nowMillis: () => now, controlPlane, verifyFirebaseOperatorIdentity: verifyIdentity ?? (async () => ({...identity})),
    failurePersistence: {readExistingFailure: async () => failure,
      retainFailureAndReadBack: async (request) => (failure = failureRecord(request, now))}};
  const service = createFirestoreShiftCoverageBootstrap(settings);
  const decision = {...fixture.decision(), operationId: original.operationId, effectiveAtMillis: 500};
  const plan = await service.preview(decision);
  assert.deepEqual(plan.blockers, []);
  assert.equal(plan.creates.length, 50);
  // Firestore assigns its own update times. Remap reviewed fixture pins only in this isolated
  // test process. The exported production contract admits no target override.
  const target = {...original, sourceDigest: plan.sourceDigest, decisionDigest: plan.decisionDigest,
    planDigest: plan.planDigest, workbookFileId: "coverage-rehearsal-book",
    authorityDigest: developCoverageBootstrapAuthorityDigest(plan)};
  const overrides = {transitionId: decision.operationId,
    expectedAuthoritativeDigest: target.authorityDigest, expectedStateRevision: state.stateRevision,
    expectedWriteEpoch: state.writeEpoch, expectedActiveRevision: state.activeRevision,
    expectedActiveDigest: state.activeDigest, expectedWorkbookFileId: target.workbookFileId,
    expectedWorkbookRevision: target.workbookRevision, expectedWorkbookDigest: target.workbookDigest};
  observed = coverageBootstrapHistoricalFixture(overrides, target, identity.uid);
  if (!realPins) historicalContract.DEVELOP_COVERAGE_BOOTSTRAP_RISK_TARGET = observed.riskTarget;
  if (!realPins) held = historicalCheckpoint({scope: observed.scope,
    holdRevision: "coverage-bootstrap-source-313", evidence: observed.evidence});
  const request = {decision, expectedPlanDigest: plan.planDigest, scope: observed.scope};
  return {service, request, plan, phases, settings, get failure() { return failure; }};
}

run("the dedicated Develop path verifies its reviewed 52-create commit and reopens neither maintenance nor other data", async (t) => {
  const f = await historicalBootstrap(t);
  const before = await stableSources("develop");
  const result = await f.service.apply(f.request);
  assert.equal(result.replayed, false);
  const receipt = await readProof("develop");
  assert.equal(receipt.schemaVersion, 2);
  assert.equal(receipt.sourceDigest, f.plan.sourceDigest);
  assert.equal(receipt.barrierAuthorization.authorityDigest, developCoverageBootstrapAuthorityDigest(f.plan));
  assert.equal(receipt.barrierAuthorization.riskDigest, f.request.scope.expectedHistoricalRiskDigest);
  assert.equal(receipt.receiptDigest, result.receiptDigest);
  assert.deepEqual(f.phases, ["initial", "final"]);
  const members = await db.collection("develop/plus-collections/shiftMembershipState").get();
  const ledgers = await db.collection("develop/plus-collections/shiftCoverageLedgerState").get();
  const marker = await ref("develop", "shiftCoverageMigrations/current").get();
  const operation = await ref("develop", "shiftCoverageMigrations/" + receipt.operationId).get();
  assert.deepEqual([members.size, ledgers.size], [48, 2]);
  for (const doc of [...members.docs, ...ledgers.docs, marker, operation]) {
    assert.ok(doc.createTime.isEqual(marker.createTime));
    assert.ok(doc.updateTime.isEqual(marker.createTime));
  }
  assert.deepEqual(await f.service.apply(f.request), {...result, replayed: true});
  assert.deepEqual(f.phases, ["initial", "final", "initial", "final"]);
  assert.deepEqual(await stableSources("develop"), before);
  assert.equal(f.failure, null);
});

run("the actual pinned target refuses a coherent emulator plan with different source versions", async (t) => {
  const f = await historicalBootstrap(t, {realPins: true});
  await assert.rejects(f.service.apply(f.request), {code: "coverage_bootstrap_barrier_mode_invalid"});
  assert.deepEqual(f.phases, []);
  assert.equal(await readProof("develop"), null);
});

run("a historical bootstrap rejects modes, another operation, foreign authority, wrong workbook and absent readers", async (t) => {
  const f = await historicalBootstrap(t);
  for (const delta of [{transitionId: "request-hu084-initial-attempt-15"}, {environment: "production"},
    {schemaVersion: 2, maintenanceMode: "owner-agreement"}, {expectedHistoricalRiskDigest: undefined},
    {expectedAuthoritativeDigest: f.plan.sourceDigest}, {expectedWorkbookRevision: "307"}]) {
    await assert.rejects(f.service.apply({...f.request, scope: {...f.request.scope, ...delta}}));
  }
  const strict = createFirestoreShiftCoverageBootstrap({...f.settings, barrierMode: undefined});
  await assert.rejects(strict.apply(f.request), {code: "coverage_bootstrap_barrier_mode_invalid"});
  for (const settings of [{environment: "production"}, {controlPlane: {...f.settings.controlPlane,
    readBackCooperativeObservation: undefined}}]) {
    assert.throws(() => createFirestoreShiftCoverageBootstrap({...f.settings, ...settings}),
      {code: "coverage_bootstrap_barrier_mode_invalid"});
  }
  await assert.rejects(f.service.apply({...f.request, identity}), {code: "coverage_bootstrap_identity_must_be_authenticated"});
  assert.deepEqual(f.phases, []);
  assert.equal(await readProof("develop"), null);
});

run("missing fresh cooperation stops before any create and persists the new closure", async (t) => {
  const f = await historicalBootstrap(t, {changePhase: (value) => ({...value, administratorObservation: null})});
  await assert.rejects(f.service.apply(f.request));
  assert.equal(await readProof("develop"), null);
  assert.equal(f.failure.schemaVersion, 3);
});

run("an unrelated rewritten source, even with identical fields, prevents afterimage certification", async (t) => {
  const f = await historicalBootstrap(t);
  await f.service.apply(f.request);
  const member = ref("develop", "users/admin");
  const values = (await member.get()).data();
  await member.update({displayName: "changed"});
  await member.set(values);
  await assert.rejects(f.service.apply(f.request), {code: "coverage_bootstrap_reviewed_creates_changed"});
  assert.equal(f.failure.phase, "operation");
  assert.equal((await readProof("develop")).schemaVersion, 2);
});

run("a second verified, linked Develop administrator cannot replace the Firebase UID authorized by the IAM principal", async (t) => {
  const other = {...identity, uid: "second-linked-admin"};
  const f = await historicalBootstrap(t, {
    seedSource: async () => {
      await ref("develop", "users/a").update({authUid: other.uid, roles: ["member", "admin"]});
      await ref("develop", "authLinks/" + other.uid).set({memberId: "a"});
    },
    verifyIdentity: async () => other,
  });
  await assert.rejects(f.service.apply(f.request), {code: "coverage_bootstrap_authorization_invalid"});
  assert.equal(await readProof("develop"), null);
  assert.equal(f.failure.phase, "operation");
});

run("a revoked Firebase token cannot enter the write transaction after an accepted preflight", async (t) => {
  let checks = 0;
  const f = await historicalBootstrap(t, {verifyIdentity: async () => {
    checks++;
    if (checks > 1) throw Error("test_token_revoked");
    return identity;
  }});
  await assert.rejects(f.service.apply(f.request), /test_token_revoked/);
  assert.ok(checks >= 2);
  assert.equal(await readProof("develop"), null);
  assert.equal(f.failure.phase, "operation");
});

run("a withdrawal in the final phase retains the incident and committed receipt and cannot reissue the initialization", async (t) => {
  const f = await historicalBootstrap(t, {changePhase: (value, phase) => {
    if (phase.phase === "final") value.administratorObservation.agreementStatus = "withdrawn";
    return value;
  }});
  await assert.rejects(f.service.apply(f.request));
  const receipt = await readProof("develop");
  assert.equal(receipt.schemaVersion, 2);
  assert.ok(f.failure);
  assert.deepEqual(f.phases, ["initial", "final"]);
  await assert.rejects(f.service.apply(f.request));
  assert.equal((await readProof("develop")).receiptDigest, receipt.receiptDigest);
  assert.deepEqual(f.phases, ["initial", "final"]);
});

run("a valid strict receipt for the same operation cannot attest the exceptional acceptance", async (t) => {
  const f = await historicalBootstrap(t);
  await f.service.apply(f.request);
  const receipt = await readProof("develop");
  const markerRef = ref("develop", "shiftCoverageMigrations/current");
  const operationRef = ref("develop", "shiftCoverageMigrations/" + receipt.operationId);
  const {barrierAuthorization, receiptDigest, ...fields} = receipt;
  assert.ok(barrierAuthorization);
  const strict = {...fields, schemaVersion: 1};
  const strictDigest = digest(strict);
  assert.notEqual(strictDigest, receiptDigest);
  await db.batch().delete(markerRef).delete(operationRef).commit();
  await db.batch().create(operationRef, {...strict, receiptDigest: strictDigest}).create(markerRef, {
    schemaVersion: 1, policyRevision: strict.policyRevision, operationId: strict.operationId,
    environment: strict.environment, receiptDigest: strictDigest,
  }).commit();
  assert.equal((await readProof("develop")).schemaVersion, 1);
  await assert.rejects(f.service.apply(f.request), {code: "coverage_bootstrap_operation_conflict"});
  assert.deepEqual(f.phases, ["initial", "final"]);
});
