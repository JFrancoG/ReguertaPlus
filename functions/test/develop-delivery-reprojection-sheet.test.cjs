"use strict";

const assert = require("node:assert/strict");
const {test} = require("node:test");
const {createShiftPlanningDigest: digest} = require("../lib/shift-planning-digest.js");
const {createShiftSheetsAdapter} = require("../lib/shift-sheets.js");
const {createShiftSheetsConfig} = require("../lib/shift-sheets-config.js");
const {FILE, TABS} = require("../scripts/develop-original-writer-provider.cjs");
const {readAppliedDeliverySheet, observeAppliedDeliverySheet} = require("../scripts/develop-delivery-reprojection-sheet.cjs");
const {clone, setCell, sheetsService} = require("./shift-sheets-api-fixture.cjs");

async function fixture() {
  const api = sheetsService(FILE);
  const tab = TABS[0];
  const config = createShiftSheetsConfig({environment: "develop", workbooks: {develop: FILE}});
  api.state.sheets = TABS.map(t => ({
    properties: {title: t.title, sheetId: t.id, gridProperties: {rowCount: 30, columnCount: 8}},
    data: [{rowData: Array.from({length: 21}, () => ({values: []}))}],
  }));
  const rows = ["2026-11-18", "2026-11-25"].map(date => ({
    id: "shift_delivery_" + date.replaceAll("-", ""), date, type: "delivery",
    rotationOwnerUserIds: ["owner"], assignedUserIds: ["replacement"], helperUserId: null,
    status: "planned", source: "app", origin: "planner",
  }));
  const humanRows = rows.map((row, i) => {
    const string = stringValue => ({stringValue});
    const before = [{values: [string(i ? "25/11/2026" : "18/11/2026"), string("Titular"), string("555"),
      {numberValue: 5}, {formulaValue: "=1+1"}, {}]}];
    const after = clone(before);
    after[0].values[1] = string("Sustituto");
    after[0].values[2] = {};
    const rowNumber = 19 + i;
    before[0].values.forEach((cell, column) => setCell(api.state.sheets[0], rowNumber - 1, column, {userEnteredValue: cell}));
    return {id: row.id, sheetName: tab.title, sheetId: tab.id, rowNumber, assignedUserIds: row.assignedUserIds, before, after};
  });
  const operationId = "accepted-local-fixture";
  const submission = {operationId, rows, humanRows, sourceDigest: digest("original source")};
  // Seed the provider double with a real synthetic batch; the reader receives only get methods below.
  const seeded = await createShiftSheetsAdapter({config, sheets: api}).reconcile({
    ...submission, authorizeMutation: async binding => assert.equal(binding.workbookId, FILE),
  });
  assert.equal(seeded.kind, "verified");
  assert.equal(api.mutations.length, 1);
  const packet = {environment: "develop", projectId: "reguerta-9f27f", workbookId: FILE, caseRevision: 4,
    operationId, submissionDigest: digest(submission), projectionDigest: seeded.projectionDigest};
  const drive = {id: FILE, mimeType: "application/vnd.google-apps.spreadsheet", trashed: false, version: "317"};
  const controls = {onExactRead: () => {}, driveReads: 0};
  const files = {get: async (params, options) => {
    assert.equal(params.fileId, FILE);
    assert.equal(options.retry, false);
    controls.driveReads++;
    return {data: clone(drive)};
  }};
  const sheets = {get: async (params, options) => {
    assert.equal(params.spreadsheetId, FILE);
    assert.equal(options.retry, false);
    if (params.ranges?.[0] !== "'" + tab.title + "'!A19:F20") return api.get(params, options);
    const sheet = api.state.sheets[0];
    const rowData = clone(sheet.data[0].rowData.slice(18, 20)).map(row => {
      const values = row.values.slice(0, 6);
      while (values.length && !Object.keys(values.at(-1)?.userEnteredValue ?? {}).length) values.pop();
      return {values};
    });
    const result = {data: {spreadsheetId: FILE, sheets: [{properties: clone(sheet.properties),
      data: [{startRow: 18, rowData}]}]}};
    controls.onExactRead(result.data);
    return result;
  }};
  const input = {packet, config, submission, files, sheets};
  return {api, drive, controls, input, read: () => readAppliedDeliverySheet(input)};
}

