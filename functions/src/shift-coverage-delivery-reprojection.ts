import type {sheets_v4 as SheetsV4} from "googleapis";
import {coverageMember, ShiftCoverageCase} from "./shift-coverage.js";
import {buildShiftCoverageEffects, ShiftCoverageEffects} from
  "./shift-coverage-effects.js";
import type {CoverageSubmission} from "./shift-coverage-effects-worker.js";
import {assertPacket, DeliveryExceptionPacket} from
  "./shift-coverage-delivery-historical-exception.js";
import {shiftCoverageOwnershipDigest} from "./shift-coverage-opening.js";
import {genericShiftPlanningPush} from
  "./shift-planning-notification-dispatch.js";
import {createShiftPlanningDigest as digest} from "./shift-planning-digest.js";
import type {ShiftPlanningPublicShiftDocument as Shift} from
  "./shift-planning-publication-contract.js";
import type {ShiftSheetsHumanWriteBackRow} from "./shift-sheets.js";
import {shiftSheetsDateFromCell, shiftSheetsHumanLiteral,
  shiftSheetsISOWeekKey} from "./shift-sheets-human-layout.js";
import {createShiftSheetsMemberResolver} from "./shift-sheets-import.js";

type Cells = readonly SheetsV4.Schema$ExtendedValue[];
type DirectoryEntry = {id: string; value: Record<string, unknown>};
type SheetRow = {
  sheetId: number; sheetName: string; rowNumber: number; values: Cells;
};
type Sources = {
  acceptedCase: ShiftCoverageCase;
  effects: ShiftCoverageEffects;
  submission: CoverageSubmission;
  shifts: readonly {id: string; value: Shift}[];
  members: readonly DirectoryEntry[];
  calendar: readonly {weekKey: string; date: string}[];
  sheetRows: readonly SheetRow[];
};
const fail = (detail: string): never => {
  const code = "delivery_reprojection_" + detail;
  throw Object.assign(new Error(code), {code});
};
const equal = (left: unknown, right: unknown, detail: string) => {
  if (digest(left) !== digest(right)) fail(detail);
};

const dateOf = (shift: Shift) => shift.date.toDate().toISOString().slice(0, 10);
const context = (shift: Shift) => ({
  assigned: shift.assignedUserIds, helper: shift.helperUserId,
  assignment: shift.assignmentRevision, document: shift.documentRevision,
  completion: shift.completion.state, revision: shift.completion.revision,
});

