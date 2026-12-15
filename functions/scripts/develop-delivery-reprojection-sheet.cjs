"use strict";

const {FILE, TABS} = require("./develop-original-writer-provider.cjs");
const {createShiftPlanningDigest: digest} = require("../lib/shift-planning-digest.js");
const {quoteShiftSheetsTitle} = require("../lib/shift-sheets-config.js");
const {createShiftSheetsAdapter} = require("../lib/shift-sheets.js");

const tab = TABS[0];
const dates = ["2026-11-18", "2026-11-25"];
const markerKey = "reguerta.shiftSheets.v1";
const options = {retry: false};

function requireEvidence(condition, code) {
  if (!condition) throw Object.assign(new Error(code), {code});
}

function reviewedRows(packet, config, submission) {
  requireEvidence(packet.projectId === "reguerta-9f27f" && packet.environment === "develop" &&
    config.environment === "develop" && packet.workbookId === FILE && config.workbookId === FILE &&
    packet.caseRevision === 4 && submission.operationId === packet.operationId &&
    digest(submission) === packet.submissionDigest, "reprojection_sheet_scope_changed");
  requireEvidence(submission.rows.length === 2 && submission.humanRows.length === 2,
    "reprojection_sheet_rows_changed");
  return dates.map((date, index) => {
    const row = submission.rows.find(item => item.date === date && item.type === "delivery");
    const human = submission.humanRows.find(item => item.rowNumber === 19 + index);
    requireEvidence(row && human && human.id === row.id && human.sheetId === tab.id && human.sheetName === tab.title &&
      human.after?.length === 1 && human.after[0].values?.length === 6, "reprojection_sheet_rows_changed");
    return human;
  });
}

function observeMarker(image, packet) {
  requireEvidence(image.spreadsheetId === FILE && image.sheets?.length === TABS.length &&
    TABS.every(t => image.sheets.some(s => s.properties?.sheetId === t.id && s.properties.title === t.title)),
  "reprojection_sheet_inventory_changed");
  const expected = image.sheets.find(s => s.properties.sheetId === tab.id);
  const selected = (expected.developerMetadata ?? []).filter(m => m.metadataKey === markerKey);
  if (selected.length !== 1) return {unique: false, matches: false};
  const original = selected[0];
  const value = JSON.stringify({operationId: packet.operationId, projectionDigest: packet.projectionDigest});
  const matches = (m) => {
    if (m.metadataId === original.metadataId) return true;
    if (m.metadataKey !== markerKey && m.metadataValue !== value) return false;
    try {
      return JSON.parse(m.metadataValue)?.operationId === packet.operationId;
    } catch {
      throw new Error("reprojection_sheet_marker_changed");
    }
  };
  const sameMarker = m => Number.isSafeInteger(m.metadataId) && m.metadataId >= 0 &&
    m.metadataId === original.metadataId && m.metadataKey === markerKey && m.metadataValue === value &&
    m.visibility === "DOCUMENT" && m.location?.sheetId === tab.id && !m.location.dimensionRange &&
    !m.location.spreadsheet && (!m.location.locationType || m.location.locationType === "SHEET");
  const oneOnSheets = expected.developerMetadata.filter(matches).length === 1 && image.sheets.every(s =>
    s === expected || !(s.developerMetadata ?? []).some(matches));
  // Sheets may render the same metadata ID both on the sheet and at spreadsheet level.
  const workbookMatches = (image.developerMetadata ?? []).filter(matches);
  return {unique: oneOnSheets && workbookMatches.length <= 1 &&
    workbookMatches.every(m => m.metadataId === original.metadataId),
  matches: sameMarker(original) && workbookMatches.every(sameMarker)};
}

function readCellRows(image, humanRows) {
  const sheet = image.sheets?.[0];
  const grid = sheet?.data?.[0];
  requireEvidence(image.spreadsheetId === FILE && image.sheets?.length === 1 &&
    sheet.properties?.sheetId === tab.id && sheet.properties.title === tab.title &&
    sheet.data?.length === 1 && grid.startRow === 18 && (grid.startColumn ?? 0) === 0 &&
    grid.rowData?.length === 2, "reprojection_sheet_range_changed");
  return humanRows.map((human, index) => {
    const cells = grid.rowData[index].values;
    requireEvidence(Array.isArray(cells) && cells.length <= 6, "reprojection_sheet_range_changed");
    // The provider omits trailing empty cells. Keep the actual ExtendedValue of every populated cell.
    const values = Array.from({length: 6}, (_, i) => structuredClone(cells[i]?.userEnteredValue ?? {}));
    return {sheetId: tab.id, sheetName: tab.title, rowNumber: human.rowNumber, values};
  });
}

async function driveMetadata(files) {
  const {data} = await files.get({fileId: FILE, fields: "id,mimeType,trashed,version,contentRestrictions",
    supportsAllDrives: true}, options);
  return data;
}

async function readMarker(sheets, packet) {
  const {data} = await sheets.get({spreadsheetId: FILE,
    fields: "spreadsheetId,developerMetadata,sheets(properties(sheetId,title),developerMetadata)"}, options);
  return observeMarker(data, packet);
}

