import {DocumentSnapshot, FieldPath, Firestore, Transaction} from
  "@google-cloud/firestore";
import {AppEnvironment, HttpRequestError, VerifiedIdentity} from
  "./backend-security.js";
import {readShiftCoverageActor} from "./shift-coverage-access.js";
import {coverageId, SHIFT_COVERAGE_POLICY_REVISION} from "./shift-coverage.js";
import {SHIFT_COVERAGE_BOOTSTRAP_COLLECTIONS,
  ShiftCoverageBootstrapDecision, ShiftCoverageBootstrapPlan,
  ShiftCoverageBootstrapSnapshot, parseShiftCoverageBootstrapDecision,
  developCoverageBootstrapAuthorityDigest, planShiftCoverageBootstrap} from
  "./shift-coverage-bootstrap.js";
import {createShiftPlanningDigest as digest} from "./shift-planning-digest.js";
import {prepareShiftPlanningFirestoreTransaction} from
  "./shift-planning-firestore-transaction-manifest.js";
import {ShiftPlanningClosedBarrierScope,
  verifyDevelopCoverageBootstrapHistoricalBarrierEvidence as verifyHistorical,
  verifyShiftPlanningIntakeBarrierEvidence} from
  "./shift-planning-intake-barrier.js";
import {decodeShiftPlanningFirestoreDocument,
  encodeShiftPlanningFirestoreValue} from
  "./shift-planning-publication-contract.js";
import {DEVELOP_COVERAGE_BOOTSTRAP_RISK_TARGET} from
  "./shift-coverage-bootstrap-historical-risk.js";
import {parseShiftPlanningMaintenanceState} from "./shift-planning-wire.js";
import {parseShiftPlanningWorkbookPartition} from
  "./shift-planning-firestore-sync-command-repository.js";
import {parseShiftSheetsWorkbookSubmission} from
  "./shift-planning-sheets-submission.js";
import {createTrustedDevelopCoverageBootstrapHistoricalBarrierAdapter,
  createTrustedShiftPlanningIntakeBarrierAdapter,
  ShiftPlanningIntakeBarrierFailureClosurePersistence,
  ShiftPlanningTrustedIntakeBarrierControlPlane} from
  "./shift-planning-trusted-intake-barrier-adapter.js";

type HistoricalAuthorization = {
  mode: "develop-coverage-initialization";
  riskDigest: string;
  operatorPrincipalId: string;
  firebaseActorUidDigest: string;
  evidenceDigest: string;
  authorityDigest: string;
};
export type ShiftCoverageBootstrapReceipt = ({
  schemaVersion: 1; barrierAuthorization?: never;
} | {
  schemaVersion: 2; barrierAuthorization: HistoricalAuthorization;
}) & {
  environment: AppEnvironment;
  policyRevision: typeof SHIFT_COVERAGE_POLICY_REVISION;
  operationId: string;
  state: "completed";
  sourceDigest: string;
  decisionDigest: string;
  planDigest: string;
  createsDigest: string;
  decision: ShiftCoverageBootstrapDecision;
  actor: {uid: string; memberId: string};
  completedAtMillis: number;
  receiptDigest: string;
};

const fail = (code: string): never => {
  throw new HttpRequestError(409, code, "Coverage bootstrap unavailable");
};
const isDigest = (value: unknown): value is string =>
  typeof value === "string" &&
  /^shift-planning:v1:sha256:[a-f0-9]{64}$/.test(value);
const exact = (value: unknown, fields: string[]) =>
  value !== null && typeof value === "object" && !Array.isArray(value) &&
  Object.keys(value).length === fields.length &&
  Object.keys(value).every((key) => fields.includes(key));
const asRecord = (value: unknown): Record<string, unknown> =>
  value !== null && typeof value === "object" && !Array.isArray(value) ?
    value as Record<string, unknown> : {};
const receiptCore = (value: ShiftCoverageBootstrapReceipt) =>
  Object.fromEntries(Object.entries(value).filter(([key]) =>
    key !== "receiptDigest"));
