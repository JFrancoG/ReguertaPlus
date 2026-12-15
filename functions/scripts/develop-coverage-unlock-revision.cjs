"use strict";

const {createHash} = require("node:crypto");
const {FILE, TABS} = require("./develop-original-writer-provider.cjs");
const {createShiftPlanningDigest: digest} = require("../lib/shift-planning-digest.js");
const {encodeShiftPlanningFirestoreValue} = require("../lib/shift-planning-publication-contract.js");
const {createShiftSheetsAdapter} = require("../lib/shift-sheets.js");
const {parseShiftCoverageSheetsSubmission, requireShiftSheetsWorkbookVersion: revision} =
  require("../lib/shift-planning-sheets-submission.js");
const {verifyCoverageWorkbookScope} = require("../lib/shift-coverage-workbook-fence.js");
const {isVerifiedCoverageProjection} = require("../lib/shift-coverage-projection.js");

const root = "develop/plus-collections";
const acceptancePin = "aa0af33867c86a2c0da4674e812bab6de6df23e32ce7d2e5b326a5b0dbdd203c";
const fullImageFields = [
  "spreadsheetId,properties,namedRanges,developerMetadata,dataSources,dataSourceSchedules",
  "sheets(properties,merges,conditionalFormats,filterViews,protectedRanges,basicFilter,charts,bandedRanges," +
    "developerMetadata,rowGroups,columnGroups,slicers,tables,commentAnchors,data(startRow,startColumn,rowMetadata,columnMetadata," +
    "rowData(values(userEnteredValue,userEnteredFormat,note,textFormatRuns,dataValidation,pivotTable," +
    "dataSourceTable,dataSourceFormula,chipRuns))))",
].join(",");
const fail = (code) => { throw Object.assign(new Error(code), {code}); };
const requireMatch = (condition, code) => { if (!condition) fail(code); };
const receiptDigest = (record) => digest(encodeShiftPlanningFirestoreValue(record, "coverage workbook", new Set()));
const sha = (value) => createHash("sha256").update(JSON.stringify(value)).digest("hex");

