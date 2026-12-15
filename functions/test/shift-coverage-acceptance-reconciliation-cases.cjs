"use strict";
const assert = require("node:assert/strict");
const {clone, setCell} = require("./shift-sheets-api-fixture.cjs");
const {createShiftPlanningDigest: digest} = require("../lib/shift-planning-digest.js");

const recoveryId = "verify-original-acceptance";
const actor = "admin";
const members = new Set(["a", "b", "c", "d", "e", actor]);
const root = "develop/plus-collections";
const prefix = "open Develop acceptance reconciliation";

const versioned = (snapshot) => ({
  path: snapshot.ref.path,
  updateTime: snapshot.updateTime,
  value: snapshot.data(),
});

async function rows(query) {
  return (await query.get()).docs.map(versioned).sort((a, b) => a.path.localeCompare(b.path));
}

// Simulated external controls for the emulator. The generation document plays
// the role of the retained writer exclusion, and is read in the final transaction.
async function simulatedFence(ref, controls) {
  const initial = {generation: 1, held: true, otherWriters: 0};
  await ref.create(initial);
  const assertHeld = (doc) => assert.deepEqual(doc.data(), initial, "simulated writer exclusion lost");
  return {withFence: async (_scope, run) => {
    controls.entries++;
    assertHeld(await ref.get());
    return run({
      recheck: async () => {
        controls.rechecks++;
        await controls.beforeRecheck?.();
        assertHeld(await ref.get());
      },
      assertHeldInTransaction: async (tx) => {
        controls.transactionReads++;
        await controls.beforeTransactionRead?.();
        assertHeld(await tx.get(ref));
      },
    });
  }};
}