const markerFor = (receipt: ShiftCoverageBootstrapReceipt) => ({
  schemaVersion: receipt.schemaVersion, environment: receipt.environment,
  policyRevision: receipt.policyRevision, operationId: receipt.operationId,
  receiptDigest: receipt.receiptDigest,
});

const parseReceipt = (
  value: unknown, environment: AppEnvironment,
): ShiftCoverageBootstrapReceipt | null => {
  const receipt = value as ShiftCoverageBootstrapReceipt;
  if (!receipt || !exact(receipt, ["schemaVersion", "environment",
    "policyRevision", "operationId", "state", "sourceDigest", "decisionDigest",
    "planDigest", "createsDigest", "decision", "actor", "completedAtMillis",
    "receiptDigest", ...(receipt.schemaVersion === 2 ?
      ["barrierAuthorization"] : [])]) ||
      (receipt.schemaVersion !== 1 && receipt.schemaVersion !== 2) ||
      receipt.environment !== environment ||
      receipt.policyRevision !== SHIFT_COVERAGE_POLICY_REVISION ||
      receipt.state !== "completed" || receipt.operationId === "current" ||
      ![receipt.sourceDigest, receipt.decisionDigest, receipt.planDigest,
        receipt.createsDigest, receipt.receiptDigest].every(isDigest) ||
      !exact(receipt.actor, ["uid", "memberId"]) ||
      !Number.isSafeInteger(receipt.completedAtMillis) ||
      receipt.completedAtMillis < 0) return null;
  try {
    coverageId(receipt.operationId);
    coverageId(receipt.actor.memberId);
    if (typeof receipt.actor.uid !== "string" || !receipt.actor.uid ||
        receipt.actor.uid.length > 128 || receipt.actor.uid.includes("/")) {
      return null;
    }
    if (receipt.schemaVersion === 2) {
      const auth = receipt.barrierAuthorization;
      if (environment !== "develop" ||
          !matchesReviewedInitialization(receipt) ||
          !exact(auth, ["mode", "riskDigest", "evidenceDigest",
            "authorityDigest", "operatorPrincipalId", "firebaseActorUidDigest",
          ]) || !/^user:[^\s@]+@[^\s@]+$/.test(auth.operatorPrincipalId) ||
          auth.firebaseActorUidDigest !== digest(receipt.actor.uid) ||
          auth.mode !== "develop-coverage-initialization" ||
          !isDigest(auth.riskDigest) || !isDigest(auth.evidenceDigest) ||
          auth.authorityDigest !== developCoverageBootstrapAuthorityDigest(
            receipt)) return null;
    }
    const decision = parseShiftCoverageBootstrapDecision(receipt.decision);
    if (decision.environment !== environment ||
        decision.operationId !== receipt.operationId ||
        receipt.completedAtMillis < decision.effectiveAtMillis ||
        digest(decision) !== receipt.decisionDigest ||
        digest(receiptCore(receipt)) !== receipt.receiptDigest) return null;
    return {...receipt, decision, actor: {...receipt.actor}};
  } catch (error) {
    if (!(error instanceof Error)) throw error;
    return null;
  }
};

const immutableCommit = (document: DocumentSnapshot) =>
  document.exists && document.createTime !== undefined &&
  document.updateTime !== undefined &&
  document.createTime.isEqual(document.updateTime);

/**
 * Verify only the historical atomic bootstrap proof. Later membership/ledger
 * changes are legitimate and must never be compared to initial after-images.
 * Malformed or rewritten proof closes readiness; SDK read errors propagate.
 * @param {Firestore} db Caller-owned database client.
 * @param {Transaction} tx Caller-owned readiness transaction.
 * @param {string} environment Bound server environment.
 * @return {Promise<object|null>} Immutable bootstrap receipt or unavailable.
 */
