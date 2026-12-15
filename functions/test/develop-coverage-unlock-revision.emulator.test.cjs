"use strict";
const assert = require("node:assert/strict");
const {after, test} = require("node:test");
const {randomUUID} = require("node:crypto");
const {Firestore, Timestamp} = require("@google-cloud/firestore");
const {FILE, TABS} = require("../scripts/develop-original-writer-provider.cjs");
const {createDevelopCoverageUnlockRevision} = require("../scripts/develop-coverage-unlock-revision.cjs");
const {createShiftSheetsConfig} = require("../lib/shift-sheets-config.js");
const {createShiftSheetsAdapter} = require("../lib/shift-sheets.js");
const {createShiftPlanningDigest: digest} = require("../lib/shift-planning-digest.js");
const {sheetsService, clone, setCell} = require("./shift-sheets-api-fixture.cjs");

const projectId = "demo-reguerta-hu084-coverage";
assert.equal(process.env.GCLOUD_PROJECT, projectId);
assert.match(process.env.FIRESTORE_EMULATOR_HOST ?? "", /^127\.0\.0\.1:\d+$/);
const db = new Firestore({projectId});
after(() => db.terminate());
const root = "develop/plus-collections";
const config = createShiftSheetsConfig({environment:"develop", workbooks:{develop:FILE}});

async function fixture({outcome = "committed", acquired = true} = {}) {
  const generation = randomUUID();
  const operationId = "accept-" + generation;
  const api = sheetsService(FILE);
  api.state.sheets = TABS.map(tab => ({
    properties: {title:tab.title, sheetId:tab.id, gridProperties:{rowCount:30, columnCount:8}},
    data:[{rowData:Array.from({length:21}, () => ({values:[]}))}],
  }));
  const rows = ["2026-11-18","2026-11-25"].map(date => ({
    id:"shift_delivery_" + date.replaceAll("-", ""), date, type:"delivery",
    rotationOwnerUserIds:["a"], assignedUserIds:["b"], helperUserId:null, status:"planned", source:"app", origin:"planner",
  }));
  const humanRows = rows.map((row, i) => {
    const str = stringValue => ({stringValue});
    const before = [{values:[str(i ? "25/11/2026" : "18/11/2026"), str("A"), str("555"), {}, {}, str("47")]}];
    const after = clone(before);
    after[0].values[1] = str("B");
    after[0].values[2] = {};
    const rowNumber = 19+i;
    before[0].values.forEach((cell, c) => setCell(api.state.sheets[0], rowNumber-1, c, {userEnteredValue:cell}));
    return {id:row.id, sheetName:TABS[0].title, sheetId:TABS[0].id, rowNumber, assignedUserIds:["b"], before, after};
  });
  const sourceDigest = digest("sources"), effectsDigest = digest("effects");
  const submission = {operationId, rows, humanRows, sourceDigest};
  let requestDigest;
  const projection = await createShiftSheetsAdapter({config, sheets:api}).reconcile({...submission,
    authorizeMutation: async binding => { requestDigest = binding.requestDigest; }});
  assert.equal(projection.kind, "verified");
  const {projectionDigest} = projection;
  const scope = {environment:"develop", workbookId:FILE, operationId, actorId:"admin", recoveryId:"recover",
    caseId:"case", caseRevision:4, stateRevision:5, writeEpoch:7, effectsDigest, sourceDigest,
    submissionDigest:digest(submission), projectionDigest, requestDigest,
    authorityDigest:digest("auth"), evidenceDigest:digest("sources and authority")};
  const effect = db.doc(root + "/shiftCoverageEffects/" + operationId);
  const journal = effect.collection("workbookReconciliations").doc(scope.recoveryId);
  const exit = effect.collection("workbookUnlockReceipts").doc(generation);
  const pointer = db.doc(root + "/shiftPlanningState/sheetsSubmission");
  const heldRevision = acquired ? "318" : null;
  const unlockedRevision = acquired ? "319" : "317";
  const committed = outcome === "committed";
  const submissionReceipt = {schemaVersion:1, kind:"coverageWriteBack", environment:"develop", workbookId:FILE,
    operationId, effectsDigest, sourceDigest, beforeWorkbookRevision:"314",
    claim:{workerId:"worker", attemptId:"attempt", acquiredAt:Timestamp.fromMillis(100), expiresAt:Timestamp.fromMillis(1000),
      partitions:[{type:"delivery", partitionKey:"delivery", stateRevision:2, epoch:3}]},
    batch:{projectionDigest, requestDigest, submittedAt:Timestamp.fromMillis(200)},
    evidence:committed ? {workbookRevision:heldRevision, partitionDigest:digest({projectionDigest})} : null};
  const value = {caseId:scope.caseId, action:"accept", caseRevision:4, environment:"develop", effectsDigest};
  const writes = db.batch();
  writes.set(pointer, submissionReceipt);
  writes.set(effect, {state:committed ? "completed" : "batchSubmitted", value, submission, workbookSubmission:submissionReceipt,
    ...(committed && {recoveryId:scope.recoveryId, projection})});
  if (committed) writes.create(journal, {actorId:scope.actorId, recoveryId:scope.recoveryId, operationId, deliveredTo:["u","v","w","x"],
    workbookRevision:heldRevision, projectionDigest, authorityDigest:scope.authorityDigest, bindingDigest:digest(scope),
    evidenceDigest:scope.evidenceDigest});
  await writes.commit();
  if (!committed) await effect.update({state:"reconciliationRequired"});
  const drive = {version:"317", locked:false, afterRead:null};
  const files = {get:async ({fileId}, {retry}) => {
    assert.equal(fileId, FILE);
    assert.equal(retry, false);
    const seen = drive.version;
    drive.afterRead?.();
    return {data:{id:FILE, mimeType:"application/vnd.google-apps.spreadsheet", trashed:false,
      version:seen, contentRestrictions:drive.locked ? [{readOnly:true}] : []}};
  }};
  const gate = db.doc(root + "/localControlFixtures/" + generation);
  const op = createDevelopCoverageUnlockRevision({firestore:db, config, files,
    sheets:{get:async (q, o) => {
      if (!q.fields.includes("dataSourceSchedules")) return api.get(q, o);
      assert.equal(q.spreadsheetId, FILE);
      assert.equal(q.ranges, undefined);
      assert.equal(o.retry, false);
      return {data:clone(api.state)};
    }}, requireGeneration:async (tx, req) => assert.deepEqual((await tx.get(gate)).data(), {
      state:"revoked", generation, disposition:req.outcome, requestDigest:digest(req),
    }, "generation is stale")});
  // Deliberately include the same metadata ID in both API renderings.
  api.state.developerMetadata = clone(api.state.sheets[0].developerMetadata);
  const baseline = await op.capture(scope);
  assert.equal(baseline.workbookRevision, "317");
  const request = {scope, generation, baseline, heldRevision, unlockedRevision, outcome};
  await gate.set({state:"revoked", generation, disposition:outcome, requestDigest:digest(request)});
  drive.version = unlockedRevision;
  assert.equal(api.mutations.length, 1); // Synthetic seeding batch only.
  return {api, op, scope, drive, gate, journal, effect, exit, pointer, request, run:() => op.finalize(request)};
}