module.exports = ({run, sharedFixture, database, nowMillis, advance}) => {
  const scenario = (name, body) => run(prefix + " " + name, body);

  async function prepare({operatorEntry = false} = {}) {
    const {createDevelopCoverageAcceptanceReconciliation} =
      require("../lib/shift-coverage-acceptance-reconciliation.js");
    const db = database();
    // The original acceptance predates both its synthetic shift and the entry point clock.
    if (operatorEntry) advance(Math.min(0, Date.now() - 120_000 - nowMillis()));
    const {accepted, api, sharedWorker, scoped, config, context} = await sharedFixture("develop", nowMillis() - 1_000_000);
    const {operationId, caseId} = accepted;
    if (operatorEntry) {
      const {writeProof} = require("./shift-coverage-bootstrap-proof-fixture.cjs");
      const {SHIFT_COVERAGE_POLICY_REVISION: policyRevision} = require("../lib/shift-coverage.js");
      await scoped("shiftPlanningState", "sourcePolicy").set({
        coverage: {enabled: true, environment: "develop", policyRevision,
          ratificationReference: "Assembly fixture", maximumOfferWindowMillis: 60_000},
        creditLedger: {enabled: true, policyRevision},
        deliverySpacing: {version: "hu089-delivery-spacing-v1"},
      }, {merge: true});
      await writeProof(db, "develop", {uid: "auth-admin", memberId: "admin", now: nowMillis()});
    }
    const effect = scoped("shiftCoverageEffects", operationId);
    api.onMutation = async () => { api.failRead = true; };
    const beforeBatch = api.mutations.length;
    assert.equal((await sharedWorker.drain(operationId)).state, "reconciliationRequired");
    assert.equal(api.mutations.length, beforeBatch + 1);
    api.onMutation = null;
    api.failRead = false;
    const frozen = (await effect.get()).data();
    assert.equal(frozen.workbookSubmission.evidence, null);
    assert.equal(frozen.value.changes.length, 2);
    assert.equal(frozen.value.notifications.length, 4);
    const ids = frozen.value.notifications.map((notice) => notice.userId);
    assert.equal(new Set(ids).size, 4);
    const events = new Map(frozen.value.notifications.map((notice) => [notice.userId, notice.push.data.eventId]));
    const mutationCount = api.mutations.length;
    const controls = {entries: 0, rechecks: 0, transactionReads: 0, versionReads: 0};
    const gate = scoped("localControlFixtures", "workbook-exclusion");
    const workbookFence = await simulatedFence(gate, controls);
    const sheets = {get: async (...args) => {
      const value = await api.get(...args);
      await controls.afterSheetsRead?.();
      return value;
    }};
    const readWorkbookVersion = async () => {
      controls.versionReads++;
      return controls.version ? controls.version() : String(api.revision);
    };
    const op = createDevelopCoverageAcceptanceReconciliation({
      firestore: db, config, sheets, readWorkbookVersion, nowMillis, participants: members, workbookFence,
      requireReady: context.requireReady,
    });
    // The ordinary worker's dispatch lease must have elapsed before classifying
    // the already-applied ambiguous batch. The global planner stays open.
    advance(61_000);
    const inspected = await op.inspect(operationId, actor);
    const packet = await op.prepare(operationId, actor, recoveryId);
    assert.equal(packet.scope.evidenceDigest, inspected.evidenceDigest);
    assert.deepEqual(packet.recipients, inspected.recipients);
    assert.equal(inspected.caseId, caseId);
    assert.deepEqual([...inspected.recipients].sort(), [...ids].sort());
    const authorization = (id) => ({...packet.authorization, recoveryId: id});
    const allowed = effect.collection("workbookReconciliationAuthorizations");
    const receipts = effect.collection("workbookReconciliations");
    assert.equal(packet.authorizationPath, allowed.doc(recoveryId).path);
    assert.deepEqual(packet.writes.create.sort(), [
      ...[...events].map(([uid, evt]) => scoped("users", uid).collection("notificationInbox").doc(evt).path),
      receipts.doc(recoveryId).path,
    ].sort());
    assert.deepEqual(packet.writes.update.sort(), [effect.path, scoped("shiftPlanningState", "sourcePolicy").path].sort());
    assert.deepEqual(packet.writes.set, [scoped("shiftPlanningState", "sheetsSubmission").path]);
    if (!operatorEntry) await allowed.doc(recoveryId).create(packet.authorization);
    const invariant = async () => {
      const current = await scoped("shiftPlanningState", "current").get();
      assert.equal(current.get("maintenanceStatus"), "open");
      return {
        current: versioned(current),
        cases: await rows(db.collection(root + "/shiftCoverageCases")),
        slots: await rows(db.collection(root + "/shiftCoverageSlots")),
        shifts: await rows(db.collection(root + "/shifts")),
        credits: await rows(db.collection(root + "/shiftCoverageCredits")),
        operations: await rows(db.collection(root + "/shiftCoverageOperations")),
        originalBatchCount: api.mutations.length,
      };
    };
    const runRecovery = (id = recoveryId, as = actor) => op.reconcile(operationId, as, id);
    const inbox = () => rows(db.collectionGroup("notificationInbox"));
    const protectedState = async () => ({
      effect: versioned(await effect.get()),
      pointer: versioned(await scoped("shiftPlanningState", "sheetsSubmission").get()),
      policy: versioned(await scoped("shiftPlanningState", "sourcePolicy").get()),
      receipts: await rows(receipts), inbox: await inbox(), pushes: await rows(effect.collection("pushes")),
    });
    return {scoped, db, op, config, api, effect, inspected, allowed, authorization, receipts, controls, gate,
      caseId, operationId, events, frozen, mutationCount, invariant, runRecovery, protectedState, inbox};
  }

  scenario("releases only the four original inboxes and the matching lease once across concurrent calls and replay", async () => {
    const f = await prepare();
    const before = await f.invariant();
    const beforePolicy = (await f.scoped("shiftPlanningState", "sourcePolicy").get()).get("sync.partitions");
    const book = clone(f.api.state);
    const simultaneous = await Promise.all([f.runRecovery(), f.runRecovery()]);
    assert.deepEqual(simultaneous.map((outcome) => outcome.replayed).sort(), [false, true]);
    const effect = (await f.effect.get()).data();
    assert.equal(effect.state, "completed");
    assert.deepEqual([...effect.deliveredTo].sort(), [...f.events.keys()].sort());
    assert.equal(effect.workbookSubmission.evidence.workbookRevision, String(f.api.revision));
    assert.equal(effect.projection.readBackDigest, f.frozen.workbookSubmission.batch.projectionDigest);
    const afterPolicy = (await f.scoped("shiftPlanningState", "sourcePolicy").get()).get("sync.partitions");
    assert.deepEqual(afterPolicy.market, beforePolicy.market);
    assert.equal(afterPolicy.delivery.lease, null);
    assert.equal(afterPolicy.delivery.epoch, beforePolicy.delivery.epoch);
    assert.equal(afterPolicy.delivery.workbookRevision, String(f.api.revision));
    const delivered = await f.inbox();
    assert.equal(delivered.length, 4);
    for (const {path, value} of delivered) {
      const [recipient] = value.targetPayload.userIds;
      assert.equal(path, root + "/users/" + recipient + "/notificationInbox/" + f.events.get(recipient));
      assert.equal(value.coverageOperationId, f.operationId);
      assert.equal(value.notificationEventId, f.events.get(recipient));
    }
    assert.equal((await f.receipts.get()).size, 1);
    assert.equal((await f.effect.collection("pushes").get()).size, 0);
    assert.ok(f.controls.rechecks > 0 && f.controls.transactionReads > 0);
    const committed = await f.protectedState();
    assert.equal((await f.runRecovery()).replayed, true);
    assert.deepEqual(await f.protectedState(), committed);
    const [firstRecipient, firstEvent] = [...f.events.entries()][0];
    await f.effect.collection("pushes").doc(firstRecipient).create({eventId: firstEvent, state: "accepted"});
    const afterProvider = await f.protectedState();
    assert.equal((await f.runRecovery()).replayed, true);
    assert.deepEqual(await f.protectedState(), afterProvider);
    // Even an independently allowlisted ID must not alias the existing receipt.
    const alias = "second-recovery-id";
    await f.allowed.doc(alias).create(f.authorization(alias));
    await assert.rejects(f.runRecovery(alias), {code: "coverage_reconciliation_frozen_acceptance_required"});
    assert.deepEqual(await f.protectedState(), afterProvider);
    assert.deepEqual(await f.invariant(), before);
    assert.deepEqual(f.api.state, book);
  });

  scenario("prepares through the authenticated operator and reconciles only with the signed controller", async () => {
    const f = await prepare({operatorEntry: true});
    const {controllerFixture} = require("./shift-coverage-workbook-fence-fixture.cjs");
    const {runDevelopCoverageAcceptanceOperator} = require("../lib/shift-coverage-acceptance-operator.js");
    let fileReads = 0;
    const input = {
      firestore: f.db,
      auth: {verifyIdToken: async (token, revoked) => {
        assert.equal(token, "fixture-admin-token");
        assert.equal(revoked, true);
        return {uid: "auth-admin", aud: "demo-reguerta-hu084-coverage", email_verified: true};
      }},
      sheets: {get: (...args) => f.api.get(...args)},
      files: {get: async (req) => {
        assert.equal(req.fileId, f.config.workbookId);
        fileReads++;
        return {data: {id: req.fileId, mimeType: "application/vnd.google-apps.spreadsheet", trashed: false,
          version: String(f.api.revision)}};
      }},
      settings: {SHIFT_COVERAGE_DEVELOP_ENABLED: "true", SHIFT_COVERAGE_DEVELOP_MEMBERS: JSON.stringify([...members]),
        SHEETS_SPREADSHEET_ID_DEVELOP: f.config.workbookId, SHIFT_SHEETS_ALIASES_DEVELOP: JSON.stringify(f.config.aliases)},
    };
    const call = (mode) => runDevelopCoverageAcceptanceOperator(input, "Bearer fixture-admin-token",
      {mode, operationId: f.operationId, recoveryId});
    const before = await f.invariant();
    const protectedBefore = await f.protectedState();
    const originalSheetReads = f.api.reads.length;
    const packet = await call("prepare");
    assert.equal(fileReads, 0);
    assert.equal(f.api.reads.length, originalSheetReads);
    assert.deepEqual(packet.recipients, f.inspected.recipients);
    assert.deepEqual(await f.protectedState(), protectedBefore);
    await f.db.doc(packet.authorizationPath).create(packet.authorization);
    await assert.rejects(call("reconcile"), {code: "coverage_workbook_fence_unavailable"});
    assert.deepEqual(await f.protectedState(), protectedBefore);
    const current = await f.scoped("shiftPlanningState", "current").get();
    const controller = controllerFixture({scope: packet.scope, firestore: f.db, revision: String(f.api.revision),
      activeRevision: current.get("activeRevision"), activeDigest: current.get("activeDigest")});
    await controller.acquire();
    input.controller = controller.controller;
    const result = await call("reconcile");
    assert.deepEqual(result, {state: "completed", replayed: false, deliveredTo: f.inspected.recipients});
    assert.equal((await f.inbox()).length, 4);
    assert.equal((await f.receipts.get()).size, 1);
    assert.equal(fileReads, 2);
    assert.equal((await call("reconcile")).replayed, true);
    assert.equal(fileReads, 2);
    assert.deepEqual(await f.invariant(), before);
  });

  scenario("re-reads the case inside the committing transaction after a valid workbook has been observed", async () => {
    const f = await prepare();
    const original = await f.protectedState();
    const caseRef = f.scoped("shiftCoverageCases", f.caseId);
    const book = clone(f.api.state);
    let afterConcurrentChange;
    f.controls.afterSheetsRead = async () => {
      f.controls.afterSheetsRead = null;
      const current = (await caseRef.get()).get("value");
      const next = {...current, revision: current.revision + 1};
      await caseRef.update({value: next, digest: digest(next)});
      afterConcurrentChange = await f.invariant();
    };
    await assert.rejects(f.runRecovery(), {code: "coverage_effects_superseded"});
    assert.ok(afterConcurrentChange);
    assert.deepEqual(await f.invariant(), afterConcurrentChange);
    assert.deepEqual(await f.protectedState(), original);
    assert.deepEqual(f.api.state, book);
  });

  const conflicting = [
    ["one tab has another operation marker", {code: "coverage_effects_readback_required"}, (f) => {
      const marker = f.api.state.sheets[0].developerMetadata[0];
      const mark = JSON.parse(marker.metadataValue);
      marker.metadataValue = JSON.stringify({...mark, operationId: "another-acceptance"});
    }],
    ["the projection digest in a valid marker changes", {code: "coverage_effects_readback_required"}, (f) => {
      const marker = f.api.state.sheets[0].developerMetadata[0];
      const mark = JSON.parse(marker.metadataValue);
      marker.metadataValue = JSON.stringify({...mark, projectionDigest: "shift-sheets:v1:sha256:" + "0".repeat(64)});
    }],
    ["a projected cell has a different value", {code: "coverage_effects_readback_required"}, (f) => {
      const row = f.frozen.submission.humanRows[0];
      const sheet = f.api.state.sheets.find((tab) => tab.properties.sheetId === row.sheetId);
      setCell(sheet, row.rowNumber - 1, 1, {userEnteredValue: {stringValue: "Unexpected assignee"}});
    }],
    ["Drive has not advanced beyond the recorded write", {code: "coverage_effects_readback_required"}, (f) => {
      f.controls.version = () => f.frozen.workbookSubmission.beforeWorkbookRevision;
    }],
    ["Drive changes between the two reads", {code: "coverage_effects_readback_required"}, (f) => {
      f.controls.version = () => String(f.api.revision + f.controls.versionReads);
    }],
    ["an existing inbox is ambiguous", {code: "coverage_reconciliation_prior_delivery"}, async (f) => {
      const [member, event] = [...f.events.entries()][0];
      await f.scoped("users", member).collection("notificationInbox").doc(event).create({notificationEventId: event});
    }],
    ["an earlier provider receipt forbids release", {code: "coverage_reconciliation_prior_delivery"}, async (f) => {
      const [member, event] = [...f.events.entries()][0];
      await f.effect.collection("pushes").doc(member).create({state: "unknown", eventId: event});
    }],
    ["a canonical push retry already exists without its parent receipt", {code: "coverage_reconciliation_prior_delivery"}, async (f) => {
      const eventId = [...f.events.values()][0];
      await f.scoped("shiftCoverageProjectionState", "pushRetries").collection("operations").doc("prior-retry").create({
        eventId, state: "unknown", retryOperationId: "prior-retry", operationId: "prior-retry",
        attemptId: "previous-attempt", result: {outcome: "unknown"},
      });
    }],
    ["another writer owns the workbook pointer", {code: "coverage_effects_workbook_reserved"}, async (f) => {
      await f.scoped("shiftPlanningState", "sheetsSubmission").update({operationId: "other-owner"});
    }],
    ["a different writer owns the partition lease", {code: "coverage_effects_lease_changed"}, async (f) => {
      await f.scoped("shiftPlanningState", "sourcePolicy").update({
        "sync.partitions.delivery.lease.ownerOperationId": "other-owner",
      });
    }],
    ["a second writer is already active in the simulated control plane", /simulated writer exclusion lost/, async (f) => {
      await f.gate.update({otherWriters: 1});
    }],
    ["the scope is lost during the last Sheets read", /simulated writer exclusion lost/, (f) => {
      f.controls.afterSheetsRead = async () => {
        f.controls.afterSheetsRead = null;
        await f.gate.update({held: false, generation: 2});
      };
    }],
    ["the external hold is replaced before the committing transaction can read its witness", /simulated writer exclusion lost/, (f) => {
      f.controls.beforeTransactionRead = async () => {
        f.controls.beforeTransactionRead = null;
        await f.gate.update({generation: 2});
      };
    }],
    ["the acceptance case has observably advanced", {code: "coverage_effects_superseded"}, async (f) => {
      const doc = f.scoped("shiftCoverageCases", f.caseId);
      const current = (await doc.get()).get("value");
      const next = {...current, revision: current.revision + 1};
      await doc.update({value: next, digest: digest(next)});
    }],
    ["Develop admission has been deactivated", {code: "coverage_unavailable"}, async (f) => {
      await f.scoped("shiftPlanningState", "fixtureWorkerAdmission").update({enabled: false});
    }],
    ["authorization no longer binds to the reviewed evidence", {code: "coverage_recovery_authorization_changed"}, async (f) => {
      await f.allowed.doc(recoveryId).update({evidenceDigest: digest("new-data")});
    }],
  ];
  for (const [name, expectedError, corrupt] of conflicting) {
    scenario("rejects when " + name, async () => {
      const f = await prepare();
      await corrupt(f);
      const before = await f.invariant();
      const pending = await f.protectedState();
      const book = clone(f.api.state);
      await assert.rejects(f.runRecovery(), expectedError);
      assert.deepEqual(await f.protectedState(), pending);
      assert.deepEqual(await f.invariant(), before);
      assert.deepEqual(f.api.state, book);
      assert.equal((await f.receipts.get()).empty, true);
    });
  }
};