// The original administrative offer commits to all three neighboring
// assignments and their revisions before the acceptance transaction.
const reconstructEffects = (input: Sources) => {
  const {acceptedCase: c, effects, shifts} = input;
  const accepted = c.acceptedUserId;
  if (c.environment !== "develop" || c.type !== "delivery" ||
      c.revision !== 4 || c.status !== "accepted" || c.creditId !== null ||
      !accepted || c.offer?.source !== "admin" || c.offer.userId !== accepted ||
      c.absentUserId === accepted || c.positionIndex !== 0 ||
      shifts.length > 500 || new Set(shifts.map((s) => s.id)).size !==
        shifts.length) return fail("case");
  const deliveries = shifts.filter((s) => s.value.type === "delivery")
    .sort((a, b) => a.value.date.toMillis() - b.value.date.toMillis());
  const index = deliveries.findIndex((s) => s.id === c.shiftId);
  const target = deliveries[index];
  const prior = deliveries[index - 1];
  const next = deliveries[index + 1];
  if (!prior || !target || !next ||
      dateOf(target.value) !== "2026-11-25" ||
      dateOf(prior.value) !== "2026-11-18" ||
      new Set(deliveries.map((s) => dateOf(s.value))).size !==
        deliveries.length ||
      target.value.assignedUserIds.length !== 1 ||
      prior.value.assignedUserIds.length !== 1 ||
      next.value.assignedUserIds.length !== 1 ||
      target.value.assignedUserIds[0] !== accepted ||
      prior.value.helperUserId !== accepted ||
      target.value.helperUserId !== next.value.assignedUserIds[0] ||
      target.value.completion.state !== "uncompleted" ||
      prior.value.completion.state !== "uncompleted" ||
      target.value.status === "swap_pending" ||
      Math.min(target.value.assignmentRevision, target.value.documentRevision,
        prior.value.documentRevision) < 2 ||
      shiftCoverageOwnershipDigest(target.value) !== c.ownershipDigest) {
    return fail("neighborhood");
  }
  const formerTarget: Shift = {...target.value,
    assignedUserIds: [c.absentUserId],
    assignmentRevision: target.value.assignmentRevision - 1,
    documentRevision: target.value.documentRevision - 1};
  const formerPrior: Shift = {...prior.value, helperUserId: c.absentUserId,
    documentRevision: prior.value.documentRevision - 1};
  if (digest({target: context(formerTarget), previous: context(formerPrior),
    next: context(next.value)}) !== c.offer.assignmentContextDigest) {
    return fail("offer_context");
  }
  const rebuilt = buildShiftCoverageEffects({
    operationId: effects.operationId, action: "accept",
    previous: undefined, next: c,
    before: new Map([[target.id, formerTarget], [prior.id, formerPrior]]),
    writes: new Map([[target.id, target.value], [prior.id, prior.value]]),
  });
  equal(rebuilt, effects, "effects");
  if (rebuilt.notifications.length !== 4) return fail("recipients");
  return rebuilt;
};

type ProjectionInputs = Pick<Sources,
  "effects" | "submission" | "members" | "sheetRows">;

const readDirectory = (input: ProjectionInputs, acceptedUserId: string) => {
  const {members, effects} = input;
  if (!members.length || members.length > 500) return fail("members");
  const byId = new Map(members.map((member) => [member.id, member.value]));
  const labels = members.map(({id, value}) => {
    const name = value.displayName;
    const phone = value.phoneNumber ?? value.phone ?? "";
    if (typeof name !== "string" || !name.trim() || typeof phone !== "string") {
      return fail("member_label");
    }
    return {userId: id, names: [name], phones: [phone],
      eligibleTypes: ["delivery", "market"] as const};
  });
  const resolver = createShiftSheetsMemberResolver(labels);
  for (const notice of effects.notifications) {
    if (!coverageMember(byId.get(notice.userId)).active) {
      return fail("inactive_recipient");
    }
  }
  if (!coverageMember(byId.get(acceptedUserId))
    .eligible) return fail("ineligible_substitute");
  return {resolve: resolver.resolve, labels: new Map(labels.map(
    (member) => [member.userId, member]))};
};