test("committed unlock advances only the current shared pointer and replay cannot overwrite a newer writer", async () => {
  const f = await fixture();
  const refs = [f.journal, f.effect];
  const prior = await db.getAll(...refs);
  const before = (await f.pointer.get()).data();
  const results = await Promise.all([f.run(), f.run()]);
  assert.deepEqual(results.map(r => r.replayed).sort(), [false, true]);
  assert.deepEqual((await f.pointer.get()).data(), {...before, evidence:{...before.evidence, workbookRevision:"319"}});
  assert.equal((await f.exit.get()).get("workbookRevision"), "319");
  assert.equal((await f.effect.collection("workbookUnlockReceipts").get()).size, 1);
  const after = await db.getAll(...refs);
  assert.ok(after.every((s,i) => s.updateTime.isEqual(prior[i].updateTime)));
  await f.pointer.set({operationId:"later-writer"});
  f.drive.version = "321";
  assert.equal((await f.run()).replayed, true);
  assert.deepEqual((await f.pointer.get()).data(), {operationId:"later-writer"});
  assert.equal(f.api.mutations.length, 1);
});

test("abandonment after locking or before acquisition preserves the ambiguous reservation", async () => {
  for (const acquired of [true, false]) {
    const f = await fixture({outcome:"abandoned", acquired});
    const before = await f.pointer.get();
    const result = await f.run();
    assert.equal(result.pointerAdvanced, false);
    assert.equal(result.workbookRevision, acquired ? "319" : "317");
    const after = await f.pointer.get();
    assert.ok(after.updateTime.isEqual(before.updateTime));
    assert.equal(after.get("evidence"), null);
    assert.equal((await f.journal.get()).exists, false);
    assert.equal((await f.run()).replayed, true);
  }
});

test("changed unrelated tab, missing tab, wrong row or cloned marker prevents acknowledgement", async () => {
  const f = await fixture();
  const original = clone(f.api.state);
  for (const mutate of [
    state => setCell(state.sheets[5], 5, 5, {userEnteredValue:{formulaValue:"=2+2"}}),
    state => { state.sheets[5].data = undefined; },
    state => setCell(state.sheets[0], 19, 1, {userEnteredValue:{stringValue:"unexpected"}}),
    state => { state.sheets[4].developerMetadata = [{...state.sheets[0].developerMetadata[0], metadataId:999}]; },
    state => { state.sheets[0].developerMetadata[0].metadataValue = "{}"; },
  ]) {
    f.api.state = clone(original);
    mutate(f.api.state);
    await assert.rejects(f.run());
    assert.equal((await f.exit.get()).exists, false);
    assert.equal((await f.pointer.get()).get("evidence.workbookRevision"), "318");
  }
});

test("changed Drive revision during the read, foreign hold and stale authorization cannot publish the pointer", async () => {
  const f = await fixture();
  f.drive.afterRead = () => { f.drive.version = "320"; };
  await assert.rejects(f.run(), {code:"unlock_readback_changed"});
  f.drive.afterRead = null;
  f.drive.locked = true;
  await assert.rejects(f.run(), {code:"unlock_restriction_present"});
  f.drive.locked = false;
  await assert.rejects(f.run(), {code:"unlock_image_or_revision_changed"});
  await f.gate.update({generation:"another"});
  await assert.rejects(f.run(), /generation is stale/);
  assert.equal((await f.exit.get()).exists, false);
  assert.equal((await f.pointer.get()).get("evidence.workbookRevision"), "318");
});

test("identical pointer restored by another writer and a missing acceptance journal require inspection", async () => {
  const f = await fixture();
  const before = (await f.pointer.get()).data();
  await f.pointer.update({"evidence.workbookRevision":"320"});
  await f.pointer.set(before);
  await assert.rejects(f.run(), {code:"unlock_acceptance_not_committed"});
  assert.equal((await f.exit.get()).exists, false);
  const other = await fixture();
  await other.journal.delete();
  await assert.rejects(other.run(), {code:"unlock_acceptance_not_committed"});
  assert.equal((await other.exit.get()).exists, false);
  assert.equal(other.api.mutations.length, 1);
});
