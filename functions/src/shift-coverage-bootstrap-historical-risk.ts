import {ShiftPlanningError} from "./shift-planning-contract.js";
import {
  createShiftPlanningDigest as digest,
  ShiftPlanningDigest,
} from "./shift-planning-digest.js";
import {
  DEVELOP_HISTORICAL_WORKBOOK,
  DevelopHistoricalRisk,
} from "./shift-planning-historical-risk.js";
import type {ShiftPlanningIntakeBarrierEvidencePayload} from
  "./shift-planning-intake-barrier.js";

export const DEVELOP_COVERAGE_BOOTSTRAP_HISTORICAL_RISK =
  "develop-coverage-bootstrap-historical-risk-v1" as const;
const sha = (suffix: string): ShiftPlanningDigest =>
  `shift-planning:v1:sha256:${suffix}`;

/** Post-correction review of the single permitted operation. */
export const DEVELOP_COVERAGE_BOOTSTRAP_RISK_TARGET = Object.freeze({
  projectId: "reguerta-9f27f",
  databaseId: "(default)",
  namespace: "develop/plus-collections",
  operationId: "bootstrap-develop-7b06b494-0ce5-4431-a810-5f8f3c68773d",
  sourceDigest: sha(
    "412abca5f58a8a9b3872fbac03096e2186e368b13d1a38eacc28067aace6e77a",
  ),
  decisionDigest: sha(
    "7769a1019beb25860867783d7084b8b503ec87470ebbb771db815eeb58fbb14e",
  ),
  planDigest: sha(
    "7bae97e751a65a954b07022d78053862b5c80ff04c27749a1ab1fcfb34ad8047",
  ),
  authorityDigest: sha(
    "caf99064651efac44a4fd6e785c4407f6567713169fe95e7361815955c046237",
  ),
  workbookFileId: DEVELOP_HISTORICAL_WORKBOOK,
  workbookRevision: "313",
  workbookDigest: sha(
    "df21c7e2f86a0e38d55eb98e987dad7d697ebb3c2b4d4ba9489221e776b2b313",
  ),
  membershipCreates: 48,
  ledgerCreates: 2,
  receiptCreates: 1,
  markerCreates: 1,
  historicalPredecessorDigest: sha(
    "04dec18e9d300658b6f01e8289bda5261e01b75fbb58e3150ed574207a495eab",
  ),
});

type Target = Omit<
  typeof DEVELOP_COVERAGE_BOOTSTRAP_RISK_TARGET,
  "historicalPredecessorDigest"
>;
export type DevelopCoverageBootstrapHistoricalRisk = Target & {
  schemaVersion: 1;
  kind: typeof DEVELOP_COVERAGE_BOOTSTRAP_HISTORICAL_RISK;
  operatorPrincipalId: string;
  firebaseActorUidDigest: ShiftPlanningDigest;
  confirmationId: string;
  acceptedAtMillis: number;
  expiresAtMillis: number;
  assessedAtMillis: number;
  causalSetDigest: ShiftPlanningDigest;
  currentSourceDigest: ShiftPlanningDigest;
  technicalControlManifestDigest: ShiftPlanningDigest;
  predecessors: DevelopHistoricalRisk["predecessors"];
  legacyUntracked: true;
  replayAllowed: false;
  continuingWorkObserved: false;
};
const fail = (): never => {
  throw new ShiftPlanningError(
    "maintenance_state_conflict",
    "Historical risk is not accepted for this Develop coverage initialization.",
  );
};
const record = (value: unknown, fields: readonly string[]) => {
  if (
    !value ||
    typeof value !== "object" ||
    Object.getPrototypeOf(value) !== Object.prototype ||
    Object.keys(value).sort().join() !== [...fields].sort().join()
  ) {
    fail();
  }
  return value as Record<string, unknown>;
};
const text = (v: unknown): string =>
  typeof v === "string" && v.length > 0 && v.trim() === v ? v : fail();
const hash = (v: unknown): ShiftPlanningDigest =>
  /^shift-planning:v1:sha256:[a-f0-9]{64}$/.test(text(v)) ?
    (v as ShiftPlanningDigest) :
    fail();
const time = (v: unknown): number =>
  typeof v === "number" && Number.isSafeInteger(v) && v >= 0 ? v : fail();

/**
 * Parses one acceptance against the independently reviewed target.
 * @param {unknown} value Untrusted historical-risk acceptance.
 * @return {object} Detached, normalized acceptance and prior sources.
 */