const reconstructHumanRow = (
  change: ShiftCoverageEffects["changes"][number],
  sealed: ShiftSheetsHumanWriteBackRow,
  image: SheetRow,
  directory: ReturnType<typeof readDirectory>,
  visibleDate: string,
) => {
  const {before, after} = change;
  if (sealed.id !== after.id || !sealed.helper || sealed.before.length !== 1 ||
      sealed.before[0].values.length !== 6 ||
      sealed.rowNumber !== (after.date === "2026-11-18" ? 19 : 20) ||
      sealed.sheetId !== image.sheetId ||
      sealed.sheetName !== image.sheetName ||
      sealed.rowNumber !== image.rowNumber || image.values.length !== 6) {
    return fail("managed_range");
  }
  const cells = [...sealed.before[0].values];
  const literal = (i: number) =>
    shiftSheetsHumanLiteral({userEnteredValue: cells[i]});
  if (shiftSheetsDateFromCell(literal(0)) !== visibleDate) return fail("date");
  // The import reads the listed name and phone even when an explicit
  // replacement overrides them. Annotation formulas never identify people.
  const listed = directory.resolve(literal(1), literal(2));
  const annotation = cells[4].formulaValue == null ? literal(4).trim() : "";
  let observedId = listed;
  if (/^lo hace(?:\s|$)/i.test(annotation)) {
    const match = /^lo hace\s+(.+)$/i.exec(annotation);
    if (!match) return fail("replacement");
    observedId = directory.resolve(match[1], "");
    cells[4] = {};
  }
  if (![before.assignedUserIds[0], after.assignedUserIds[0]]
    .includes(observedId)) return fail("preimage_assignee");
  const member = directory.labels.get(after.assignedUserIds[0]);
  if (!member || directory.resolve(member.names[0], member.phones[0]) !==
      member.userId) return fail("member_label");
  cells[1] = {stringValue: member.names[0]};
  cells[2] = member.phones[0] ? {stringValue: member.phones[0]} : {};
  const nameFor = (id: string | null) => id ?
    directory.labels.get(id)?.names[0] ?? fail("helper_label") : "";
  const name = nameFor(after.helperUserId);
  if (![nameFor(before.helperUserId), name].includes(literal(5)) ||
      (after.helperUserId && directory.resolve(name, "") !==
        after.helperUserId)) return fail("helper_label");
  cells[5] = name ? {stringValue: name} : {};
  const rebuilt: ShiftSheetsHumanWriteBackRow = {
    id: after.id, sheetName: image.sheetName, sheetId: image.sheetId,
    rowNumber: image.rowNumber, assignedUserIds: after.assignedUserIds,
    before: sealed.before, after: [{values: cells}],
    helper: {userId: after.helperUserId, name},
  };
  equal(rebuilt, sealed, "frozen_cells");
  equal(cells, image.values, "observed_cells");
  return rebuilt;
};

const reconstructManagedProjection = (
  input: ProjectionInputs,
  resolveDate: (id: string, day: string) => string,
) => {
  const {submission, effects, sheetRows} = input;
  const [previous, target] = effects.changes;
  if (effects.changes.length !== 2 || effects.action !== "accept" ||
      previous.before.date !== "2026-11-18" ||
      target.before.date !== "2026-11-25" ||
      previous.before.type !== "delivery" ||
      target.before.type !== "delivery" ||
      target.before.assignedUserIds.length !== 1 ||
      target.after.assignedUserIds.length !== 1 ||
      previous.before.helperUserId !== target.before.assignedUserIds[0] ||
      target.before.assignedUserIds[0] === target.after.assignedUserIds[0]) {
    return fail("delivery_changes");
  }
  const accepted = target.after.assignedUserIds[0];
  equal(previous.after, {...previous.before, helperUserId: accepted},
    "predecessor_assignment");
  equal(target.after, {...target.before, assignedUserIds: [accepted]},
    "target_assignment");

  const ids = new Set<string>();
  for (const {before, after} of effects.changes) {
    for (const row of [before, after]) {
      row.assignedUserIds.forEach((id) => ids.add(id));
      if (row.helperUserId) ids.add(row.helperUserId);
    }
  }
  const recipients = [...ids].sort();
  if (recipients.length !== 4) return fail("recipients");
  const notices = recipients.map((userId) => ({
    userId, caseId: effects.caseId, caseRevision: effects.caseRevision,
    push: genericShiftPlanningPush("coverage-" +
      digest([effects.operationId, userId]).split(":").at(-1)),
  }));
  equal(notices, effects.notifications, "notice_plan");

  const directory = readDirectory(input, accepted);
  if (submission.operationId !== effects.operationId ||
      submission.humanRows.length !== 2 || sheetRows.length !== 2 ||
      new Set(sheetRows.map((r) => r.rowNumber)).size !== 2) {
    return fail("managed_range");
  }
  const humanRows = effects.changes.map((change, index) => {
    const sealed = submission.humanRows[index];
    const row = sheetRows.find((r) => r.rowNumber === sealed.rowNumber);
    if (!row) return fail("managed_range");
    return reconstructHumanRow(change, sealed, row, directory,
      resolveDate(change.after.id, change.after.date));
  });
  const rows = effects.changes.map((change) => change.after);
  equal(rows, submission.rows, "frozen_assignments");
  return {effects, submission: {operationId: effects.operationId,
    sourceDigest: submission.sourceDigest, rows, humanRows}};
};

