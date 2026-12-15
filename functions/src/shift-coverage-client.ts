import {ShiftCoverageStoreContext} from "./shift-coverage-store-context.js";
import {firstDueOrdinaryShift} from "./shift-membership-lifecycle.js";
import {CoverageReserve, coverageSelectionRetainsSlot,
  refreshCoverageSelection} from "./shift-coverage-selection.js";
import {readCoverageNotificationInbox, readCoverageNotificationReference} from
  "./shift-coverage-notification.js";
import {readShiftCoverageChoices} from "./shift-coverage-choices.js";
import {Firestore} from "@google-cloud/firestore";
import {AppEnvironment, HttpRequestError, VerifiedIdentity} from
  "./backend-security.js";
import {readShiftCoverageActor} from "./shift-coverage-access.js";
import {createShiftPlanningDigest as digest} from "./shift-planning-digest.js";
import {coverageId, rejectCoverage, ShiftCoverageCase,
  SHIFT_COVERAGE_POLICY_REVISION} from "./shift-coverage.js";
import {parseShiftCoverageCredit} from "./shift-credit-unit.js";
import {parseShiftPlanningPublicShiftDocument} from
  "./shift-planning-publication-contract.js";
import {captureShiftPlanningWriterAuthority} from
  "./shift-planning-writer-authority.js";
import {requireProvisionalCreditPublication} from
  "./shift-credit-publication.js";

export type ShiftCoverageQuery = {schemaVersion: 1;
  environment: AppEnvironment} &
  ({action: "overview"} | {action: "detail"; caseId: string} |
    {action: "notification"; eventId: string});

export const parseShiftCoverageQuery = (value: unknown): ShiftCoverageQuery => {
  const body = value as ShiftCoverageQuery;
  if (!body || typeof body !== "object" ||
      Object.getPrototypeOf(body) !== Object.prototype ||
      body.schemaVersion !== 1 ||
      !["develop", "production"].includes(body.environment) ||
      !["overview", "detail", "notification"].includes(body.action) ||
      Object.keys(body).sort().join() !== (body.action === "overview" ?
        "action,environment,schemaVersion" :
        body.action === "detail" ? "action,caseId,environment,schemaVersion" :
          "action,environment,eventId,schemaVersion")) {
    return rejectCoverage("invalid_coverage_query");
  }
  if (body.action === "overview") return {...body};
  return body.action === "detail" ?
    {...body, caseId: coverageId(body.caseId)} :
    {...body, eventId: coverageId(body.eventId)};
};

const visibleCase = (
  value: ShiftCoverageCase,
  actor: {memberId: string; eligible: boolean; admin: boolean},
) => actor.admin || [value.absentUserId, value.openedByUserId,
  value.acceptedUserId, value.offer?.userId].includes(actor.memberId) ||
  value.selection?.volunteers.some((item) => item.userId === actor.memberId) ||
  value.selection?.attemptedUserIds.includes(actor.memberId) ||
  (actor.eligible && ["open", "offered"].includes(value.status));

/**
 * Project case state without candidate lists, exclusion reasons or draw inputs.
 * Member views contain only their own offer/volunteering and public assignment;
 * administrative context is explicit and never spread from a stored record.
 * @param {object} input Transactional case, actor, shift and authority.
 * @return {object} JSON-safe contract shared by both native platforms.
 */
