import {
  DocumentSnapshot,
  Firestore,
  Timestamp,
  Transaction,
} from "@google-cloud/firestore";
import type {sheets_v4 as SheetsV4} from "googleapis";
import {
  coverageId,
  coverageMember,
  rejectCoverage,
} from "./shift-coverage.js";
import {
  coverageSheetRow,
  ShiftCoverageEffects,
} from "./shift-coverage-effects.js";
import {
  completeCoverageWorkbook,
  CoverageSubmission,
  requireCoverageWorkbookOwnership,
} from "./shift-coverage-effects-worker.js";
import {releaseCoverageInbox} from "./shift-coverage-inbox.js";
import {isVerifiedCoverageProjection} from "./shift-coverage-projection.js";
import {requireCoverageParticipants} from "./shift-coverage-store-context.js";
import type {
  CoverageWorkbookFence,
  CoverageWorkbookFenceScope,
} from "./shift-coverage-workbook-fence.js";
import {createShiftPlanningDigest as digest} from "./shift-planning-digest.js";
import {DEVELOP_HISTORICAL_WORKBOOK} from "./shift-planning-historical-risk.js";
import {genericShiftPlanningPush} from
  "./shift-planning-notification-dispatch.js";
import {parseShiftPlanningPublicShiftDocument} from
  "./shift-planning-publication-contract.js";
import {
  parseShiftCoverageSheetsSubmission,
  requireShiftSheetsWorkbookVersion,
} from "./shift-planning-sheets-submission.js";
import {
  assertShiftPlanningWriterAuthority,
  captureShiftPlanningWriterAuthority,
} from "./shift-planning-writer-authority.js";
import type {ShiftSheetsConfig} from "./shift-sheets-config.js";
import {createShiftSheetsAdapter} from "./shift-sheets.js";

const root = "develop/plus-collections";
type Input = {
  firestore: Firestore;
  config: ShiftSheetsConfig;
  participants: ReadonlySet<string>;
  requireReady(tx: Transaction): Promise<void>;
  workbookFence: CoverageWorkbookFence;
  sheets: Pick<SheetsV4.Resource$Spreadsheets, "get">;
  readWorkbookVersion(): Promise<string>;
  nowMillis(): number;
};
const version = (s: DocumentSnapshot) => [
  s.ref.path,
  s.updateTime?.seconds ?? null,
  s.updateTime?.nanoseconds ?? null,
];

const exact = (condition: unknown, code: string): void => {
  if (!condition) rejectCoverage(code);
};

/**
 * Operator-only continuation of a frozen Develop delivery acceptance. The
 * existing receipt stays reserved while the external workbook guard is held.
 * Durable authorization is bound to the original operator and evidence. Only
 * the four deterministic inboxes, partition, reservation, effect and audit
 * receipt can change. A replay reads the commit independently of later pushes.
 * @param {object} input Server-owned Firestore, read-only workbook and control.
 * @return {object} Authority inspection and scoped reconciliation.
 */