test("reports the exact typed A19:F20 afterimage and one marker at stable revision 317 using only GET", async () => {
  const f = await fixture();
  f.api.state.developerMetadata = clone(f.api.state.sheets[0].developerMetadata);
  f.input.config = clone(f.input.config);
  f.controls.onExactRead = () => { f.input.config.workbookId = "late-replacement"; };
  const proof = await f.read();
  assert.deepEqual(proof, {version: "317", projectionDigest: f.input.packet.projectionDigest,
    sheetRows: f.input.submission.humanRows.map(h => ({
      sheetName: h.sheetName, sheetId: h.sheetId, rowNumber: h.rowNumber, values: h.after[0].values,
    }))});
  assert.equal(f.controls.driveReads, 2);
  assert.equal(f.api.mutations.length, 1);
});

test("rejects a second logical marker even on another tab or at the spreadsheet level", async () => {
  const f = await fixture();
  const m = f.api.state.sheets[0].developerMetadata[0];
  f.api.state.sheets[1].developerMetadata = [{...m, metadataId: m.metadataId + 1, location: {sheetId: TABS[1].id}}];
  await assert.rejects(f.read(), /reprojection_sheet_marker_changed/);
  delete f.api.state.sheets[1].developerMetadata;
  f.api.state.developerMetadata = [{...m, metadataId: m.metadataId + 1}];
  await assert.rejects(f.read(), /reprojection_sheet_marker_changed/);
});

test("rejects a missing, relocated or conflicting original marker", async () => {
  const f = await fixture();
  const [m] = f.api.state.sheets[0].developerMetadata;
  for (const modified of [[], [{...m, location: {sheetId: TABS[1].id}}], [{...m, visibility: "PROJECT"}],
    [{...m, metadataValue: JSON.stringify({operationId: f.input.packet.operationId, projectionDigest: "changed"})}]]) {
    f.api.state.sheets[0].developerMetadata = modified;
    await assert.rejects(f.read(), /reprojection_sheet_marker_changed/);
  }
});

test("rejects a change in any of the twelve typed cell values, including formulas with the same displayed result", async () => {
  const f = await fixture();
  for (let row = 0; row < 2; row++) {
    for (let column = 0; column < 6; column++) {
      f.controls.onExactRead = image => {
        const differentTypeOrValue = [{stringValue: "otro día"}, {stringValue: "otra persona"}, {numberValue: 321},
          {stringValue: "5"}, {formulaValue: "=2"}, {boolValue: false}];
        image.sheets[0].data[0].rowData[row].values[column] = {userEnteredValue: differentTypeOrValue[column]};
      };
      await assert.rejects(f.read(), /reprojection_sheet_cells_changed/);
    }
  }
  assert.equal(f.api.mutations.length, 1);
});

test("rejects the wrong range or an independent canonical readback that differs from the exact cells", async () => {
  const f = await fixture();
  f.controls.onExactRead = image => { image.sheets[0].data[0].startRow = 17; };
  await assert.rejects(f.read(), /reprojection_sheet_range_changed/);
  f.controls.onExactRead = () => setCell(f.api.state.sheets[0], 19, 1, {userEnteredValue: {stringValue: "Otro"}});
  await assert.rejects(f.read(), /reprojection_sheet_readback_changed/);
});

test("rejects a different or changing revision, a restricted workbook, or a different pinned destination", async () => {
  const f = await fixture();
  f.drive.contentRestrictions = [{readOnly: true}];
  await assert.rejects(f.read(), /reprojection_sheet_version_changed/);
  delete f.drive.contentRestrictions;
  f.controls.onExactRead = () => { f.drive.version = "318"; };
  await assert.rejects(f.read(), /reprojection_sheet_version_changed/);
  f.drive.version = "319";
  await assert.rejects(f.read(), /reprojection_sheet_version_changed/);
  f.input.packet.workbookId = "other-file";
  await assert.rejects(f.read(), /reprojection_sheet_scope_changed/);
});

test("rejects a changed submission or cells outside the reviewed coordinates before reading the workbook", async () => {
  const f = await fixture();
  f.input.submission.humanRows[1].rowNumber = 21;
  await assert.rejects(f.read(), /reprojection_sheet_scope_changed/);
  f.input.packet.submissionDigest = digest(f.input.submission);
  await assert.rejects(f.read(), /reprojection_sheet_rows_changed/);
  assert.equal(f.controls.driveReads, 0);
});