// The terminal effect and its recovery journal describe the read while locked.
// The shared submission pointer is the latest verified image used by the next
// Sheets writer. Only that pointer needs the new version; the iPhone completion
// consumes the verified acceptance and does not change assignment cells.
function createDevelopCoverageUnlockRevision({firestore: db, sheets, files, config, requireGeneration}) {
  const emulator = db.projectId === "demo-reguerta-hu084-coverage" &&
    process.env.GCLOUD_PROJECT === db.projectId && /^127\.0\.0\.1:\d+$/.test(process.env.FIRESTORE_EMULATOR_HOST ?? "");
  requireMatch(db.databaseId === "(default)" && (emulator || db.projectId === "reguerta-9f27f" &&
    !process.env.FIRESTORE_EMULATOR_HOST && !process.env.FIREBASE_AUTH_EMULATOR_HOST &&
    !process.env.FIRESTORE_HOST && !process.env.DATASTORE_EMULATOR_HOST), "unlock_project_mismatch");
  requireMatch(config.environment === "develop" && config.workbookId === FILE && typeof requireGeneration === "function",
    "unlock_configuration_invalid");
  const adapter = createShiftSheetsAdapter({config, sheets: {get: sheets.get.bind(sheets),
    batchUpdate: () => fail("unlock_read_only")}});
  const effectRef = (scope) => db.doc(root + "/shiftCoverageEffects/" + scope.operationId);
  function checkScope(scope) {
    verifyCoverageWorkbookScope(scope);
    requireMatch(scope.workbookId === FILE && scope.caseRevision === 4 &&
      (emulator || sha([scope.workbookId, scope.operationId, scope.submissionDigest, scope.effectsDigest,
        scope.projectionDigest]) === acceptancePin), "unlock_scope_mismatch");
  }
  async function readDrive() {
    const {data} = await files.get({fileId:FILE, fields:"id,mimeType,trashed,version,contentRestrictions",
      supportsAllDrives:true}, {retry:false});
    requireMatch(data.id === FILE && data.mimeType === "application/vnd.google-apps.spreadsheet" &&
      data.trashed === false && (data.contentRestrictions === undefined ||
        Array.isArray(data.contentRestrictions) && data.contentRestrictions.length === 0), "unlock_restriction_present");
    return revision(data.version);
  }
  async function capture(scope) {
    checkScope(scope);
    const effect = await effectRef(scope).get();
    const submission = effect.get("submission");
    requireMatch(digest(submission) === scope.submissionDigest && submission?.sourceDigest === scope.sourceDigest &&
      submission.operationId === scope.operationId && submission.rows?.length === 2 &&
      submission.humanRows?.length === 2 && submission.humanRows.every((row) => row.sheetId === TABS[0].id &&
        row.sheetName === TABS[0].title && row.after?.length === 1 && row.after[0].values?.length === 6) &&
      submission.humanRows.map((row) => row.rowNumber).sort((a,b) => a-b).join(",") === "19,20",
    "unlock_submission_changed");
    const before = await readDrive();
    // An unrestricted GET with an explicit grid-data mask reads every tab and
    // every stored input, including formulas, outside the recovered two rows.
    // Exclude recalculated cell values which can legitimately change over time.
    const {data: image} = await sheets.get({spreadsheetId:FILE, fields:fullImageFields}, {retry:false});
    requireMatch(image.spreadsheetId === FILE && Array.isArray(image.sheets) && image.sheets.length === TABS.length &&
      TABS.every((t) => image.sheets.some((s) => s.properties?.sheetId === t.id && s.properties.title === t.title &&
        Array.isArray(s.data) && s.data.length === 1 && s.properties.gridProperties?.rowCount > 0 &&
        s.properties.gridProperties?.columnCount > 0)),
    "unlock_incomplete_image");
    const markers = [...(image.developerMetadata ?? []), ...image.sheets.flatMap(s => s.developerMetadata ?? [])];
    const markerKey = "reguerta.shiftSheets.v1";
    const tab = image.sheets.find(s => s.properties.sheetId === TABS[0].id);
    const selected = (tab.developerMetadata ?? []).filter(m => m.metadataKey === markerKey);
    const marker = selected[0];
    const expectedValue = JSON.stringify({operationId:scope.operationId, projectionDigest:scope.projectionDigest});
    const matches = markers.filter(m => {
      if (m.metadataValue === expectedValue) return true;
      if (m.metadataKey !== markerKey) return false;
      try { return JSON.parse(m.metadataValue)?.operationId === scope.operationId; }
      catch { return fail("unlock_marker_changed"); }
    });
    // Some API projections include the same metadata ID at sheet and workbook level.
    requireMatch(selected.length === 1 && Number.isSafeInteger(marker.metadataId) && marker.metadataId >= 0 &&
      matches.length > 0 && matches.every(m => m.metadataId === marker.metadataId && m.metadataKey === markerKey &&
        m.metadataValue === expectedValue && m.visibility === "DOCUMENT" && m.location?.sheetId === TABS[0].id &&
        m.location.dimensionRange == null && m.location.spreadsheet !== true), "unlock_marker_changed");
    const verified = await adapter.inspect(submission);
    const after = await readDrive();
    requireMatch(before === after && verified.kind === "verified" && verified.operationId === scope.operationId &&
      verified.projectionDigest === scope.projectionDigest && verified.readBackDigest === scope.projectionDigest,
    "unlock_readback_changed");
    return {scopeDigest:digest(scope), workbookRevision:after,
      workbookDigest:digest(image), projectionDigest:verified.readBackDigest};
  }

  async function finalize(input) {
    const req = structuredClone(input);
    const {scope, generation, baseline, heldRevision, unlockedRevision, outcome} = req;
    checkScope(scope);
    requireMatch(typeof generation === "string" && /^[\w-]{1,128}$/.test(generation) &&
      ["committed","abandoned"].includes(outcome) && baseline.scopeDigest === digest(scope) &&
      baseline.projectionDigest === scope.projectionDigest && /^shift-planning:v1:sha256:[0-9a-f]{64}$/.test(baseline.workbookDigest),
    "unlock_request_invalid");
    const start = BigInt(revision(baseline.workbookRevision)), end = BigInt(revision(unlockedRevision));
    requireMatch(heldRevision === null ? outcome === "abandoned" && end === start :
      BigInt(revision(heldRevision)) > start && end > BigInt(heldRevision), "unlock_version_order_invalid");
    const effect = effectRef(scope);
    const journal = effect.collection("workbookReconciliations").doc(scope.recoveryId);
    const exitReceipt = effect.collection("workbookUnlockReceipts").doc(generation);
    const pointer = db.doc(root + "/shiftPlanningState/sheetsSubmission");
    const binding = digest(req);
    const expected = {schemaVersion:1, binding, generation, outcome, previousWorkbookRevision:heldRevision,
      workbookRevision:unlockedRevision, workbookDigest:baseline.workbookDigest, pointerAdvanced:outcome === "committed"};
    const replay = (snapshot, current) => {
      if (!snapshot.exists) return null;
      const {pointerDigest, ...binding} = snapshot.data();
      requireMatch(snapshot.createTime.isEqual(snapshot.updateTime) && digest(binding) === digest(expected),
        "unlock_receipt_conflict");
      if (outcome === "committed") {
        requireMatch(/^shift-planning:v1:sha256:[0-9a-f]{64}$/.test(pointerDigest) && current.exists,
          "unlock_receipt_pointer_unconfirmed");
        if (current.updateTime.isEqual(snapshot.createTime)) {
          requireMatch(receiptDigest(current.data()) === pointerDigest &&
            current.get("evidence.workbookRevision") === unlockedRevision, "unlock_receipt_pointer_unconfirmed");
        } else {
          // A later legitimate writer need not retain our pointer. The atomic receipt
          // still identifies the exact pointer we wrote and never authorizes a repeat.
          const written = snapshot.createTime;
          const latest = current.updateTime;
          requireMatch(latest.seconds > written.seconds ||
            latest.seconds === written.seconds && latest.nanoseconds > written.nanoseconds,
          "unlock_receipt_pointer_unconfirmed");
        }
      } else requireMatch(pointerDigest === null, "unlock_receipt_conflict");
      return {...expected, pointerDigest, replayed:true};
    };
    const previous = await db.runTransaction(async (tx) => {
      await requireGeneration(tx, req);
      return replay(...await tx.getAll(exitReceipt, pointer));
    }, {readOnly:true});
    if (previous) return previous;
    const final = await capture(scope);
    requireMatch(final.workbookRevision === unlockedRevision && final.workbookDigest === baseline.workbookDigest,
      "unlock_image_or_revision_changed");
    const committed = await db.runTransaction(async (tx) => {
      await requireGeneration(tx, req);
      const [exit, original, projected, current] = await tx.getAll(exitReceipt, journal, effect, pointer);
      const existing = replay(exit, current);
      if (existing) return existing;
      const receipt = parseShiftCoverageSheetsSubmission(projected.get("workbookSubmission"));
      requireMatch(receipt.environment === "develop" && receipt.workbookId === FILE &&
        receipt.operationId === scope.operationId && receipt.effectsDigest === scope.effectsDigest &&
        receipt.sourceDigest === scope.sourceDigest && receipt.batch?.projectionDigest === scope.projectionDigest &&
        receipt.batch.requestDigest === scope.requestDigest && digest(projected.get("submission")) === scope.submissionDigest &&
        projected.get("value.action") === "accept" && projected.get("value.caseRevision") === scope.caseRevision &&
        projected.get("value.caseId") === scope.caseId, "unlock_effect_changed");
      requireMatch(current.exists && receiptDigest(current.data()) === receiptDigest(receipt), "unlock_pointer_replaced");
      let pointerDigest = null;
      if (outcome === "committed") {
        requireMatch(original.exists && original.get("bindingDigest") === digest(scope) &&
          original.get("evidenceDigest") === scope.evidenceDigest && original.get("actorId") === scope.actorId &&
          original.get("operationId") === scope.operationId && original.get("recoveryId") === scope.recoveryId &&
          original.get("authorityDigest") === scope.authorityDigest && original.get("workbookRevision") === heldRevision &&
          original.get("projectionDigest") === scope.projectionDigest && original.get("deliveredTo")?.length === 4 &&
          projected.get("state") === "completed" && projected.get("recoveryId") === scope.recoveryId &&
          isVerifiedCoverageProjection(projected) && receipt.evidence?.workbookRevision === heldRevision &&
          original.createTime.isEqual(original.updateTime) && original.createTime.isEqual(projected.updateTime) &&
          original.createTime.isEqual(current.updateTime), "unlock_acceptance_not_committed");
        const next = parseShiftCoverageSheetsSubmission({...receipt,
          evidence:{...receipt.evidence, workbookRevision:unlockedRevision}});
        pointerDigest = receiptDigest(next);
        tx.update(pointer, "evidence.workbookRevision", unlockedRevision);
      } else {
        requireMatch(!original.exists && receipt.evidence === null && projected.get("state") === "reconciliationRequired",
          "unlock_acceptance_not_pending");
      }
      tx.create(exitReceipt, {...expected, pointerDigest});
      return {...expected, pointerDigest, replayed:false};
    });
    const checked = await db.runTransaction(async tx => replay(...await tx.getAll(exitReceipt, pointer)),
      {readOnly:true});
    requireMatch(checked && checked.pointerDigest === committed.pointerDigest, "unlock_receipt_pointer_unconfirmed");
    return {...checked, replayed:committed.replayed};
  }
  return {capture, finalize};
}

module.exports = {createDevelopCoverageUnlockRevision};