export const createDevelopCoverageAcceptanceReconciliation = (
  input: Input,
) => {
  const {firestore: db, config} = input;
  const projectId: unknown = Reflect.get(db, "projectId");
  const emulator = process.env.FIRESTORE_EMULATOR_HOST;
  const local = projectId === "demo-reguerta-hu084-coverage" &&
    process.env.GCLOUD_PROJECT === projectId && emulator === "127.0.0.1:8798";
  exact(db.databaseId === "(default)" && (local ||
    (projectId === "reguerta-9f27f" && !emulator &&
      config.workbookId === DEVELOP_HISTORICAL_WORKBOOK)),
  "coverage_reconciliation_develop_required");
  const participants = new Set(input.participants);
  exact(
    config.environment === "develop" && participants.size,
    "coverage_reconciliation_develop_required",
  );
  const ref = (group: string, id: string) =>
    db.doc(root + "/" + group + "/" + id);
  const adapter = createShiftSheetsAdapter({
    config,
    sheets: {
      get: input.sheets.get.bind(input.sheets),
      batchUpdate: async () =>
        rejectCoverage("coverage_reconciliation_read_only"),
    },
  });
  const load = async (
    tx: Transaction,
    operationId: string,
    actorId: string,
  ) => {
    await input.requireReady(tx);
    requireCoverageParticipants(participants, [actorId]);
    const [effect, receipt, state, pointer, policy] = await tx.getAll(
      ref("shiftCoverageEffects", operationId),
      ref("shiftCoverageOperations", operationId),
      ref("shiftPlanningState", "current"),
      ref("shiftPlanningState", "sheetsSubmission"),
      ref("shiftPlanningState", "sourcePolicy"),
    );
    const val = effect.get("value") as ShiftCoverageEffects | undefined;
    if (
      !val ||
      val.environment !== "develop" ||
      val.action !== "accept" ||
      val.schemaVersion !== 1 ||
      val.operationId !== operationId ||
      effect.get("state") !== "reconciliationRequired"
    ) {
      return rejectCoverage(
        "coverage_reconciliation_frozen_acceptance_required",
      );
    }
    const {effectsDigest, ...effectCore} = val;
    const result = receipt.get("result");
    const command = receipt.get("command");
    const acceptingMember = receipt.get("actorMemberId");
    const authUid = receipt.get("authUid");
    exact(
      digest(effectCore) === effectsDigest &&
        receipt.get("effectsDigest") === effectsDigest &&
        command?.caseId === val.caseId &&
        command.operationId === operationId &&
        command.action === "accept" &&
        acceptingMember === result?.acceptedUserId &&
        (!authUid || typeof authUid === "string") &&
        receipt.get("commandDigest") === digest({actorId: acceptingMember,
          command, ...(authUid === undefined ? {} : {authUid})}) &&
        result?.environment === "develop" &&
        result.type === "delivery" &&
        result.status === "accepted" &&
        result.id === val.caseId &&
        result.revision === val.caseRevision &&
        receipt.get("previousRevision") === result.revision - 1 &&
        digest(result) === val.caseDigest &&
        !val.drawFailureNotice &&
        !val.projectionOperationId,
      "coverage_effects_changed",
    );
    const released = effect.get("deliveredTo");
    exact(
      effect.get("completedAt") == null &&
        (released === undefined || (Array.isArray(released) &&
          released.length === 0)) &&
        !effect.get("projection") &&
        val.changes.length === 2 &&
        new Set(val.changes.map((c) => c.after.id)).size === 2 &&
        val.changes.every(
          (c) =>
            c.before.id === c.after.id &&
            c.after.type === "delivery" &&
            c.before.type === "delivery",
        ) &&
        val.changes.some((c) => c.after.id === result.shiftId),
      "coverage_effects_changed",
    );
    const recipients = val.notifications.map((n) => n.userId);
    requireCoverageParticipants(participants, [
      ...recipients,
      result.openedByUserId,
      result.absentUserId,
      result.acceptedUserId,
    ]);
    const expectedIds = new Set<string>([
      result.absentUserId,
      result.acceptedUserId,
    ]);
    for (const c of val.changes) {
      for (const id of [
        ...c.before.assignedUserIds,
        ...c.after.assignedUserIds,
        c.before.helperUserId,
        c.after.helperUserId,
      ]) {
        if (id) expectedIds.add(id);
      }
    }
    exact(
      recipients.length === 4 &&
        digest(recipients) === digest([...expectedIds].sort()) &&
        val.notifications.every(
          (n) =>
            n.caseId === val.caseId &&
            n.caseRevision === val.caseRevision &&
            digest(n.push) ===
              digest(
                genericShiftPlanningPush(
                  "coverage-" +
                    digest([operationId, n.userId]).split(":").at(-1),
                ),
              ),
        ),
      "coverage_reconciliation_notices_changed",
    );
    const [current, slot, shifts, users, calendar, pushes] =
      await Promise.all([
        tx.get(ref("shiftCoverageCases", coverageId(val.caseId))),
        tx.get(
          ref(
            "shiftCoverageSlots",
            digest([result.shiftId, String(result.positionIndex)])
              .split(":")
              .at(-1) as string,
          ),
        ),
        tx.get(db.collection(root + "/shifts").limit(501)),
        tx.get(db.collection(root + "/users").limit(501)),
        tx.get(db.collection(root + "/deliveryCalendar").limit(501)),
        tx.get(effect.ref.collection("pushes").limit(1)),
      ]);
    exact(
      [shifts, users, calendar].every((q) => q.size <= 500),
      "coverage_effects_source_limit",
    );
    const admin = users.docs.find((d) => d.id === actorId);
    exact(
      admin && coverageMember(admin.data()).admin,
      "coverage_admin_required",
    );
    exact(
      slot.get("caseId") === val.caseId &&
        current.get("acceptanceOperationId") === operationId &&
        current.get("digest") === val.caseDigest &&
        digest(current.get("value")) === val.caseDigest,
      "coverage_effects_superseded",
    );
    const authority = captureShiftPlanningWriterAuthority(state.data());
    if (!authority?.activeDigest) {
      return rejectCoverage("coverage_effects_authority_changed");
    }
    for (const snap of [current, effect]) {
      assertShiftPlanningWriterAuthority({
        capturedValue: snap.get("authority"),
        currentStateValue: state.data(),
        changedCode: "coverage_effects_authority_changed",
        changedMessage: "Acceptance authority changed",
      });
    }
    for (const c of val.changes) {
      const snap = shifts.docs.find((d) => d.id === c.after.id);
      if (!snap) {
        return rejectCoverage("coverage_effects_source_changed");
      }
      const shift = parseShiftPlanningPublicShiftDocument({
        targetPath: snap.ref.path,
        value: snap.data(),
      });
      exact(
        shift.writeEpoch === authority.writeEpoch &&
          shift.bundleRevision === authority.activeRevision &&
          shift.bundleDigest === authority.activeDigest &&
          digest(coverageSheetRow(snap.id, shift)) === digest(c.after),
        "coverage_effects_source_changed",
      );
    }
    const sourceDigest = digest(
      [shifts, users, calendar].map((q) =>
        q.docs.map((d) => [
          d.id,
          d.updateTime.seconds,
          d.updateTime.nanoseconds,
        ]),
      ),
    );
    const submission = effect.get("submission") as
      | CoverageSubmission
      | undefined;
    const submissionDigest = effect.get("submissionDigest");
    if (
      !submission ||
      submission.operationId !== operationId ||
      digest(submission) !== submissionDigest ||
      submission.sourceDigest !== sourceDigest ||
      digest(submission.rows) !==
        digest(val.changes.map((c) => c.after))
    ) {
      return rejectCoverage("coverage_effects_source_changed");
    }
    const workbook = parseShiftCoverageSheetsSubmission(
      effect.get("workbookSubmission"),
    );
    if (
      !workbook.batch ||
      workbook.evidence ||
      workbook.workbookId !== config.workbookId ||
      workbook.environment !== "develop" ||
      workbook.effectsDigest !== effectsDigest ||
      workbook.operationId !== operationId ||
      workbook.sourceDigest !== sourceDigest ||
      workbook.claim.partitions.length !== 1 ||
      workbook.claim.partitions[0].type !== "delivery"
    ) {
      return rejectCoverage("coverage_effects_receipt_required");
    }
    const batch = workbook.batch;
    const owned = requireCoverageWorkbookOwnership({
      policy,
      pointer,
      receipt: workbook,
    });
    for (const id of recipients) {
      const user = users.docs.find((d) => d.id === id);
      exact(
        user && coverageMember(user.data()).active,
        "coverage_reconciliation_notices_changed",
      );
    }
    const inboxRefs = val.notifications.map((n) =>
      db.doc(
        root +
          "/users/" +
          n.userId +
          "/notificationInbox/" +
          n.push.data.eventId,
      ),
    );
    const eventIds = val.notifications.map((n) => n.push.data.eventId);
    const history = db.collection(root +
      "/shiftCoverageProjectionState/pushRetries/operations");
    const [inboxes, attempts] = await Promise.all([
      tx.getAll(...inboxRefs),
      tx.get(history.where("eventId", "in", eventIds).limit(1)),
    ]);
    exact(
      pushes.empty && attempts.empty &&
        inboxes.every((s) => !s.exists),
      "coverage_reconciliation_prior_delivery",
    );
    const evidenceDigest = digest([
      actorId,
      [...participants].sort(),
      sourceDigest,
      ...[
        effect,
        receipt,
        state,
        pointer,
        policy,
        current,
        slot,
        ...inboxes,
      ].map(version),
    ]);
    return {
      effect,
      val,
      submission,
      owned,
      workbook,
      users,
      recipients,
      authority,
      batch,
      evidenceDigest,
      submissionDigest,
      sourceDigest,
    };
  };

  const scopeFor = (source: Awaited<ReturnType<typeof load>>,
    operationId: string, actorId: string,
    recoveryId: string): CoverageWorkbookFenceScope => {
    return {
      environment: "develop",
      workbookId: config.workbookId,
      operationId,
      recoveryId,
      actorId,
      caseId: source.val.caseId,
      caseRevision: source.val.caseRevision,
      effectsDigest: source.val.effectsDigest,
      submissionDigest: source.submissionDigest,
      sourceDigest: source.sourceDigest,
      projectionDigest: source.batch.projectionDigest,
      requestDigest: source.batch.requestDigest,
      evidenceDigest: source.evidenceDigest,
      stateRevision: source.authority.stateRevision,
      writeEpoch: source.authority.writeEpoch,
      authorityDigest: digest(source.authority),
    };
  };
  const approvalFor = (operationId: string, actorId: string, recoveryId: string,
    evidenceDigest: string) => ({schemaVersion: 1, operationId, actorId,
    recoveryId, evidenceDigest});
  const prepare = async (
    operation: string, actor: string, recovery: string,
  ) => {
    const operationId = coverageId(operation);
    const actorId = coverageId(actor);
    const recoveryId = coverageId(recovery);
    const source = await db.runTransaction((tx) => load(tx, operationId,
      actorId), {readOnly: true});
    const effect = source.effect.ref.path;
    const authorization = approvalFor(operationId, actorId, recoveryId,
      source.evidenceDigest);
    return {scope: scopeFor(source, operationId, actorId, recoveryId),
      recipients: source.recipients, authorization,
      authorizationPath: effect + "/workbookReconciliationAuthorizations/" +
        recoveryId,
      writes: {create: [
        ...source.val.notifications.map((n) => root + "/users/" + n.userId +
          "/notificationInbox/" + n.push.data.eventId),
        effect + "/workbookReconciliations/" + recoveryId,
      ], update: [effect, root + "/shiftPlanningState/sourcePolicy"],
      set: [root + "/shiftPlanningState/sheetsSubmission"]}};
  };
  const inspect = async (operation: string, actor: string) => {
    const operationId = coverageId(operation);
    const actorId = coverageId(actor);
    const s = await db.runTransaction(
      (tx) => load(tx, operationId, actorId),
      {readOnly: true},
    );
    return {
      caseId: s.val.caseId,
      caseRevision: s.val.caseRevision,
      actorId,
      operationId,
      evidenceDigest: s.evidenceDigest,
      recipients: s.recipients,
      workbookId: config.workbookId,
    };
  };
  const reconcile = async (
    operation: string,
    actor: string,
    recovery: string,
  ) => {
    const operationId = coverageId(operation);
    const actorId = coverageId(actor);
    const recoveryId = coverageId(recovery);
    requireCoverageParticipants(participants, [actorId]);
    const effectRef = ref("shiftCoverageEffects", operationId);
    const authorization = effectRef
      .collection("workbookReconciliationAuthorizations")
      .doc(recoveryId);
    const journal = effectRef
      .collection("workbookReconciliations")
      .doc(recoveryId);
    const readAdmission = async (tx: Transaction) => {
      await input.requireReady(tx);
      const [auth, result, admin] = await tx.getAll(
        authorization,
        journal,
        ref("users", actorId),
      );
      exact(
        admin.exists && coverageMember(admin.data()).admin,
        "coverage_admin_required",
      );
      const approval = auth.data();
      if (
        !approval ||
        typeof approval.evidenceDigest !== "string" ||
        digest(approval) !== digest(approvalFor(operationId, actorId,
          recoveryId, approval.evidenceDigest))
      ) {
        return rejectCoverage(
          "coverage_recovery_authorization_required",
        );
      }
      const authorizationDigest = digest(approval);
      if (result.exists) {
        const done = await tx.get(effectRef);
        const intents = done.get("value.notifications") as
          ShiftCoverageEffects["notifications"] | undefined;
        exact(
          result.get("authorizationDigest") === authorizationDigest &&
            result.get("actorId") === actorId &&
            result.get("recoveryId") === recoveryId &&
            result.get("operationId") === operationId &&
            result.get("evidenceDigest") === approval.evidenceDigest &&
            done.get("recoveryId") === recoveryId &&
            isVerifiedCoverageProjection(done) &&
            done.get("state") === "completed" &&
            done.get("value.environment") === "develop" &&
            done.get("value.action") === "accept" &&
            done.get("value.operationId") === operationId &&
            intents?.length === 4 &&
            digest(intents.map((n) => n.userId)) ===
              digest(result.get("deliveredTo")) &&
            digest(done.get("deliveredTo")) ===
              digest(result.get("deliveredTo")),
          "coverage_recovery_authorization_changed",
        );
      }
      return {auth, result, approval, authorizationDigest};
    };
    const initial = await db.runTransaction(
      async (tx) => {
        const admission = await readAdmission(tx);
        if (admission.result.exists) return {admission, source: null};
        const source = await load(tx, operationId, actorId);
        exact(
          source.evidenceDigest === admission.approval.evidenceDigest,
          "coverage_recovery_authorization_changed",
        );
        return {admission, source};
      },
      {readOnly: true},
    );
    const {source} = initial;
    if (!source) {
      return {
        state: "completed" as const,
        replayed: true,
        deliveredTo: initial.admission.result.get(
          "deliveredTo",
        ) as string[],
      };
    }
    const scope = scopeFor(source, operationId, actorId, recoveryId);
    return input.workbookFence.withFence(scope, async (held) => {
      const before = requireShiftSheetsWorkbookVersion(
        await input.readWorkbookVersion(),
      );
      const projection = await adapter.inspect(source.submission);
      const after = requireShiftSheetsWorkbookVersion(
        await input.readWorkbookVersion(),
      );
      if (
        before !== after ||
        BigInt(after) <=
          BigInt(source.workbook.beforeWorkbookRevision) ||
        projection.kind !== "verified" ||
        projection.operationId !== operationId ||
        projection.projectionDigest !== scope.projectionDigest ||
        projection.readBackDigest !== scope.projectionDigest
      ) {
        return rejectCoverage("coverage_effects_readback_required");
      }
      await held.recheck({workbookRevision: after,
        workbookDigest: projection.readBackDigest});
      return db.runTransaction(async (tx) => {
        const admission = await readAdmission(tx);
        exact(
          admission.authorizationDigest ===
            initial.admission.authorizationDigest &&
            admission.auth.updateTime?.isEqual(
              initial.admission.auth.updateTime as Timestamp,
            ),
          "coverage_recovery_authorization_changed",
        );
        if (admission.result.exists) {
          await held.assertHeldInTransaction(tx);
          return {
            state: "completed" as const,
            replayed: true,
            deliveredTo: admission.result.get(
              "deliveredTo",
            ) as string[],
          };
        }
        const fresh = await load(tx, operationId, actorId);
        exact(
          fresh.evidenceDigest === scope.evidenceDigest &&
            fresh.evidenceDigest === admission.approval.evidenceDigest,
          "coverage_recovery_authorization_changed",
        );
        await held.assertHeldInTransaction(tx);
        const now = input.nowMillis();
        exact(
          Number.isSafeInteger(now) &&
            now >= fresh.batch.submittedAt.toMillis(),
          "invalid_coverage_clock",
        );
        const deliveredTo = releaseCoverageInbox({
          db,
          tx,
          value: fresh.val,
          users: fresh.users,
          now,
        });
        exact(
          digest(deliveredTo) === digest(source.recipients),
          "coverage_reconciliation_notices_changed",
        );
        const verified = completeCoverageWorkbook({
          tx,
          owned: fresh.owned,
          receipt: fresh.workbook,
          evidence: {
            workbookRevision: after,
            partitionDigest: digest({
              projectionDigest: projection.projectionDigest,
            }),
          },
        });
        tx.update(effectRef, {
          state: "completed",
          completedAt: Timestamp.fromMillis(now),
          workbookSubmission: verified,
          projection,
          deliveredTo,
          recoveryId,
        });
        tx.create(journal, {
          schemaVersion: 1,
          operationId,
          actorId,
          recoveryId,
          deliveredTo,
          workbookRevision: after,
          projectionDigest: projection.projectionDigest,
          authorityDigest: scope.authorityDigest,
          bindingDigest: digest(scope),
          ...(held.historicalException && {
            historicalException: held.historicalException,
          }),
          evidenceDigest: fresh.evidenceDigest,
          authorizationDigest: admission.authorizationDigest,
          completedAt: Timestamp.fromMillis(now),
        });
        return {
          state: "completed" as const,
          replayed: false,
          deliveredTo,
        };
      });
    });
  };
  return {inspect, prepare, reconcile};
};