export const readVerifiedShiftCoverageBootstrap = async (
  db: Firestore, tx: Transaction, environment: AppEnvironment,
): Promise<ShiftCoverageBootstrapReceipt | null> => {
  const root = `${environment}/plus-collections/shiftCoverageMigrations`;
  const marker = await tx.get(db.doc(`${root}/current`));
  const value = marker.data();
  if (!exact(value, ["schemaVersion", "environment", "policyRevision",
    "operationId", "receiptDigest"]) ||
      (value?.schemaVersion !== 1 && value?.schemaVersion !== 2) ||
      value.environment !== environment ||
      value.policyRevision !== SHIFT_COVERAGE_POLICY_REVISION ||
      value.operationId === "current" ||
      typeof value.operationId !== "string" ||
      !/^[A-Za-z0-9][A-Za-z0-9._:-]{0,127}$/.test(value.operationId) ||
      !isDigest(value.receiptDigest) || !immutableCommit(marker)) return null;
  const document = await tx.get(db.doc(`${root}/${value.operationId}`));
  const receipt = parseReceipt(document.data(), environment);
  const createdAt = document.createTime;
  if (!receipt || !immutableCommit(document) ||
      !createdAt || !marker.createTime?.isEqual(createdAt) ||
      digest(value) !== digest(markerFor(receipt))) return null;
  return receipt;
};

type CooperativePorts = Parameters<
  typeof createTrustedDevelopCoverageBootstrapHistoricalBarrierAdapter
>[0]["controlPlane"];
type BootstrapBarrierConfiguration = {
  barrierMode?: never;
  controlPlane: ShiftPlanningTrustedIntakeBarrierControlPlane;
  environment: AppEnvironment;
} | {
  barrierMode: "develop-coverage-initialization";
  controlPlane: CooperativePorts;
  /** Verify the in-memory Firebase ID token and check revocation each time. */
  verifyFirebaseOperatorIdentity(): Promise<VerifiedIdentity>;
  environment: "develop";
};
type BoundPlan = Pick<ShiftCoverageBootstrapPlan, "environment" |
  "operationId" | "sourceDigest" | "decisionDigest" | "planDigest">;
export {developCoverageBootstrapAuthorityDigest};

const matchesReviewedInitialization = (plan: BoundPlan): boolean => {
  const target = DEVELOP_COVERAGE_BOOTSTRAP_RISK_TARGET;
  return plan.environment === "develop" &&
    plan.operationId === target.operationId &&
    plan.sourceDigest === target.sourceDigest &&
    plan.decisionDigest === target.decisionDigest &&
    plan.planDigest === target.planDigest;
};

const requireReviewedCreates = (plan: ShiftCoverageBootstrapPlan): void => {
  const prefix = "develop/plus-collections/";
  const paths = plan.creates.map((entry) => entry.path);
  const membership = paths.filter((path) =>
    /^develop\/plus-collections\/shiftMembershipState\/[^/]+$/.test(path));
  if (!matchesReviewedInitialization(plan) || paths.length !== 50 ||
      new Set(paths).size !== 50 || membership.length !== 48 ||
      !paths.includes(prefix + "shiftCoverageLedgerState/delivery") ||
      !paths.includes(prefix + "shiftCoverageLedgerState/market")) {
    return fail("coverage_bootstrap_reviewed_creates_changed");
  }
};

type BootstrapInput = BootstrapBarrierConfiguration & {
  firestore: Firestore;
  nowMillis(): number;
  failurePersistence: ShiftPlanningIntakeBarrierFailureClosurePersistence;
};

/**
 * Capture a bounded, complete initial source and apply only a reviewed create
 * plan behind the existing held intake barrier. No policy is enabled, no
 * public assignment changes, and no SDK client is constructed or terminated.
 * @param {object} input Scoped SDK, trusted clock and existing barrier ports.
 * @return {object} Read-only inspection/preview and governed atomic apply.
 */
