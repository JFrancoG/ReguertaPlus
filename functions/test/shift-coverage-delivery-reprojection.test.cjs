"use strict";

const {test} = require("node:test");
const assert = require("node:assert/strict");
const {materialize} = require("./shift-coverage-fixture.cjs");
const {createShiftPlanningDigest: digest} = require("../lib/shift-planning-digest.js");
const {buildShiftCoverageOpening} = require("../lib/shift-coverage-opening.js");
const {buildShiftCoverageEffects} = require("../lib/shift-coverage-effects.js");
const {shiftSheetsISOWeekKey} = require("../lib/shift-sheets-human-layout.js");
const {reconstructDevelopDeliveryAcceptance, proveDevelopDeliveryReprojection,
  verifyArchivedDevelopDeliveryProjection} = require("../lib/shift-coverage-delivery-reprojection.js");

function fixture() {
  const dates = ["2026-11-18", "2026-11-25", "2026-12-02"];
  const members = ["prior", "absent", "cover", "next", "admin-producer", "other"].map((id) => ({
    id, value: {isActive: true, roles: id === "admin-producer" ? ["admin", "producer"] : ["member"],
      isCommonPurchaseManager: false, displayName: id.toUpperCase(), phoneNumber: id === "cover" ? "" : "01-" + id},
  }));
  const leads = ["prior", "absent", "next"];
  const helpers = ["absent", "next", "other"];
  const ids = dates.map((date) => "shift_delivery_" + date.replaceAll("-", ""));
  const start = Date.parse("2026-11-01T00:00:00Z");
  const shifts = dates.map((date, i) => ({id: ids[i],
    value: materialize(ids[i], "delivery", date, [leads[i]], helpers[i], 1, "develop", start)}));
  const [prior, target, successor] = shifts;
  const opened = buildShiftCoverageOpening({environment: "develop", caseId: "case-delivery",
    shiftId: target.id, shift: target.value, positionIndex: 0, actorId: "admin-producer",
    reason: "Test", now: start + 200});
  const ctx = ({value: s}) => ({assigned: s.assignedUserIds, helper: s.helperUserId,
    assignment: s.assignmentRevision, document: s.documentRevision, completion: s.completion.state,
    revision: s.completion.revision});
  const acceptedCase = {...opened, revision: 4, status: "accepted", acceptedUserId: "cover",
    updatedAtMillis: start + 800, offer: {id: "offer", source: "admin", userId: "cover",
      expiresAtMillis: start + 2000, assignmentContextDigest: digest({target: ctx(target),
        previous: ctx(prior), next: ctx(successor)})}};
  const before = new Map(shifts.map((s) => [s.id, s.value]));
  prior.value = {...prior.value, helperUserId: "cover", documentRevision: prior.value.documentRevision + 1};
  target.value = {...target.value, assignedUserIds: ["cover"], documentRevision: target.value.documentRevision + 1,
    assignmentRevision: target.value.assignmentRevision + 1};
  const effects = buildShiftCoverageEffects({operationId: "accept", action: "accept", previous: undefined,
    next: acceptedCase, before, writes: new Map([[prior.id, prior.value], [target.id, target.value]])});
  const str = s => ({stringValue: s});
  const baseline = [
    [str("18/11/2026"), str("PRIOR"), str("01-prior"), {formulaValue: "=1"}, {}, str("ABSENT")],
    [str("25/11/2026"), str("ABSENT"), str("01-absent"), {}, {}, str("NEXT")],
  ];
  const applied = structuredClone(baseline);
  applied[0][5] = str("COVER");
  applied[1][1] = str("COVER");
  applied[1][2] = {};
  const humanRows = [prior, target].map((s, i) => ({id: s.id, sheetId: 543, sheetName: "Delivery",
    rowNumber: 19+i, assignedUserIds: s.value.assignedUserIds, helper: {userId: s.value.helperUserId,
      name: s.value.helperUserId.toUpperCase()}, before: [{values: baseline[i]}], after: [{values: applied[i]}]}));
  const submission = {operationId: effects.operationId, sourceDigest: digest("historical versions"),
    rows: effects.changes.map((change) => change.after), humanRows};
  return {acceptedCase, shifts, effects, members, calendar: dates.map(date => ({weekKey: shiftSheetsISOWeekKey(date), date})),
    submission, sheetRows: humanRows.map(({sheetId, sheetName, rowNumber, after}) =>
      ({sheetId, sheetName, rowNumber, values: structuredClone(after[0].values)}))};
}