test("observes a different stable Drive version and restrictions using only GET, without admitting the batch", async () => {
  const f = await fixture();
  f.drive.version = "319";
  f.drive.contentRestrictions = [{readOnly: false}, {readOnly: true, reason: "private restriction"}];
  const observation = await observeAppliedDeliverySheet(f.input);
  const metadata = {version: "319", idMatches: true, nativeSheet: true, trashed: false,
    restrictionsPresent: true, restrictionCount: 2, activeRestrictions: 1};
  assert.deepEqual(observation, {kind: "observation", before: metadata, after: metadata, stableVersion: true,
    marker: {matches: true, unique: true}, matchingCells: 12, canonicalDigest: f.input.packet.projectionDigest,
    unavailable: []});
  for (const text of [FILE, f.input.packet.operationId, "Sustituto", "private restriction"]) {
    assert.equal(JSON.stringify(observation).includes(text), false);
  }
  assert.equal(f.controls.driveReads, 2);
  await assert.rejects(f.read(), /reprojection_sheet_version_changed/);
  assert.equal(f.api.mutations.length, 1);
});

test("diagnoses a changed marker, one changed typed cell and a concurrent revision independently", async () => {
  const f = await fixture();
  f.drive.version = "318";
  f.api.state.sheets[0].developerMetadata[0].metadataValue = JSON.stringify({
    operationId: f.input.packet.operationId, projectionDigest: "different",
  });
  setCell(f.api.state.sheets[0], 19, 4, {userEnteredValue: {formulaValue: "=2"}});
  f.controls.onExactRead = () => { f.drive.version = "319"; };
  const o = await observeAppliedDeliverySheet(f.input);
  assert.equal(o.before.version, "318");
  assert.equal(o.after.version, "319");
  assert.equal(o.stableVersion, false);
  assert.deepEqual(o.marker, {unique: true, matches: false});
  assert.equal(o.matchingCells, 11);
  assert.equal(o.canonicalDigest, null);
  assert.equal(o.before.restrictionsPresent, false);
  assert.equal(o.before.activeRestrictions, 0);
  assert.equal(f.api.mutations.length, 1);
});

test("distinguishes a duplicate marker and a missing range from mismatched cell values", async () => {
  const f = await fixture();
  const [m] = f.api.state.sheets[0].developerMetadata;
  f.api.state.sheets[1].developerMetadata = [{...m, metadataId: m.metadataId + 1, location: {sheetId: TABS[1].id}}];
  f.controls.onExactRead = image => { image.sheets[0].data[0].startRow = 0; };
  const o = await observeAppliedDeliverySheet(f.input);
  assert.equal(o.marker.unique, false);
  assert.equal(o.marker.matches, true);
  assert.equal(o.matchingCells, null);
  assert.deepEqual(o.unavailable, [{stage: "cells", status: null}]);
  assert.equal(f.controls.driveReads, 2);
});

test("reports wrong metadata without reading cells, and preserves a partial observation if final Drive read fails", async () => {
  const f = await fixture();
  f.drive.id = "different";
  f.drive.trashed = true;
  f.drive.mimeType = "text/plain";
  f.drive.contentRestrictions = null;
  f.input.sheets.get = () => assert.fail("unexpected Sheet read");
  const get = f.input.files.get;
  f.input.files.get = (...args) => {
    if (f.controls.driveReads === 1) throw Object.assign(new Error("private error"), {code: 403});
    return get(...args);
  };
  const o = await observeAppliedDeliverySheet(f.input);
  assert.deepEqual(o.before, {version: "317", idMatches: false, nativeSheet: false, trashed: true,
    restrictionsPresent: true, restrictionCount: null, activeRestrictions: null});
  assert.equal(o.after, null);
  assert.equal(o.stableVersion, null);
  assert.deepEqual(o.marker, {unique: null, matches: null});
  assert.equal(o.matchingCells, null);
  assert.equal(o.canonicalDigest, null);
  assert.deepEqual(o.unavailable, [{stage: "driveAfter", status: 403}]);
});