export const parseDevelopCoverageBootstrapHistoricalRisk = (
  value: unknown,
): DevelopCoverageBootstrapHistoricalRisk => {
  const {historicalPredecessorDigest, ...target} =
    DEVELOP_COVERAGE_BOOTSTRAP_RISK_TARGET;
  const r = record(value, [
    ...Object.keys(target),
    "schemaVersion",
    "kind",
    "operatorPrincipalId",
    "firebaseActorUidDigest",
    "confirmationId",
    "acceptedAtMillis",
    "expiresAtMillis",
    "assessedAtMillis",
    "causalSetDigest",
    "currentSourceDigest",
    "technicalControlManifestDigest",
    "predecessors",
    "legacyUntracked",
    "replayAllowed",
    "continuingWorkObserved",
  ]);
  if (
    Object.entries(target).some(([key, expected]) => r[key] !== expected) ||
    r.schemaVersion !== 1 ||
    r.kind !== DEVELOP_COVERAGE_BOOTSTRAP_HISTORICAL_RISK ||
    r.legacyUntracked !== true ||
    r.replayAllowed !== false ||
    r.continuingWorkObserved !== false ||
    !Array.isArray(r.predecessors)
  ) {
    return fail();
  }
  const predecessors = r.predecessors
    .map((raw: unknown) => {
      const p = record(raw, [
        "writerId",
        "sourceDigest",
        "closureEvidenceDigest",
        "closedAtMillis",
      ]);
      return {
        writerId: text(p.writerId),
        sourceDigest: hash(p.sourceDigest),
        closureEvidenceDigest: hash(p.closureEvidenceDigest),
        closedAtMillis: time(p.closedAtMillis),
      };
    })
    .sort((a, b) =>
      a.writerId < b.writerId ? -1 : a.writerId > b.writerId ? 1 : 0,
    );
  const acceptedAtMillis = time(r.acceptedAtMillis);
  const assessedAtMillis = time(r.assessedAtMillis);
  const expiresAtMillis = time(r.expiresAtMillis);
  if (
    digest(predecessors) !== historicalPredecessorDigest ||
    acceptedAtMillis > assessedAtMillis ||
    assessedAtMillis >= expiresAtMillis ||
    predecessors.some((p) => p.closedAtMillis > acceptedAtMillis)
  ) {
    return fail();
  }
  return {
    ...target,
    schemaVersion: 1,
    kind: DEVELOP_COVERAGE_BOOTSTRAP_HISTORICAL_RISK,
    operatorPrincipalId: text(r.operatorPrincipalId),
    firebaseActorUidDigest: hash(r.firebaseActorUidDigest),
    confirmationId: text(r.confirmationId),
    acceptedAtMillis,
    assessedAtMillis,
    expiresAtMillis,
    causalSetDigest: hash(r.causalSetDigest),
    currentSourceDigest: hash(r.currentSourceDigest),
    technicalControlManifestDigest: hash(r.technicalControlManifestDigest),
    predecessors,
    legacyUntracked: true,
    replayAllowed: false,
    continuingWorkObserved: false,
  };
};

/**
 * Verifies the current controls and both maintenance agreements.
 * @param {object} payload Parsed evidence for the dedicated initializer.
 * @return {void} Rejects unbound or ambiguous evidence.
 */
export const assertDevelopCoverageBootstrapHistoricalRiskBinding = (
  payload: ShiftPlanningIntakeBarrierEvidencePayload,
): void => {
  const risk = payload.causalDrain.bootstrapHistoricalRisk;
  if (
    !risk ||
    payload.schemaVersion !== 3 ||
    payload.environment !== "develop" ||
    !payload.causalDrain.containedDelivery ||
    payload.causalDrain.historicalRisk
  ) {
    return fail();
  }
  const admin = payload.administratorAgreement.payload.intent;
  const owner = payload.ownerAgreement.payload.intent;
  const t = payload.transition;
  if (
    t.transitionId !== risk.operationId ||
    t.expectedWriteEpoch !== 1 ||
    t.expectedStateRevision !== 1 ||
    !t.expectedActiveRevision ||
    !t.expectedActiveDigest ||
    t.expectedAuthoritativeDigest !== risk.authorityDigest ||
    admin.projectId !== risk.projectId ||
    admin.databaseId !== risk.databaseId ||
    !admin.administratorPrincipalIds.includes(risk.operatorPrincipalId) ||
    admin.sourceDigest !== risk.currentSourceDigest ||
    admin.technicalControlManifestDigest !==
      risk.technicalControlManifestDigest ||
    owner.permissionControl !== null ||
    admin.affectedScopeDigest !== risk.authorityDigest ||
    owner.affectedScopeDigest !== risk.authorityDigest ||
    [owner, admin].some(
      ({operations}) =>
        operations.length !== 1 ||
        operations[0].operationId !== risk.operationId ||
        operations[0].kind !== "maintenance-entry" ||
        operations[0].manifestDigest !== risk.technicalControlManifestDigest,
    ) ||
    risk.expiresAtMillis > Math.min(owner.endsAtMillis, admin.endsAtMillis) ||
    payload.verifiedAtMillis >= risk.expiresAtMillis ||
    payload.workbook.fileId !== risk.workbookFileId ||
    payload.workbook.revision !== risk.workbookRevision ||
    payload.workbook.digest !== risk.workbookDigest ||
    payload.causalDrain.acceptedSetDigest !== risk.causalSetDigest
  ) {
    return fail();
  }
  for (const prior of risk.predecessors) {
    const current = payload.writerControls.find(
      (control) => control.writerId === prior.writerId,
    );
    if (
      !current ||
      current.state === "agreement-recorded" ||
      current.initialReadBackAtMillis < prior.closedAtMillis
    ) {
      return fail();
    }
  }
  const d = payload.causalDrain;
  if (
    [
      d.initialPendingWorkCount,
      d.initialInFlightWorkCount,
      d.finalPendingWorkCount,
      d.finalInFlightWorkCount,
      d.drainedAtMillis,
    ].some((count) => count !== null)
  ) {
    return fail();
  }
};

export const developCoverageBootstrapHistoricalRiskDigest = (
  value: DevelopCoverageBootstrapHistoricalRisk,
): ShiftPlanningDigest =>
  digest(parseDevelopCoverageBootstrapHistoricalRisk(value));