test("the two historical assignments rederive exactly four notices, twelve cells and the accepted case without a credit", () => {
  const data = fixture();
  const expected = structuredClone({effects: data.effects, submission: data.submission});
  assert.deepEqual(reconstructDevelopDeliveryAcceptance(data), expected);
  data.members.at(-1).value.lastDeviceId = "new handover";
  assert.deepEqual(reconstructDevelopDeliveryAcceptance(data), expected);
  assert.equal(data.acceptedCase.creditId, null);
});

const changes = {
  "mismatched assignee": data => {data.shifts[1].value.assignedUserIds = ["next"];},
  "wrong predecessor helper": data => {data.shifts[0].value.helperUserId = "absent";},
  "successor changed since original offer": data => {data.shifts[2].value.documentRevision++;},
  "target owner changed": data => {data.shifts[1].value.rotationOwnerUserId = "cover";},
  "new neighboring delivery": data => {data.shifts.push({id:"insert",value:{...data.shifts[0].value,
    date: require("@google-cloud/firestore").Timestamp.fromDate(new Date("2026-11-22T00:00:00Z"))}});},
  "altered credit state": data => {data.acceptedCase.creditId = "someone";},
  "producer substituted": data => {data.members[2].value.roles.push("producer");},
  "recipient deactivated": data => {data.members[0].value.isActive = false;},
  "another member now makes the printed name ambiguous": data => {data.members.at(-1).value.displayName = "COVER";},
  "another member now makes the printed phone ambiguous": data => {data.members.at(-1).value.phoneNumber = "01-prior";},
  "an alternate calendar delivery date": data => {data.calendar[1].date = "2026-11-26";},
  "wrong original notice destination": data => {data.effects.notifications[3].userId = "other";},
  "wrong original notice payload": data => {data.effects.notifications[0].push.data.eventId += "changed";},
  "wrong frozen public row": data => {data.submission.rows[1] = {...data.submission.rows[1],source:"google_sheets"};},
  "wrong frozen human row": data => {data.submission.humanRows[1].after[0].values[2] = {stringValue:"new"};},
  "swapped workbook tab": data => {data.sheetRows[0].sheetId++;},
};
for (const [reason, change] of Object.entries(changes)) {
  test("rejects " + reason, () => {
    const data = fixture();
    change(data);
    assert.throws(() => reconstructDevelopDeliveryAcceptance(data));
  });
}

test("every one of the twelve independent workbook cells is compared, including annotations and empty phones", () => {
  for (let row = 0; row < 2; row++) {
    for (let col = 0; col < 6; col++) {
      const data = fixture();
      data.sheetRows[row].values[col] = {stringValue: "edited"};
      assert.throws(() => reconstructDevelopDeliveryAcceptance(data), {code:"delivery_reprojection_observed_cells"});
    }
  }
});

test("neither the public proof nor the archived check admits a replacement packet", () => {
  const input = {...fixture(), packet: {caseId:"case-delivery"}};
  for (const entry of [proveDevelopDeliveryReprojection, verifyArchivedDevelopDeliveryProjection]) {
    assert.throws(() => entry(input), {code:"delivery_exception_packet_mismatch"});
  }
});

test("the archived sheet proof and the complete current case proof are distinguishable after packet validation", t => {
  const packetVerifier = require("../lib/shift-coverage-delivery-historical-exception.js");
  const data = fixture();
  const packet = {caseId: data.acceptedCase.id, operationId: data.effects.operationId,
    effectsDigest: data.effects.effectsDigest, submissionDigest: digest(data.submission)};
  // The fixture has its own digests. Replace only the reviewed-packet pin for
  // this unit test; both projection checks and all business invariants run.
  const pin = t.mock.method(packetVerifier, "assertPacket", candidate => {
    assert.equal(candidate, packet);
    return candidate;
  });
  assert.equal(verifyArchivedDevelopDeliveryProjection({...data, packet}).kind, "archived-projection");
  assert.equal(proveDevelopDeliveryReprojection({...data, packet}).kind, "current-reprojection");
  assert.equal(pin.mock.callCount(), 2);
});