export const createFirestoreShiftCoverageBootstrap = <T extends BootstrapInput>(
  input: T,
) => {
  if (!["develop", "production"].includes(input.environment)) {
    return fail("coverage_bootstrap_environment_invalid");
  }
  const {firestore: db, environment} = input;
  const root = `${environment}/plus-collections`;
  const reference = (path: string) => db.doc(`${root}/${path}`);
  const cooperative = input.barrierMode === "develop-coverage-initialization";
  if (input.barrierMode !== undefined && !cooperative) {
    return fail("coverage_bootstrap_barrier_mode_invalid");
  }
  if (cooperative) {
    // A configured SDK client is required, just as in the existing operator.
    // projectId is an SDK runtime getter omitted from its public .d.ts.
    const projectId: unknown = Reflect.get(db, "projectId");
    const loopback = projectId === "demo-reguerta-hu084-coverage" &&
      process.env.GCLOUD_PROJECT === projectId &&
      process.env.FIRESTORE_EMULATOR_HOST === "127.0.0.1:8798";
    if (environment !== "develop" || db.databaseId !== "(default)" ||
        typeof input.verifyFirebaseOperatorIdentity !== "function" ||
        (projectId !== "reguerta-9f27f" && !loopback) ||
        typeof input.controlPlane.readBackOwnerObservation !== "function" ||
        typeof input.controlPlane.readBackAdministratorObservation !==
          "function" ||
        typeof input.controlPlane.readBackCooperativeObservation !==
          "function") return fail("coverage_bootstrap_barrier_mode_invalid");
  }
  const barrier = cooperative ?
    createTrustedDevelopCoverageBootstrapHistoricalBarrierAdapter({
      ...input, readClockMillis: input.nowMillis,
    }) : createTrustedShiftPlanningIntakeBarrierAdapter(input);
  const clock = () => {
    const now = input.nowMillis();
    if (!Number.isSafeInteger(now) || now < 0) {
      return fail("invalid_coverage_clock");
    }
    return now;
  };
  const capture = async (tx: Transaction):
    Promise<ShiftCoverageBootstrapSnapshot> => {
    const documents = new Map<string, DocumentSnapshot>();
    for (const collection of SHIFT_COVERAGE_BOOTSTRAP_COLLECTIONS) {
      const maximum = collection === "users" ||
        collection === "shiftMembershipState" ? 250 :
        collection === "shiftCoverageReserves" ? 500 : 1000;
      const result = await tx.get(db.collection(`${root}/${collection}`)
        .orderBy(FieldPath.documentId()).limit(maximum + 1));
      if (result.size > maximum) {
        return fail("coverage_bootstrap_source_limit");
      }
      for (const document of result.docs) {
        documents.set(document.ref.path, document);
      }
    }
    const singletons = ["shiftPlanningState/current",
      "shiftPlanningState/sourcePolicy", "shiftPlanningState/sheetsSubmission",
      "shiftRotations/delivery", "shiftRotations/market",
      "shiftCoverageLedgerState/delivery", "shiftCoverageLedgerState/market",
      "shiftCoverageMigrations/current"];
    const missing = singletons.filter((path) =>
      !documents.has(`${root}/${path}`));
    if (missing.length) {
      const absent = await tx.getAll(...missing.map(reference));
      for (const document of absent) {
        documents.set(document.ref.path, document);
      }
    }
    const snapshot: ShiftCoverageBootstrapSnapshot = {
      schemaVersion: 1, environment,
      collections: [...SHIFT_COVERAGE_BOOTSTRAP_COLLECTIONS],
      documents: [...documents.values()]
        .sort((a, b) => a.ref.path < b.ref.path ? -1 :
          a.ref.path > b.ref.path ? 1 : 0)
        .map((document) => ({path: document.ref.path,
          value: document.exists ? encodeShiftPlanningFirestoreValue(
            document.data(), document.ref.path, new Set(),
          ) : null,
          updateTime: document.updateTime ? {
            seconds: document.updateTime.seconds,
            nanoseconds: document.updateTime.nanoseconds,
          } : null})),
    };
    if (Buffer.byteLength(JSON.stringify(snapshot)) > 6 * 1024 * 1024) {
      return fail("coverage_bootstrap_source_limit");
    }
    return snapshot;
  };
  const documentValue = (snapshot: ShiftCoverageBootstrapSnapshot,
    path: string) => {
    const value = snapshot.documents.find((doc) =>
      doc.path === `${root}/${path}`)?.value;
    return value ? decodeShiftPlanningFirestoreDocument(value) : null;
  };
  const requireScope = (snapshot: ShiftCoverageBootstrapSnapshot,
    scope: ShiftPlanningClosedBarrierScope, plan: BoundPlan) => {
    const state = parseShiftPlanningMaintenanceState(documentValue(snapshot,
      "shiftPlanningState/current"));
    if (scope.environment !== environment ||
        scope.transitionId !== plan.operationId ||
        scope.expectedAuthoritativeDigest !== (cooperative ?
          developCoverageBootstrapAuthorityDigest(plan) : plan.sourceDigest) ||
        state.maintenanceStatus !== "closed" ||
        state.stateRevision !== scope.expectedStateRevision ||
        state.writeEpoch !== scope.expectedWriteEpoch ||
        state.activeRevision !== scope.expectedActiveRevision ||
        state.activeDigest !== scope.expectedActiveDigest) {
      return fail("coverage_bootstrap_scope_changed");
    }
    const policy = documentValue(snapshot, "shiftPlanningState/sourcePolicy");
    if (policy?.environment !== environment || (cooperative &&
        (!matchesReviewedInitialization(plan) ||
        scope.expectedWorkbookRevision !== "313" ||
        scope.expectedWorkbookFileId !==
          DEVELOP_COVERAGE_BOOTSTRAP_RISK_TARGET.workbookFileId ||
        scope.expectedWorkbookDigest !==
          DEVELOP_COVERAGE_BOOTSTRAP_RISK_TARGET.workbookDigest ||
        asRecord(policy.coverage).enabled === true))) {
      return fail("coverage_bootstrap_scope_changed");
    }
    const partitionValues = asRecord(asRecord(policy?.sync).partitions);
    const partitions = (["delivery", "market"] as const).map((type) =>
      parseShiftPlanningWorkbookPartition(partitionValues[type]));
    if (partitions.some((partition) => partition.lease !== null ||
        partition.workbookId !== scope.expectedWorkbookFileId)) {
      return fail("coverage_bootstrap_workbook_busy");
    }
    const pointer = documentValue(snapshot,
      "shiftPlanningState/sheetsSubmission");
    const submission = pointer ?
      parseShiftSheetsWorkbookSubmission(pointer) : null;
    if (submission &&
        (submission.workbookId !== scope.expectedWorkbookFileId ||
          (submission.environment !== null &&
            submission.environment !== environment))) {
      return fail("coverage_bootstrap_workbook_changed");
    }
    const revision = submission ? submission.evidence?.workbookRevision :
      partitions.every((partition) => partition.workbookRevision ===
        partitions[0].workbookRevision) ? partitions[0].workbookRevision : null;
    if (!revision || revision !== scope.expectedWorkbookRevision) {
      return fail("coverage_bootstrap_workbook_changed");
    }
  };
  const currentActor = async (tx: Transaction, supplied?: VerifiedIdentity) => {
    const identity = cooperative ?
      await input.verifyFirebaseOperatorIdentity() : supplied;
    if (!identity || typeof identity.uid !== "string") {
      throw new HttpRequestError(401, "unauthenticated", "Invalid identity");
    }
    const actor = await readShiftCoverageActor(db, tx, identity, environment);
    if (!actor.admin) {
      throw new HttpRequestError(403, "coverage_actor_forbidden", "Denied");
    }
    return {uid: identity.uid, memberId: actor.memberId};
  };
  const requireReplay = (receipt: ShiftCoverageBootstrapReceipt,
    decision: ShiftCoverageBootstrapDecision, expectedPlanDigest: string,
    actor: {uid: string; memberId: string},
    scope: ShiftPlanningClosedBarrierScope) => {
    if ((cooperative && (scope.schemaVersion !== 3 ||
        receipt.schemaVersion !== 2 ||
        receipt.barrierAuthorization.riskDigest !==
          scope.expectedHistoricalRiskDigest)) ||
        (!cooperative && receipt.schemaVersion !== 1) ||
        receipt.operationId !== decision.operationId ||
        receipt.planDigest !== expectedPlanDigest ||
        receipt.decisionDigest !== digest(decision) ||
        digest(receipt.actor) !== digest(actor)) {
      return fail("coverage_bootstrap_operation_conflict");
    }
    return {state: "completed" as const, operationId: receipt.operationId,
      planDigest: receipt.planDigest, receiptDigest: receipt.receiptDigest,
      replayed: true};
  };
  // Reconstruct the reviewed preimage while the hold still applies. Only the
  // exact 52 creates may differ, all at the receipt's immutable commit time.
  const checkHistoricalCommit = async (tx: Transaction,
    receipt: ShiftCoverageBootstrapReceipt) => {
    const snapshot = await capture(tx);
    const belongsToInitialization = (path: string) =>
      path.startsWith(root + "/shiftMembershipState/") ||
      path === root + "/shiftCoverageLedgerState/delivery" ||
      path === root + "/shiftCoverageLedgerState/market" ||
      path === root + "/shiftCoverageMigrations/current" ||
      path === root + "/shiftCoverageMigrations/" + receipt.operationId;
    const initialized = snapshot.documents.filter((row) =>
      belongsToInitialization(row.path));
    if (initialized.length !== 52 || initialized.some((row) => !row.value)) {
      return fail("coverage_bootstrap_afterimage_changed");
    }
    const previous: ShiftCoverageBootstrapSnapshot = {...snapshot,
      documents: snapshot.documents.filter((row) =>
        !belongsToInitialization(row.path)).concat([
        "shiftCoverageLedgerState/delivery", "shiftCoverageLedgerState/market",
        "shiftCoverageMigrations/current",
      ].map((path) => ({path: root + "/" + path, value: null,
        updateTime: null})))};
    const reviewed = planShiftCoverageBootstrap({snapshot: previous,
      decision: receipt.decision});
    requireReviewedCreates(reviewed);
    const actual = await tx.getAll(...initialized.map((row) =>
      db.doc(row.path)));
    const commit = actual.find((doc) => doc.ref.path ===
      root + "/shiftCoverageMigrations/" + receipt.operationId)?.createTime;
    const effectImages = initialized.filter((row) => !row.path.startsWith(
      root + "/shiftCoverageMigrations/")).map(({path, value}) =>
      ({path, value}));
    if (!commit || actual.some((doc) => !immutableCommit(doc) ||
        !doc.createTime?.isEqual(commit)) ||
        digest(reviewed.creates) !== receipt.createsDigest ||
        digest(effectImages) !== receipt.createsDigest) {
      return fail("coverage_bootstrap_afterimage_changed");
    }
    return snapshot;
  };
  return {
    inspect: () => db.runTransaction(capture),
    async preview(value: unknown): Promise<ShiftCoverageBootstrapPlan> {
      const decision = parseShiftCoverageBootstrapDecision(value);
      const snapshot = await db.runTransaction(capture);
      return planShiftCoverageBootstrap({snapshot, decision});
    },
    async apply(request: {
      decision: unknown;
      expectedPlanDigest: string;
      scope: ShiftPlanningClosedBarrierScope;
    } & (T extends {barrierMode: "develop-coverage-initialization"} ?
      {identity?: never} : {identity: VerifiedIdentity})) {
      const decision = parseShiftCoverageBootstrapDecision(request.decision);
      const {expectedPlanDigest} = request;
      if (cooperative && "identity" in request) {
        return fail("coverage_bootstrap_identity_must_be_authenticated");
      }
      const identity = request.identity ? {...request.identity} : undefined;
      const scope = {...request.scope};
      if (decision.environment !== environment ||
          decision.operationId === "current" ||
          !isDigest(expectedPlanDigest) ||
          decision.effectiveAtMillis > clock()) {
        return fail("coverage_bootstrap_intent_invalid");
      }
      if ((cooperative && (scope.environment !== "develop" ||
          scope.schemaVersion !== 3 ||
          scope.maintenanceMode !== "develop-administrator-agreement" ||
          !isDigest(scope.expectedHistoricalRiskDigest) ||
          decision.operationId !== DEVELOP_COVERAGE_BOOTSTRAP_RISK_TARGET
            .operationId || expectedPlanDigest !==
            DEVELOP_COVERAGE_BOOTSTRAP_RISK_TARGET.planDigest ||
          digest(decision) !==
            DEVELOP_COVERAGE_BOOTSTRAP_RISK_TARGET.decisionDigest)) ||
          (!cooperative && scope.schemaVersion !== undefined)) {
        return fail("coverage_bootstrap_barrier_mode_invalid");
      }
      const initial = await db.runTransaction(async (tx) => {
        const actor = await currentActor(tx, identity);
        const snapshot = await capture(tx);
        const receipt = await readVerifiedShiftCoverageBootstrap(
          db, tx, environment,
        );
        const plan = receipt ? null :
          planShiftCoverageBootstrap({snapshot, decision});
        if (receipt) {
          requireReplay(receipt, decision, expectedPlanDigest, actor, scope);
        }
        if (plan && (plan.blockers.length ||
            plan.planDigest !== expectedPlanDigest)) {
          return fail("coverage_bootstrap_plan_changed");
        }
        if (cooperative && plan) requireReviewedCreates(plan);
        requireScope(snapshot, scope,
          receipt ?? (plan as ShiftCoverageBootstrapPlan));
        return {actor, receipt};
      });
      return barrier.withClosedIntakeBarrier(scope, async (evidence) => {
        const bound = {...scope};
        Reflect.deleteProperty(bound, "writerInventoryRevision");
        Reflect.deleteProperty(bound, "writerInventoryDigest");
        const verify = (receipt?: ShiftCoverageBootstrapReceipt):
          HistoricalAuthorization | undefined => {
          if (!cooperative) {
            verifyShiftPlanningIntakeBarrierEvidence(evidence, bound, clock());
            return undefined;
          }
          const verified = verifyHistorical(
            evidence, bound, clock(),
          );
          const {payload} = verified.evidence;
          const risk = payload.causalDrain.bootstrapHistoricalRisk;
          if (payload.schemaVersion !== 3 || bound.schemaVersion !== 3 ||
              !risk || !isDigest(bound.expectedHistoricalRiskDigest) ||
              risk.firebaseActorUidDigest !== digest(initial.actor.uid)) {
            return fail("coverage_bootstrap_authorization_invalid");
          }
          const authorization: HistoricalAuthorization = {
            mode: "develop-coverage-initialization",
            riskDigest: bound.expectedHistoricalRiskDigest,
            firebaseActorUidDigest: risk.firebaseActorUidDigest,
            operatorPrincipalId: risk.operatorPrincipalId,
            evidenceDigest: verified.evidence.digest,
            authorityDigest: bound.expectedAuthoritativeDigest};
          if (receipt && (receipt.schemaVersion !== 2 ||
              digest(receipt.barrierAuthorization) !== digest(authorization))) {
            return fail("coverage_bootstrap_authorization_changed");
          }
          return authorization;
        };
        verify();
        try {
          const result = await db.runTransaction(async (tx) => {
            const actor = await currentActor(tx, identity);
            if (digest(actor) !== digest(initial.actor)) {
              return fail("coverage_session_changed");
            }
            const receipt = await readVerifiedShiftCoverageBootstrap(
              db, tx, environment,
            );
            if (receipt) {
              requireScope(await capture(tx), scope, receipt);
              verify(receipt);
              return requireReplay(receipt, decision, expectedPlanDigest,
                actor, scope);
            }
            const snapshot = await capture(tx);
            const plan = planShiftCoverageBootstrap({snapshot, decision});
            if (initial.receipt || plan.blockers.length ||
              plan.planDigest !== expectedPlanDigest) {
              return fail("coverage_bootstrap_plan_changed");
            }
            if (cooperative) requireReviewedCreates(plan);
            requireScope(snapshot, scope, plan);
            const authorization = verify();
            const completedAtMillis = clock();
            if (completedAtMillis < decision.effectiveAtMillis) {
              return fail("invalid_coverage_clock");
            }
            const core = {...(authorization ? {schemaVersion: 2 as const,
              barrierAuthorization: authorization} :
              {schemaVersion: 1 as const}), environment,
            policyRevision: SHIFT_COVERAGE_POLICY_REVISION,
            operationId: decision.operationId, state: "completed" as const,
            sourceDigest: plan.sourceDigest,
            decisionDigest: plan.decisionDigest, planDigest: plan.planDigest,
            createsDigest: digest(plan.creates), decision, actor,
            completedAtMillis};
            const record: ShiftCoverageBootstrapReceipt = {...core,
              receiptDigest: digest(core)};
            const migrationRoot = `${root}/shiftCoverageMigrations`;
            const creates = [...plan.creates.map((item) => {
              const parts = item.path.split("/");
              if (parts.length !== 4 || parts.slice(0, 2).join("/") !== root ||
                !["shiftMembershipState", "shiftCoverageReserves",
                  "shiftCoverageLedgerState"].includes(parts[2])) {
                return fail("coverage_bootstrap_target_invalid");
              }
              return {kind: "create" as const, documentPath: item.path,
                data: decodeShiftPlanningFirestoreDocument(item.value)};
            }), {kind: "create" as const,
              documentPath: `${migrationRoot}/${decision.operationId}`,
              data: record}, {kind: "create" as const,
              documentPath: `${migrationRoot}/current`,
              data: markerFor(record)}];
            const policy = documentValue(snapshot,
              "shiftPlanningState/sourcePolicy");
            const authority = asRecord(asRecord(policy?.sync)
              .transactionMeasurementAuthority);
            const writeLimit = policy?.transactionWriteLimit;
            if (!exact(authority, ["adapterRevision",
              "indexConfigurationDigest"]) ||
              typeof authority.adapterRevision !== "string" ||
              !isDigest(authority.indexConfigurationDigest) ||
              typeof writeLimit !== "number" ||
              !Number.isSafeInteger(writeLimit) || writeLimit < 1) {
              return fail("coverage_bootstrap_admission_required");
            }
            prepareShiftPlanningFirestoreTransaction({direction: "forward",
              manifestDigest: plan.planDigest, mutations: creates,
              expectedDocumentWriteCount: creates.length,
              authority: {adapterRevision: authority.adapterRevision,
                indexConfigurationDigest: authority.indexConfigurationDigest},
              writeLimit});
            for (const mutation of creates) {
              tx.create(db.doc(mutation.documentPath), mutation.data);
            }
            return {state: "completed" as const,
              operationId: record.operationId, planDigest: record.planDigest,
              receiptDigest: record.receiptDigest,
              replayed: false};
          });
          if (cooperative) {
            await db.runTransaction(async (tx) => {
              const actor = await currentActor(tx, identity);
              const receipt = await readVerifiedShiftCoverageBootstrap(
                db, tx, environment);
              if (!receipt || receipt.receiptDigest !== result.receiptDigest) {
                return fail("coverage_bootstrap_afterimage_changed");
              }
              requireReplay(receipt, decision, expectedPlanDigest, actor,
                scope);
              requireScope(await checkHistoricalCommit(tx, receipt), scope,
                receipt);
              verify(receipt);
            });
          }
          return result;
        } catch (error) {
          // A lost transaction acknowledgement is resolved only by its exact
          // atomic receipt; absence never authorizes a second business commit.
          return db.runTransaction(async (tx) => {
            const actor = await currentActor(tx, identity);
            const receipt = await readVerifiedShiftCoverageBootstrap(
              db, tx, environment,
            );
            if (!receipt) throw error;
            const snapshot = cooperative ?
              await checkHistoricalCommit(tx, receipt) : await capture(tx);
            requireScope(snapshot, scope, receipt);
            verify(receipt);
            return requireReplay(receipt, decision, expectedPlanDigest,
              actor, scope);
          });
        }
      });
    },
  };
};