/**
 * Rebuilds the delivery effect from the accepted case and current sources.
 * The packet-bound entry point also authenticates their reviewed digests.
 * @param {object} input Complete coverage sources and the workbook afterimage.
 * @return {object} Reconstructed effect and submission, without side effects.
 */
export function reconstructDevelopDeliveryAcceptance(input: Sources) {
  const effects = reconstructEffects(input);
  const {calendar, shifts} = input;
  if (calendar.length > 500 || calendar.some((c) =>
    c.weekKey !== shiftSheetsISOWeekKey(c.date)) ||
      new Set(calendar.map((c) => c.weekKey)).size !== calendar.length) {
    return fail("calendar");
  }
  const byWeek = new Map(calendar.map((c) => [c.weekKey, c.date]));
  const visibleDate = (date: string) =>
    byWeek.get(shiftSheetsISOWeekKey(date)) ?? date;
  return reconstructManagedProjection({...input, effects}, (id, day) => {
    const date = visibleDate(day);
    const matches = shifts.filter((s) => s.value.type === "delivery" &&
      visibleDate(dateOf(s.value)) === date);
    if (matches.length !== 1 || matches[0].id !== id) {
      return fail("calendar_routing");
    }
    return date;
  });
}

const requirePacketBinding = (input: ProjectionInputs &
  {packet: DeliveryExceptionPacket}) => {
  const {packet, effects, submission} = input;
  assertPacket(packet);
  const {effectsDigest, ...core} = effects;
  if (packet.caseId !== effects.caseId ||
      packet.operationId !== effects.operationId ||
      packet.effectsDigest !== effectsDigest ||
      digest(core) !== effectsDigest ||
      packet.submissionDigest !== digest(submission)) {
    return fail("packet_binding");
  }
};

const report = (result: ReturnType<typeof reconstructManagedProjection>,
  packet: DeliveryExceptionPacket) => {
  if (result.effects.effectsDigest !== packet.effectsDigest ||
      digest(result.submission) !== packet.submissionDigest) {
    return fail("rebuilt_binding");
  }
  return {effectsDigest: packet.effectsDigest,
    submissionDigest: packet.submissionDigest,
    recipientIds: result.effects.notifications.map((n) => n.userId),
    rowIds: result.submission.rows.map((r) => r.id), checkedCells: 12 as const};
};

/**
 * Checks the archived two-row projection against its frozen workbook dates.
 * @param {object} input Reviewed packet and archived evidence.
 * @return {object} Verified historical rows, recipients and digests.
 */
export function verifyArchivedDevelopDeliveryProjection(
  input: ProjectionInputs & {packet: DeliveryExceptionPacket},
) {
  requirePacketBinding(input);
  const rebuilt = reconstructManagedProjection(input, (_id, day) => day);
  return {kind: "archived-projection" as const, ...report(rebuilt,
    input.packet)};
}

/**
 * Proves the original effect and submission from current records and a
 * separate workbook afterimage. The version digest stays historical.
 * @param {object} input Reviewed packet, current sources and observed cells.
 * @return {object} Verified rows, recipients and original digests.
 */
export function proveDevelopDeliveryReprojection(
  input: Sources & {packet: DeliveryExceptionPacket},
) {
  requirePacketBinding(input);
  if (input.packet.caseId !== input.acceptedCase.id) {
    return fail("packet_binding");
  }
  const rebuilt = reconstructDevelopDeliveryAcceptance(input);
  return {kind: "current-reprojection" as const, ...report(rebuilt,
    input.packet)};
}