export const projectShiftCoverageCase = (input: {
  value: ShiftCoverageCase; memberId: string; admin: boolean;
  scheduledAtMillis: number; shiftRevision: number; writable: boolean;
  nowMillis?: number;
}) => {
  const {value, memberId, admin} = input;
  const selection = value.selection && value.status === "open" &&
    input.nowMillis !== undefined ?
    refreshCoverageSelection(value.selection, input.nowMillis) :
    value.selection;
  if (selection?.timing && (selection.timing.openedAtMillis !==
      value.createdAtMillis || selection.timing.scheduledAtMillis !==
      input.scheduledAtMillis)) {
    return rejectCoverage("invalid_coverage_timing");
  }
  const offer = value.offer && (admin || value.offer.userId === memberId) ? {
    userId: value.offer.userId, source: value.offer.source,
    expiresAtMillis: value.offer.expiresAtMillis} : null;
  return {caseId: value.id, shiftId: value.shiftId, type: value.type,
    positionIndex: value.positionIndex, status: value.status,
    revision: value.revision, shiftRevision: input.shiftRevision,
    scheduledAtMillis: input.scheduledAtMillis, writable: input.writable,
    absentUserId: value.absentUserId, acceptedUserId: value.acceptedUserId,
    offer, selectionPhase: selection?.phase ?? null,
    ...(selection?.timing ? {
      phaseClosesAtMillis: selection.timing.phaseClosesAtMillis} : {}),
    volunteerClosesAtMillis: selection?.volunteerClosesAtMillis ?? null,
    volunteered: value.selection?.volunteers.some((item) =>
      item.userId === memberId && !item.withdrawn) ?? false,
    hasVolunteered: value.selection?.volunteers.some((item) =>
      item.userId === memberId) ?? false,
    drawCommitted: Boolean(value.selection?.draw),
    drawAvailableAtMillis: value.selection?.draw?.availableAtMillis ?? null,
    updatedAtMillis: value.updatedAtMillis,
    openedByMe: value.openedByUserId === memberId,
    canResumeAdmin: Boolean(admin && value.status === "cancelled" &&
      coverageSelectionRetainsSlot(value.selection)),
    administration: admin ? {openedByUserId: value.openedByUserId,
      reason: value.reason,
      ...(selection?.drawFailure ? {drawFailure: {
        code: selection.drawFailure.code,
        reportedAtMillis: selection.drawFailure.reportedAtMillis}} : {}),
      volunteerCount: value.selection?.volunteers.filter((item) =>
        !item.withdrawn).length ?? 0} : null};
};

/**
 * Read-only, transactionally consistent local inbox/detail and own accounting.
 * Bounds reject explicitly rather than returning a silently partial inbox.
 * Session links, roles and maintenance are re-read even for historical details.
 * @param {Firestore} db The fixed-emulator store's client.
 * @param {Function} nowMillis Trusted clock, evaluated on every retry.
 * @param {object} policy Explicit local deadlines and configured capability.
 * @param {object} context Shared environment and transactional readiness fence.
 * @return {Function} Query adapter; no internal records escape its projections.
 */