async function readExactRows(sheets, humanRows) {
  const {data} = await sheets.get({spreadsheetId: FILE, ranges: [quoteShiftSheetsTitle(tab.title) + "!A19:F20"],
    fields: "spreadsheetId,sheets(properties(sheetId,title),data(startRow,startColumn,rowData(values(userEnteredValue))))"}, options);
  return readCellRows(data, humanRows);
}

function canonicalInspection(config, sheets, submission) {
  const adapter = createShiftSheetsAdapter({config, sheets: {get: sheets.get.bind(sheets)}});
  return adapter.inspect(submission);
}

// The coordinator authenticates the packet and obtains read-only providers.
// This local reader has no writer client or path for applying the original batch.
async function readAppliedDeliverySheet({packet, config, submission, sheets, files}) {
  packet = structuredClone(packet);
  config = structuredClone(config);
  submission = structuredClone(submission);
  const humanRows = reviewedRows(packet, config, submission);
  const readVersion = async () => {
    const data = await driveMetadata(files);
    requireEvidence(data.id === FILE && data.mimeType === "application/vnd.google-apps.spreadsheet" &&
      data.trashed === false && data.version === "317" && (data.contentRestrictions === undefined ||
      (Array.isArray(data.contentRestrictions) && data.contentRestrictions.length === 0)), "reprojection_sheet_version_changed");
    return data.version;
  };
  const version = await readVersion();
  const marker = await readMarker(sheets, packet);
  requireEvidence(marker.unique && marker.matches, "reprojection_sheet_marker_changed");
  const sheetRows = await readExactRows(sheets, humanRows);
  requireEvidence(sheetRows.every((row, index) => digest(row.values) === digest(humanRows[index].after[0].values)),
    "reprojection_sheet_cells_changed");
  const readback = await canonicalInspection(config, sheets, submission);
  requireEvidence(readback.kind === "verified" && readback.operationId === packet.operationId &&
    readback.projectionDigest === packet.projectionDigest && readback.readBackDigest === packet.projectionDigest,
  "reprojection_sheet_readback_changed");
  await readVersion();
  return {version, sheetRows, projectionDigest: readback.readBackDigest};
}

function summarizeMetadata(data) {
  const restrictions = data.contentRestrictions === undefined ? [] : data.contentRestrictions;
  const valid = Array.isArray(restrictions) && restrictions.every(item =>
    item && typeof item === "object" && (item.readOnly === undefined || typeof item.readOnly === "boolean"));
  return {version: typeof data.version === "string" && /^\d+$/.test(data.version) ? data.version : null,
    idMatches: data.id === FILE, nativeSheet: data.mimeType === "application/vnd.google-apps.spreadsheet",
    trashed: typeof data.trashed === "boolean" ? data.trashed : null,
    restrictionsPresent: Object.hasOwn(data, "contentRestrictions"),
    restrictionCount: Array.isArray(restrictions) ? restrictions.length : null,
    activeRestrictions: valid ? restrictions.filter(item => item.readOnly === true).length : null};
}

// Observe a discrepancy independently of the 317 admission gate. A metadata-only result
// is still useful if the identity or type is wrong, or Sheets cannot return its evidence.
// The coordinator authenticates the packet before invoking this read-only port.
async function observeAppliedDeliverySheet({packet, config, submission, sheets, files}) {
  packet = structuredClone(packet);
  config = structuredClone(config);
  submission = structuredClone(submission);
  const humanRows = reviewedRows(packet, config, submission);
  const before = summarizeMetadata(await driveMetadata(files));
  const unavailable = [];
  async function observe(stage, read, fallback = null) {
    try {
      return await read();
    } catch (error) {
      const status = Number(error.response?.status ?? error.code);
      unavailable.push({stage, status: Number.isInteger(status) && status >= 400 && status <= 599 ? status : null});
      return fallback;
    }
  }
  let marker = {unique: null, matches: null};
  let matchingCells = null;
  let canonicalDigest = null;
  if (before.idMatches && before.nativeSheet && before.trashed === false) {
    marker = await observe("marker", () => readMarker(sheets, packet), marker);
    const rows = await observe("cells", () => readExactRows(sheets, humanRows));
    if (rows) {
      matchingCells = rows.reduce((total, row, index) => total + row.values.filter((value, column) =>
        digest(value) === digest(humanRows[index].after[0].values[column])).length, 0);
    }
    const result = await observe("canonical", () => canonicalInspection(config, sheets, submission));
    if (result?.kind === "verified" && result.operationId === packet.operationId) canonicalDigest = result.readBackDigest;
  }
  const after = await observe("driveAfter", async () => summarizeMetadata(await driveMetadata(files)));
  const stableVersion = before.version && after?.version ? before.version === after.version : null;
  return {kind: "observation", before, after, stableVersion, marker, matchingCells, canonicalDigest, unavailable};
}

module.exports = {readAppliedDeliverySheet, observeAppliedDeliverySheet};