export const createShiftCoverageClientReader = (
  db: Firestore, nowMillis: () => number,
  policy: {maximumOfferWindowMillis: number;
    volunteerWindowMillis: number | null;
    drawAvailable: boolean; selectionRequired?: boolean},
  context?: ShiftCoverageStoreContext,
) => async (value: unknown, identity: VerifiedIdentity) => {
  if (!context) requireProvisionalCreditPublication("develop");
  const query = parseShiftCoverageQuery(value);
  const environment = context?.environment ?? "develop";
  if (query.environment !== environment) {
    return rejectCoverage("invalid_coverage_environment");
  }
  const root = `${environment}/plus-collections`;
  return db.runTransaction(async (transaction) => {
    await context?.requireReady(transaction);
    const actor = await readShiftCoverageActor(
      db, transaction, identity, environment);
    const now = nowMillis();
    if (!Number.isSafeInteger(now) || now < 0) {
      return rejectCoverage("invalid_coverage_clock");
    }
    const maintenance = await transaction.get(
      db.doc(`${root}/shiftPlanningState/current`));
    let authority = null;
    try {
      authority = captureShiftPlanningWriterAuthority(maintenance.data());
    } catch (error) {
      if (!(error instanceof HttpRequestError) ||
          error.code !== "shift_planning_maintenance") throw error;
    }
    const notification = query.action === "notification" ?
      await readCoverageNotificationReference(
        db, transaction, actor.memberId, query.eventId, environment) : null;
    const caseId = query.action === "detail" ? query.caseId :
      notification?.caseId;
    const cases = caseId ? [await transaction.get(
      db.doc(`${root}/shiftCoverageCases/${caseId}`))] :
      (await transaction.get(db.collection(`${root}/shiftCoverageCases`)
        .orderBy("__name__").limit(251))).docs;
    if (cases.length > 250) return rejectCoverage("coverage_read_limit");
    const visible = cases.flatMap((document) => {
      if (!document.exists) return [];
      const stored = document.data();
      const item = stored?.value as ShiftCoverageCase;
      if (!item || stored?.digest !== digest(item) ||
          item.id !== document.id || item.environment !== environment ||
          item.policyRevision !== SHIFT_COVERAGE_POLICY_REVISION) {
        return rejectCoverage("invalid_coverage_case");
      }
      // A verified delivered reference also grants the affected colleague the
      // same minimal projection, never the administrative absence context.
      return visibleCase(item, actor) || notification?.caseId === item.id ?
        [{item, authority: stored?.authority}] : [];
    });
    if (caseId && (!visible.length || (notification &&
      visible[0].item.revision < notification.caseRevision))) {
      return rejectCoverage(notification ? "coverage_notification_unavailable" :
        "coverage_case_unavailable");
    }
    const shifts = visible.length ? await transaction.getAll(...visible.map(
      ({item}) => db.doc(`${root}/shifts/${coverageId(item.shiftId)}`))) : [];
    const projected = visible.map(({item, authority: captured}, index) => {
      const document = shifts[index];
      const shift = parseShiftPlanningPublicShiftDocument({
        targetPath: document.ref.path, value: document.data()});
      return projectShiftCoverageCase({value: item, ...actor, nowMillis: now,
        scheduledAtMillis: shift.date.toMillis(),
        shiftRevision: shift.documentRevision,
        writable: Boolean(authority &&
          digest(authority) === digest(captured))});
    }).sort((a, b) => a.scheduledAtMillis - b.scheduledAtMillis ||
      (a.caseId < b.caseId ? -1 : a.caseId > b.caseId ? 1 : 0));
    const credits = await transaction.get(db.collection(
      `${root}/shiftCoverageCredits`).where("userId", "==", actor.memberId)
      .limit(251));
    const reserves = await transaction.get(db.collection(
      `${root}/shiftCoverageReserves`).where("userId", "==", actor.memberId)
      .limit(3));
    if (credits.size > 250 || reserves.size > 2) {
      return rejectCoverage("coverage_read_limit");
    }
    const ordinary = policy.selectionRequired && reserves.docs.some(
      (document) => document.data().active) ? await transaction.get(
        db.collection(`${root}/shifts`).limit(1001)) : null;
    if (ordinary && ordinary.size > 1000) {
      return rejectCoverage("membership_source_limit");
    }
    const ordinaryShifts = ordinary?.docs.map((document) => ({
      id: document.id, shift: parseShiftPlanningPublicShiftDocument({
        targetPath: document.ref.path, value: document.data()})})) ?? [];
    const choices = await readShiftCoverageChoices(
      db, transaction, {...actor, visibleMemberIds: projected.flatMap((item) =>
        [item.absentUserId, item.acceptedUserId, item.offer?.userId]
          .filter((id): id is string => Boolean(id)))},
      now, Boolean(authority), environment);
    // Each offer ID is the command operation that created its inbox entry.
    const currentOfferExpirations = new Map<string, number>();
    for (const {item} of visible) {
      const offer = item.offer;
      if (item.status === "offered" && offer?.userId === actor.memberId &&
          offer.expiresAtMillis > now) {
        currentOfferExpirations.set(offer.id, offer.expiresAtMillis);
      }
    }
    const notifications = await readCoverageNotificationInbox(
      db, transaction, actor.memberId, environment, currentOfferExpirations);
    return {...choices, notifications, notification, schemaVersion: 1,
      environment,
      memberId: actor.memberId,
      isAdmin: actor.admin, eligible: actor.eligible, serverTimeMillis: now,
      policyRevision: SHIFT_COVERAGE_POLICY_REVISION, policy: {...policy},
      cases: projected,
      credits: credits.docs.map((document) => {
        const credit = parseShiftCoverageCredit(document.data());
        if (credit.id !== document.id) {
          return rejectCoverage("invalid_coverage_credit");
        }
        return {creditId: credit.id, shiftId: credit.shiftId, type: credit.type,
          state: credit.state, earnedAtMillis: credit.earnedAtMillis,
          consumedAtMillis: credit.state === "consumed" ?
            credit.consumedAtMillis : null};
      }),
      reserves: reserves.docs.map((document) => {
        const reserve = document.data() as CoverageReserve;
        if (!["delivery", "market"].includes(reserve.type) ||
            document.id !== digest([reserve.type, actor.memberId])
              .split(":").at(-1) || typeof reserve.active !== "boolean" ||
            !Number.isSafeInteger(reserve.enteredAtMillis) ||
            reserve.enteredAtMillis < 0 || reserve.enteredAtMillis > now) {
          return rejectCoverage("invalid_coverage_reserve");
        }
        const due = reserve.active && policy.selectionRequired ?
          firstDueOrdinaryShift(reserve, ordinaryShifts, now) : undefined;
        return {type: reserve.type, active: reserve.active && !due,
          enteredAtMillis: reserve.enteredAtMillis};
      })};
  });
};
