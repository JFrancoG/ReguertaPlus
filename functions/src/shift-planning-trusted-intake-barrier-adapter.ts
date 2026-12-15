import {
  ShiftPlanningError,
} from "./shift-planning-contract.js";
import {
  canonicalShiftPlanningJson,
  createShiftPlanningDigest,
  ShiftPlanningDigest,
} from "./shift-planning-digest.js";
import {
  parseShiftPlanningIntakeBarrierEvidenceEnvelope,
  parseDevelopCoverageBootstrapHistoricalBarrierEvidence,
  verifyDevelopCoverageBootstrapHistoricalBarrierEvidence,
  parseShiftPlanningOwnerAgreementIntakeBarrierEvidenceEnvelope,
  parseShiftPlanningAdministratorAgreementIntakeBarrierEvidence,
  parseShiftPlanningMaintenanceBarrierEvidenceEnvelope,
  verifyShiftPlanningOwnerAgreementIntakeBarrierEvidence,
  verifyShiftPlanningAdministratorAgreementIntakeBarrierEvidence,
  ShiftPlanningClosedBarrierScope,
  ShiftPlanningIntakeBarrierAdapter,
} from "./shift-planning-intake-barrier.js";
import {
  SHIFT_PLANNING_OWNER_AGREEMENT_INVENTORY_REVISION,
  SHIFT_PLANNING_OWNER_AGREEMENT_INVENTORY_DIGEST,
  SHIFT_PLANNING_ADMINISTRATOR_AGREEMENT_INVENTORY_REVISION,
  SHIFT_PLANNING_ADMINISTRATOR_AGREEMENT_INVENTORY_DIGEST,
  SHIFT_PLANNING_WRITER_INVENTORY_DIGEST,
  SHIFT_PLANNING_WRITER_INVENTORY_REVISION,
} from "./shift-planning-writer-inventory.js";
import {
  ShiftPlanningEnvironment,
} from "./shift-planning-wire.js";

import {
  assertShiftPlanningOwnerMaintenanceObservation,
} from "./shift-planning-owner-maintenance.js";
import {assertShiftPlanningAdministratorMaintenanceObservation} from
  "./shift-planning-administrator-maintenance.js";

export const SHIFT_PLANNING_TRUSTED_BARRIER_ADAPTER_SCHEMA_VERSION = 1 as const;

type UnknownRecord = Record<string, unknown>;
type PolicyVersion = 1 | 2 | 3;
const inventoryFor = (version: PolicyVersion) => version === 3 ? {
  revision: SHIFT_PLANNING_ADMINISTRATOR_AGREEMENT_INVENTORY_REVISION,
  digest: SHIFT_PLANNING_ADMINISTRATOR_AGREEMENT_INVENTORY_DIGEST,
} : version === 2 ? {
  revision: SHIFT_PLANNING_OWNER_AGREEMENT_INVENTORY_REVISION,
  digest: SHIFT_PLANNING_OWNER_AGREEMENT_INVENTORY_DIGEST,
} : {revision: SHIFT_PLANNING_WRITER_INVENTORY_REVISION,
  digest: SHIFT_PLANNING_WRITER_INVENTORY_DIGEST};

const scopeKeys = [
  "environment",
  "transitionId",
  "expectedAuthoritativeDigest",
  "expectedStateRevision",
  "expectedWriteEpoch",
  "expectedActiveRevision",
  "expectedActiveDigest",
  "expectedBarrierRevision",
  "expectedRulesRevision",
  "expectedRulesDigest",
  "expectedControlManifestDigest",
  "expectedWorkbookFileId",
  "expectedWorkbookRevision",
  "expectedWorkbookDigest",
  "expectedCausalSetRevision",
  "expectedCausalSetDigest",
  "minimumQuietHorizonMillis",
  "maximumEvidenceAgeMillis",
  "writerInventoryRevision",
  "writerInventoryDigest",
] as const;

const checkpointKeys = [
  "schemaVersion",
  "scope",
  "scopeDigest",
  "holdRevision",
  "evidence",
  "evidenceDigest",
  "checkpointDigest",
] as const;

const failureRecordKeys = [
  "schemaVersion",
  "operationKind",
  "environment",
  "transitionId",
  "scopeDigest",
  "holdRevision",
  "checkpointDigest",
  "phase",
  "failedAtMillis",
  "failureDigest",
] as const;

export type ShiftPlanningTrustedIntakeBarrierCheckpoint = {
  schemaVersion: 1 | 2 | 3;
  scope: ShiftPlanningClosedBarrierScope;
  scopeDigest: ShiftPlanningDigest;
  holdRevision: string;
  evidence: unknown;
  evidenceDigest: ShiftPlanningDigest;
  checkpointDigest: ShiftPlanningDigest;
};

export type ShiftPlanningIntakeBarrierFailurePhase =
  | "close"
  | "initialReadBack"
  | "operation"
  | "finalReadBack";

type BarrierFailureObserver = (
  phase: ShiftPlanningIntakeBarrierFailurePhase, error: unknown,
) => Promise<void>;

export type ShiftPlanningOwnerMaintenanceIncident = {
  agreementDigest: ShiftPlanningDigest;
  reason: "agreement_expired" | "owner_reported_activity" | "owner_withdrawn" |
    "authority_drift" | "uncertain_write" | "readback_unavailable" |
    "operation_failed";
  observationDigest: ShiftPlanningDigest | null;
};
export type ShiftPlanningAdministratorMaintenanceIncident = Omit<
  ShiftPlanningOwnerMaintenanceIncident, "reason"
> & {reason: "agreement_expired" | "administrator_reported_activity" |
  "administrator_withdrawn" | "authority_drift" | "uncertain_write" |
  "readback_unavailable" | "operation_failed"};

export type ShiftPlanningIntakeBarrierFailureClosureRequest = {
  environment: ShiftPlanningEnvironment;
  transitionId: string;
  scopeDigest: ShiftPlanningDigest;
  holdRevision: string;
  checkpointDigest: ShiftPlanningDigest;
  phase: ShiftPlanningIntakeBarrierFailurePhase;
  ownerIncident?: ShiftPlanningOwnerMaintenanceIncident;
  administratorIncident?: ShiftPlanningAdministratorMaintenanceIncident;
};

export type ShiftPlanningIntakeBarrierFailureClosureRecord =
  ShiftPlanningIntakeBarrierFailureClosureRequest & {
    schemaVersion: 1 | 2 | 3;
    operationKind: "intakeBarrierFailureClosure";
    failedAtMillis: number;
    failureDigest: ShiftPlanningDigest;
  };

export type ShiftPlanningCooperativeObservationContext = {
  phase: "initial" | "final";
  operationResult?: unknown;
};

/**
 * Production-shaped control-plane driver. Implementations must leave all
 * manifested fences durably closed when either method succeeds or fails. This
 * port intentionally exposes no reopen operation. Repeated or concurrent
 * closure for the same exact scope must converge on one durable checkpoint;
 * the maintenance callback remains responsible for its persisted idempotency.
 */
export interface ShiftPlanningTrustedIntakeBarrierControlPlane {
  closeAndCollect(scope: ShiftPlanningClosedBarrierScope): Promise<unknown>;
  readBackClosed(scope: ShiftPlanningClosedBarrierScope): Promise<unknown>;
  /** Fresh owner facts, separate from the immutable technical checkpoint. */
  readBackOwnerObservation?(scope: ShiftPlanningClosedBarrierScope):
    Promise<unknown>;
  /** Separate current human-admin facts; retained evidence is insufficient. */
  readBackAdministratorObservation?(scope: ShiftPlanningClosedBarrierScope):
    Promise<unknown>;
  /**
   * Opt-in v3 phase read: one complete current observation, projected as the
   * immutable checkpoint plus owner/administrator facts collected in this call.
   * Initial and final phases always invoke it separately; failure cannot fall
   * back to older independent facts. The final callback result identifies an
   * owned transition; it is not proof by itself. Its provider must verify the
   * committed afterimage independently before accepting changed source data.
   */
  readBackCooperativeObservation?(
    scope: ShiftPlanningClosedBarrierScope,
    context?: ShiftPlanningCooperativeObservationContext,
  ): Promise<unknown>;
}

/** Immutable incident journal for a transition whose closed barrier failed. */
export interface ShiftPlanningIntakeBarrierFailureClosurePersistence {
  readExistingFailure(input: {
    environment: ShiftPlanningEnvironment;
    transitionId: string;
  }): Promise<unknown | null>;

  retainFailureAndReadBack(
    request: ShiftPlanningIntakeBarrierFailureClosureRequest,
  ): Promise<unknown>;
}

const failAdapter = (message: string): never => {
  throw new ShiftPlanningError("maintenance_state_conflict", message);
};

const requireRecord = (value: unknown, name: string): UnknownRecord => {
  if (
    typeof value !== "object" ||
    value === null ||
    Array.isArray(value) ||
    Object.getPrototypeOf(value) !== Object.prototype
  ) {
    return failAdapter(`${name} must be a plain object.`);
  }
  return value as UnknownRecord;
};

const requireExactKeys = (
  value: UnknownRecord,
  keys: readonly string[],
  name: string,
): void => {
  const actual = Object.keys(value);
  if (
    actual.length !== keys.length ||
    actual.some((key) => !keys.includes(key))
  ) {
    failAdapter(`${name} fields are not exact.`);
  }
};

const requireIdentifier = (value: unknown, name: string): string => {
  if (
    typeof value !== "string" ||
    !/^[A-Za-z0-9][A-Za-z0-9._:-]{0,127}$/.test(value)
  ) {
    return failAdapter(`${name} is not a valid identifier.`);
  }
  return value;
};

const requireDigest = (value: unknown, name: string): ShiftPlanningDigest => {
  if (
    typeof value !== "string" ||
    !/^shift-planning:v1:sha256:[a-f0-9]{64}$/.test(value)
  ) {
    return failAdapter(`${name} is not a planning digest.`);
  }
  return value as ShiftPlanningDigest;
};

const requireEnvironment = (value: unknown): ShiftPlanningEnvironment => {
  if (value !== "develop" && value !== "production") {
    return failAdapter("Planning environment is invalid.");
  }
  return value;
};

const requireNonNegativeInteger = (value: unknown, name: string): number => {
  if (!Number.isSafeInteger(value) || (value as number) < 0) {
    return failAdapter(`${name} must be a non-negative safe integer.`);
  }
  return value as number;
};

const requirePositiveInteger = (value: unknown, name: string): number => {
  const parsed = requireNonNegativeInteger(value, name);
  if (parsed === 0) return failAdapter(`${name} must be positive.`);
  return parsed;
};

const requireNullableRevision = (value: unknown): string | null =>
  value === null ? null : requireIdentifier(value, "active revision");

const requireNullableDigest = (value: unknown): ShiftPlanningDigest | null =>
  value === null ? null : requireDigest(value, "active digest");

const detachedCanonicalValue = (value: unknown, name: string): unknown => {
  try {
    return JSON.parse(canonicalShiftPlanningJson(value)) as unknown;
  } catch {
    return failAdapter(`${name} must contain canonical JSON data.`);
  }
};

const deepFreeze = <Value>(value: Value): Value => {
  if (typeof value !== "object" || value === null || Object.isFrozen(value)) {
    return value;
  }
  Object.values(value as UnknownRecord).forEach((child) => deepFreeze(child));
  return Object.freeze(value);
};

const parseScope = (
  value: unknown,
  version: PolicyVersion = 1,
): ShiftPlanningClosedBarrierScope => {
  const scope = requireRecord(
    detachedCanonicalValue(value, "closed barrier scope"),
    "closed barrier scope",
  );
  const cooperative = version !== 1;
  requireExactKeys(scope, cooperative ? [...scopeKeys, "schemaVersion",
    "maintenanceMode", "expectedOwnerAgreementDigest",
    "expectedTechnicalControlManifestDigest", ...(version === 3 ?
      ["expectedAdministratorAgreementDigest",
        "expectedAdministratorSourceRevision",
        "expectedAdministratorSourceDigest",
        "expectedEffectiveIamDigest",
        ...(scope.expectedHistoricalRiskDigest !== undefined ?
          ["expectedHistoricalRiskDigest"] : [])] : [])] : scopeKeys,
  "closed barrier scope");
  if (cooperative && (scope.schemaVersion !== version ||
      scope.maintenanceMode !== (version === 3 ?
        "develop-administrator-agreement" : "owner-agreement")) ||
      (version === 3 && scope.environment !== "develop")) {
    return failAdapter("Owner maintenance must be explicitly versioned.");
  }
  const activeRevision = requireNullableRevision(scope.expectedActiveRevision);
  const activeDigest = requireNullableDigest(scope.expectedActiveDigest);
  if ((activeRevision === null) !== (activeDigest === null)) {
    return failAdapter("Active revision and digest must change together.");
  }
  const writerInventoryRevision = requireIdentifier(
    scope.writerInventoryRevision,
    "writer inventory revision",
  );
  const writerInventoryDigest = requireDigest(
    scope.writerInventoryDigest,
    "writer inventory digest",
  );
  if (writerInventoryRevision !== inventoryFor(version).revision ||
      writerInventoryDigest !== inventoryFor(version).digest) {
    return failAdapter("Closed barrier scope uses another writer inventory.");
  }
  const common = {
    environment: requireEnvironment(scope.environment),
    transitionId: requireIdentifier(scope.transitionId, "transitionId"),
    expectedAuthoritativeDigest: requireDigest(
      scope.expectedAuthoritativeDigest,
      "expected authoritative digest",
    ),
    expectedStateRevision: requireNonNegativeInteger(
      scope.expectedStateRevision,
      "expected state revision",
    ),
    expectedWriteEpoch: requireNonNegativeInteger(
      scope.expectedWriteEpoch,
      "expected write epoch",
    ),
    expectedActiveRevision: activeRevision,
    expectedActiveDigest: activeDigest,
    expectedBarrierRevision: requireIdentifier(
      scope.expectedBarrierRevision,
      "expected barrier revision",
    ),
    expectedRulesRevision: requireIdentifier(
      scope.expectedRulesRevision,
      "expected Rules revision",
    ),
    expectedRulesDigest: requireDigest(
      scope.expectedRulesDigest,
      "expected Rules digest",
    ),
    expectedControlManifestDigest: requireDigest(
      scope.expectedControlManifestDigest,
      "expected control manifest digest",
    ),
    expectedWorkbookFileId: requireIdentifier(
      scope.expectedWorkbookFileId,
      "expected workbook file ID",
    ),
    expectedWorkbookRevision: requireIdentifier(
      scope.expectedWorkbookRevision,
      "expected workbook revision",
    ),
    expectedWorkbookDigest: requireDigest(
      scope.expectedWorkbookDigest,
      "expected workbook digest",
    ),
    expectedCausalSetRevision: requireIdentifier(
      scope.expectedCausalSetRevision,
      "expected causal-set revision",
    ),
    expectedCausalSetDigest: requireDigest(
      scope.expectedCausalSetDigest,
      "expected causal-set digest",
    ),
    minimumQuietHorizonMillis: requirePositiveInteger(
      scope.minimumQuietHorizonMillis,
      "minimum quiet horizon",
    ),
    maximumEvidenceAgeMillis: requirePositiveInteger(
      scope.maximumEvidenceAgeMillis,
      "maximum evidence age",
    ),
    writerInventoryRevision: inventoryFor(version).revision,
    writerInventoryDigest: inventoryFor(version).digest,
  };
  return cooperative ? {
    ...common, ...(version === 3 ? {schemaVersion: 3 as const,
      maintenanceMode: "develop-administrator-agreement" as const,
      expectedAdministratorAgreementDigest: requireDigest(
        scope.expectedAdministratorAgreementDigest, "administrator agreement"),
      expectedAdministratorSourceRevision: requireIdentifier(
        scope.expectedAdministratorSourceRevision, "administrator source"),
      expectedAdministratorSourceDigest: requireDigest(
        scope.expectedAdministratorSourceDigest, "administrator source digest"),
      expectedEffectiveIamDigest: requireDigest(
        scope.expectedEffectiveIamDigest, "effective IAM digest"),
      ...(scope.expectedHistoricalRiskDigest !== undefined ? {
        expectedHistoricalRiskDigest: requireDigest(
          scope.expectedHistoricalRiskDigest,
          "historical risk acceptance digest"),
      } : {}),
    } : {schemaVersion: 2 as const,
      maintenanceMode: "owner-agreement" as const}),
    expectedOwnerAgreementDigest: requireDigest(
      scope.expectedOwnerAgreementDigest, "owner agreement digest",
    ),
    expectedTechnicalControlManifestDigest: requireDigest(
      scope.expectedTechnicalControlManifestDigest, "technical control digest",
    ),
  } : common;
};

const sameCanonicalValue = (left: unknown, right: unknown): boolean =>
  canonicalShiftPlanningJson(left) === canonicalShiftPlanningJson(right);

/**
 * Builds the exact checkpoint a trusted control-plane driver must persist and
 * return while every manifested fence remains held.
 * @param {object} input Exact scope, hold revision, and verified evidence.
 * @param {number} version Explicit policy version.
 * @param {boolean} bootstrapHistorical Selects the single ADR-0030 initializer.
 * @return {ShiftPlanningTrustedIntakeBarrierCheckpoint} Detached checkpoint.
 */
const createCheckpoint = (input: {
  scope: ShiftPlanningClosedBarrierScope;
  holdRevision: string;
  evidence: unknown;
}, version: PolicyVersion = 1, bootstrapHistorical = false):
ShiftPlanningTrustedIntakeBarrierCheckpoint => {
  const scope = parseScope(input.scope, version);
  const evidence = bootstrapHistorical ?
    parseDevelopCoverageBootstrapHistoricalBarrierEvidence(input.evidence) :
    version === 3 ?
      parseShiftPlanningAdministratorAgreementIntakeBarrierEvidence(
        input.evidence) :
      version === 2 ?
        parseShiftPlanningOwnerAgreementIntakeBarrierEvidenceEnvelope(
          input.evidence,
        ) :
        parseShiftPlanningIntakeBarrierEvidenceEnvelope(input.evidence);
  const payload = {
    schemaVersion: version,
    scope,
    scopeDigest: createShiftPlanningDigest(scope),
    holdRevision: requireIdentifier(input.holdRevision, "hold revision"),
    evidence,
    evidenceDigest: evidence.digest,
  };
  return deepFreeze({
    ...payload,
    checkpointDigest: createShiftPlanningDigest(payload),
  });
};

/**
 * Revalidates one untrusted durable checkpoint from the control plane.
 * @param {unknown} value Untrusted control-plane checkpoint.
 * @param {number} version Explicit policy version.
 * @param {boolean} bootstrapHistorical Selects the single ADR-0030 initializer.
 * @return {ShiftPlanningTrustedIntakeBarrierCheckpoint} Exact checkpoint.
 */
const parseCheckpoint = (
  value: unknown,
  version: PolicyVersion = 1,
  bootstrapHistorical = false,
): ShiftPlanningTrustedIntakeBarrierCheckpoint => {
  const checkpoint = requireRecord(
    detachedCanonicalValue(value, "trusted barrier checkpoint"),
    "trusted barrier checkpoint",
  );
  requireExactKeys(checkpoint, checkpointKeys, "trusted barrier checkpoint");
  if (
    checkpoint.schemaVersion !== version
  ) {
    return failAdapter("Trusted barrier checkpoint version is unsupported.");
  }
  const expected = createCheckpoint({
    scope: checkpoint.scope as ShiftPlanningClosedBarrierScope,
    holdRevision: requireIdentifier(
      checkpoint.holdRevision,
      "hold revision",
    ),
    evidence: checkpoint.evidence,
  }, version, bootstrapHistorical);
  if (
    requireDigest(checkpoint.scopeDigest, "scope digest") !==
      expected.scopeDigest ||
    requireDigest(checkpoint.evidenceDigest, "evidence digest") !==
      expected.evidenceDigest ||
    requireDigest(checkpoint.checkpointDigest, "checkpoint digest") !==
      expected.checkpointDigest
  ) {
    return failAdapter("Trusted barrier checkpoint digest does not match.");
  }
  return expected;
};

const requireCheckpointForScope = (
  value: unknown,
  scope: ShiftPlanningClosedBarrierScope,
  version: PolicyVersion = 1,
  bootstrapHistorical = false,
): ShiftPlanningTrustedIntakeBarrierCheckpoint => {
  const checkpoint = parseCheckpoint(value, version, bootstrapHistorical);
  const expectedScopeDigest = createShiftPlanningDigest(scope);
  if (
    checkpoint.scopeDigest !== expectedScopeDigest ||
    !sameCanonicalValue(checkpoint.scope, scope)
  ) {
    return failAdapter("Trusted barrier checkpoint belongs to another scope.");
  }
  return checkpoint;
};

const requireFailurePhase = (
  value: unknown,
): ShiftPlanningIntakeBarrierFailurePhase => {
  if (
    value !== "close" &&
    value !== "initialReadBack" &&
    value !== "operation" &&
    value !== "finalReadBack"
  ) {
    return failAdapter("Barrier failure phase is invalid.");
  }
  return value;
};

const parseOwnerIncident = (value: unknown):
ShiftPlanningOwnerMaintenanceIncident => {
  const incident = requireRecord(value, "owner maintenance incident");
  requireExactKeys(incident, ["agreementDigest", "reason", "observationDigest"],
    "owner maintenance incident");
  if (!["agreement_expired", "owner_reported_activity", "owner_withdrawn",
    "authority_drift", "uncertain_write", "readback_unavailable",
    "operation_failed"].includes(incident.reason as string)) {
    return failAdapter("Owner maintenance incident reason is invalid.");
  }
  return {
    agreementDigest: requireDigest(
      incident.agreementDigest, "agreement digest",
    ),
    reason: incident.reason as ShiftPlanningOwnerMaintenanceIncident["reason"],
    observationDigest: incident.observationDigest === null ? null :
      requireDigest(incident.observationDigest, "owner observation digest"),
  };
};
const parseAdministratorIncident = (value: unknown):
ShiftPlanningAdministratorMaintenanceIncident => {
  const incident = requireRecord(value, "administrator maintenance incident");
  if (!["agreement_expired", "administrator_reported_activity",
    "administrator_withdrawn", "authority_drift", "uncertain_write",
    "readback_unavailable", "operation_failed"].includes(
    incident.reason as string)) return failAdapter("Invalid admin incident.");
  const mapped = parseOwnerIncident({...incident,
    reason: incident.reason === "administrator_reported_activity" ?
      "owner_reported_activity" :
      incident.reason === "administrator_withdrawn" ?
        "owner_withdrawn" : incident.reason});
  return {...mapped, reason: incident.reason as
    ShiftPlanningAdministratorMaintenanceIncident["reason"]};
};

const failurePayload = (
  request: ShiftPlanningIntakeBarrierFailureClosureRequest,
  failedAtMillis: number,
) => {
  if (request.ownerIncident && request.administratorIncident ||
      request.administratorIncident && request.environment !== "develop") {
    return failAdapter("Administrator incident is explicit develop-only.");
  }
  return {
    schemaVersion: request.administratorIncident ? 3 as const :
      request.ownerIncident !== undefined ? 2 as const : 1 as const,
    ...(request.ownerIncident !== undefined ? {
      ownerIncident: parseOwnerIncident(request.ownerIncident),
    } : {}),
    ...(request.administratorIncident ? {administratorIncident:
    parseAdministratorIncident(request.administratorIncident)} : {}),
    operationKind: "intakeBarrierFailureClosure" as const,
    environment: requireEnvironment(request.environment),
    transitionId: requireIdentifier(request.transitionId, "transitionId"),
    scopeDigest: requireDigest(request.scopeDigest, "scope digest"),
    holdRevision: requireIdentifier(request.holdRevision, "hold revision"),
    checkpointDigest: requireDigest(
      request.checkpointDigest,
      "checkpoint digest",
    ),
    phase: requireFailurePhase(request.phase),
    failedAtMillis: requireNonNegativeInteger(
      failedAtMillis, "failure instant"),
  };
};

export const createShiftPlanningIntakeBarrierFailureClosureRecord = (
  request: ShiftPlanningIntakeBarrierFailureClosureRequest,
  failedAtMillis: number,
): ShiftPlanningIntakeBarrierFailureClosureRecord => {
  const payload = failurePayload(request, failedAtMillis);
  return deepFreeze({
    ...payload,
    failureDigest: createShiftPlanningDigest(payload),
  });
};

export const parseShiftPlanningIntakeBarrierFailureClosureRecord = (
  value: unknown,
): ShiftPlanningIntakeBarrierFailureClosureRecord => {
  const record = requireRecord(
    detachedCanonicalValue(value, "barrier failure closure"),
    "barrier failure closure",
  );
  requireExactKeys(record, record.schemaVersion === 3 ?
    [...failureRecordKeys, "administratorIncident"] :
    record.schemaVersion === 2 ?
      [...failureRecordKeys, "ownerIncident"] : failureRecordKeys,
  "barrier failure closure");
  if (
    ![1, 2, 3].includes(record.schemaVersion as number) ||
    record.operationKind !== "intakeBarrierFailureClosure"
  ) {
    return failAdapter("Barrier failure closure discriminator is invalid.");
  }
  const expected = createShiftPlanningIntakeBarrierFailureClosureRecord(
    {
      environment: requireEnvironment(record.environment),
      transitionId: requireIdentifier(record.transitionId, "transitionId"),
      scopeDigest: requireDigest(record.scopeDigest, "scope digest"),
      holdRevision: requireIdentifier(record.holdRevision, "hold revision"),
      checkpointDigest: requireDigest(
        record.checkpointDigest,
        "checkpoint digest",
      ),
      phase: requireFailurePhase(record.phase),
      ...(record.schemaVersion === 2 ? {
        ownerIncident: parseOwnerIncident(record.ownerIncident),
      } : {}),
      ...(record.schemaVersion === 3 ? {administratorIncident:
        parseAdministratorIncident(record.administratorIncident)} : {}),
    },
    requireNonNegativeInteger(record.failedAtMillis, "failure instant"),
  );
  if (
    requireDigest(record.failureDigest, "failure digest") !==
      expected.failureDigest
  ) {
    return failAdapter("Barrier failure closure digest does not match.");
  }
  return expected;
};

const requireFailureRecordMatches = (
  value: unknown,
  request: ShiftPlanningIntakeBarrierFailureClosureRequest,
): ShiftPlanningIntakeBarrierFailureClosureRecord => {
  const record = parseShiftPlanningIntakeBarrierFailureClosureRecord(value);
  if (
    record.environment !== request.environment ||
    record.transitionId !== request.transitionId ||
    record.scopeDigest !== request.scopeDigest ||
    record.holdRevision !== request.holdRevision ||
    record.checkpointDigest !== request.checkpointDigest ||
    record.phase !== request.phase ||
    !sameCanonicalValue(
      record.ownerIncident ?? null, request.ownerIncident ?? null,
    ) || !sameCanonicalValue(
      record.administratorIncident ?? null,
      request.administratorIncident ?? null,
    )
  ) {
    return failAdapter("Retained barrier failure closure does not match.");
  }
  return record;
};

const retainFailureClosure = async (
  dependencies: {
    controlPlane: ShiftPlanningTrustedIntakeBarrierControlPlane;
    failurePersistence: ShiftPlanningIntakeBarrierFailureClosurePersistence;
  },
  scope: ShiftPlanningClosedBarrierScope,
  phase: ShiftPlanningIntakeBarrierFailurePhase,
  previousCheckpoint: ShiftPlanningTrustedIntakeBarrierCheckpoint | null,
  version: PolicyVersion = 1,
  ownerIncident?: ShiftPlanningOwnerMaintenanceIncident,
  administratorIncident?: ShiftPlanningAdministratorMaintenanceIncident,
  bootstrapHistorical = false,
): Promise<void> => {
  try {
    const checkpoint = requireCheckpointForScope(
      await dependencies.controlPlane.readBackClosed(scope),
      scope, version, bootstrapHistorical,
    );
    if (
      previousCheckpoint !== null &&
      checkpoint.checkpointDigest !== previousCheckpoint.checkpointDigest
    ) {
      return failAdapter("Closed barrier checkpoint drifted after failure.");
    }
    const request: ShiftPlanningIntakeBarrierFailureClosureRequest = {
      environment: scope.environment,
      transitionId: scope.transitionId,
      scopeDigest: checkpoint.scopeDigest,
      holdRevision: checkpoint.holdRevision,
      checkpointDigest: checkpoint.checkpointDigest,
      phase,
      ...(ownerIncident ? {ownerIncident} : {}),
      ...(administratorIncident ? {administratorIncident} : {}),
    };
    const retained = await dependencies.failurePersistence
      .retainFailureAndReadBack(request);
    requireFailureRecordMatches(retained, request);
  } catch {
    return failAdapter(
      "Failed barrier closure could not be durably proven and retained.",
    );
  }
};

/**
 * Creates the production-shaped adapter around injected multi-service controls.
 * It verifies the durable held checkpoint before and after the one callback. On
 * failure it re-reads the closed state and retains an immutable incident before
 * propagating the original error. If that durable proof or journal also fails,
 * it masks the original with a stable fail-closed conflict. It never exposes or
 * invokes reopen behavior.
 * @param {object} dependencies Trusted control plane and failure journal.
 * @param {number} version Explicit policy version.
 * @param {boolean} bootstrapHistorical Selects the single ADR-0030 initializer.
 * @return {ShiftPlanningIntakeBarrierAdapter} No-reopen barrier adapter.
 */
const createBarrierAdapter = (
  dependencies: {
    controlPlane: ShiftPlanningTrustedIntakeBarrierControlPlane;
    failurePersistence: ShiftPlanningIntakeBarrierFailureClosurePersistence;
    readClockMillis?: () => number;
    onFirestoreError?: BarrierFailureObserver;
  },
  version: PolicyVersion = 1,
  bootstrapHistorical = false,
): ShiftPlanningIntakeBarrierAdapter => ({
  async assertReadOnlyReplayAllowed(scopeValue): Promise<void> {
    const scope = parseScope(scopeValue, version);
    const failure = await dependencies.failurePersistence.readExistingFailure({
      environment: scope.environment, transitionId: scope.transitionId,
    });
    if (failure !== null) {
      parseShiftPlanningIntakeBarrierFailureClosureRecord(failure);
      return failAdapter("Maintenance replay remains incident-closed.");
    }
  },
  async withClosedIntakeBarrier<Result>(
    scopeValue: ShiftPlanningClosedBarrierScope,
    operation: (evidence: unknown) => Promise<Result>,
  ): Promise<Result> {
    const scope = deepFreeze(parseScope(scopeValue, version));
    const scopeDigest = createShiftPlanningDigest(scope);
    const existingFailure = await dependencies.failurePersistence
      .readExistingFailure({
        environment: scope.environment,
        transitionId: scope.transitionId,
      });
    if (existingFailure !== null) {
      const record = parseShiftPlanningIntakeBarrierFailureClosureRecord(
        existingFailure,
      );
      if (record.scopeDigest !== scopeDigest) {
        return failAdapter(
          "Barrier transition has a failure closure for another scope.",
        );
      }
      return failAdapter(
        "Barrier transition is durably closed after an earlier failure.",
      );
    }

    let phase: ShiftPlanningIntakeBarrierFailurePhase = "close";
    let observationDigest: ShiftPlanningDigest | null = null;
    let reason: ShiftPlanningOwnerMaintenanceIncident["reason"] =
      "operation_failed";
    let administratorReason:
      ShiftPlanningAdministratorMaintenanceIncident["reason"] =
        "operation_failed";
    let incidentKind = version === 3 ? "administrator" : "owner";
    let administratorIdentity: ShiftPlanningDigest | undefined;
    const freshOwner = async (
      value: ShiftPlanningTrustedIntakeBarrierCheckpoint,
      supplied?: {observation: unknown},
    ): Promise<void> => {
      if (version === 1) return;
      incidentKind = "owner";
      const command = {...scope};
      Reflect.deleteProperty(command, "writerInventoryRevision");
      Reflect.deleteProperty(command, "writerInventoryDigest");
      if (!dependencies.controlPlane.readBackOwnerObservation ||
          !dependencies.readClockMillis ||
          command.schemaVersion === undefined) {
        return failAdapter("A fresh owner observation and clock are required.");
      }
      let observation: unknown;
      try {
        observation = supplied ? supplied.observation :
          await dependencies.controlPlane.readBackOwnerObservation(scope);
        observationDigest = createShiftPlanningDigest(observation);
      } catch (error) {
        reason = "readback_unavailable";
        observationDigest = null;
        throw error;
      }
      const now = dependencies.readClockMillis();
      const parse = bootstrapHistorical ?
        parseDevelopCoverageBootstrapHistoricalBarrierEvidence :
        parseShiftPlanningMaintenanceBarrierEvidenceEnvelope;
      const {payload} = parse(value.evidence);
      if (payload.schemaVersion === 1) {
        return failAdapter("Owner evidence missing.");
      }
      const observed = typeof observation === "object" && observation !== null ?
        observation as UnknownRecord : {};
      reason = now >= payload.ownerAgreement.payload.intent.endsAtMillis ?
        "agreement_expired" : observed.ownerActivity !== "none-reported" ?
          "owner_reported_activity" : observed.agreementStatus !== "confirmed" ?
            "owner_withdrawn" : observed.unresolvedWriteCount !== 0 ?
              "uncertain_write" : "authority_drift";
      if (command.schemaVersion === 2) {
        verifyShiftPlanningOwnerAgreementIntakeBarrierEvidence(
          value.evidence, command, now);
      }
      assertShiftPlanningOwnerMaintenanceObservation({
        agreement: payload.ownerAgreement, observation,
        environment: command.environment, operationId: command.transitionId,
        workbookFileId: command.expectedWorkbookFileId,
        workbookRevision: command.expectedWorkbookRevision,
        workbookDigest: command.expectedWorkbookDigest,
        writeEpoch: command.expectedWriteEpoch,
        activeRevision: command.expectedActiveRevision,
        activeDigest: command.expectedActiveDigest,
        authoritativeDigest: command.expectedAuthoritativeDigest,
        technicalControlManifestDigest:
          command.expectedTechnicalControlManifestDigest,
        nowMillis: now,
        maximumEvidenceAgeMillis: command.maximumEvidenceAgeMillis,
        requireFreshWindow: true,
      });
      reason = "operation_failed";
      incidentKind = version === 3 ? "administrator" : "owner";
    };
    const freshAdministrator = async (
      value: ShiftPlanningTrustedIntakeBarrierCheckpoint,
      supplied?: {observation: unknown},
    ): Promise<void> => {
      if (version !== 3 || scope.schemaVersion !== 3) return;
      incidentKind = "administrator";
      administratorReason = "readback_unavailable";
      observationDigest = null;
      if (!dependencies.controlPlane.readBackAdministratorObservation ||
          !dependencies.readClockMillis) {
        return failAdapter("Fresh administrator facts and clock are required.");
      }
      let observation: unknown;
      try {
        observation = supplied ? supplied.observation :
          await dependencies.controlPlane
            .readBackAdministratorObservation(scope);
        observationDigest = createShiftPlanningDigest(observation);
      } catch (error) {
        administratorReason = "readback_unavailable";
        observationDigest = null; throw error;
      }
      const parse = bootstrapHistorical ?
        parseDevelopCoverageBootstrapHistoricalBarrierEvidence :
        parseShiftPlanningAdministratorAgreementIntakeBarrierEvidence;
      const {payload} = parse(value.evidence);
      if (payload.schemaVersion !== 3) {
        return failAdapter("Administrator facts missing.");
      }
      const now = dependencies.readClockMillis();
      const observed = requireRecord(observation, "administrator observation");
      administratorReason = now >= payload.administratorAgreement.payload.intent
        .endsAtMillis ? "agreement_expired" :
        observed.administratorActivity !== "none-reported" ?
          "administrator_reported_activity" :
          observed.agreementStatus !== "confirmed" ? "administrator_withdrawn" :
            observed.unresolvedWriteCount !== 0 ? "uncertain_write" :
              "authority_drift";
      const command = {...scope};
      Reflect.deleteProperty(command, "writerInventoryRevision");
      Reflect.deleteProperty(command, "writerInventoryDigest");
      const verify = bootstrapHistorical ?
        verifyDevelopCoverageBootstrapHistoricalBarrierEvidence :
        verifyShiftPlanningAdministratorAgreementIntakeBarrierEvidence;
      verify(value.evidence, command, now);
      const identity = assertShiftPlanningAdministratorMaintenanceObservation({
        agreement: payload.administratorAgreement, observation,
        environment: scope.environment,
        ownerAgreementDigest: scope.expectedOwnerAgreementDigest,
        affectedScopeDigest: scope.expectedAuthoritativeDigest,
        writeEpoch: scope.expectedWriteEpoch,
        activeRevision: scope.expectedActiveRevision,
        activeDigest: scope.expectedActiveDigest,
        technicalControlManifestDigest:
          scope.expectedTechnicalControlManifestDigest,
        sourceRevision: scope.expectedAdministratorSourceRevision,
        sourceDigest: scope.expectedAdministratorSourceDigest,
        effectiveIamDigest: scope.expectedEffectiveIamDigest,
        operationId: scope.transitionId, operationKind: "maintenance-entry",
        operationManifestDigest: scope.expectedTechnicalControlManifestDigest,
        nowMillis: now,
        maximumEvidenceAgeMillis: scope.maximumEvidenceAgeMillis,
        requireFreshWindow: true,
      });
      if (administratorIdentity && administratorIdentity !== identity) {
        return failAdapter("Administrator report changed during hold.");
      }
      administratorIdentity = identity;
      administratorReason = "operation_failed";
    };
    const lastJointObservationAt = new Map<string, number>();
    const readFreshPhase = async (
      context: ShiftPlanningCooperativeObservationContext,
    ) => {
      if (version !== 3 ||
          !dependencies.controlPlane.readBackCooperativeObservation) {
        return {checkpoint: requireCheckpointForScope(
          await dependencies.controlPlane.readBackClosed(scope),
          scope, version, bootstrapHistorical),
        owner: undefined, administrator: undefined};
      }
      if (!dependencies.readClockMillis) {
        return failAdapter("A current clock is required for a joint read.");
      }
      const startedAt = dependencies.readClockMillis();
      const bundle = requireRecord(detachedCanonicalValue(
        await dependencies.controlPlane
          .readBackCooperativeObservation(scope, context),
        "cooperative phase observation"), "cooperative phase observation");
      requireExactKeys(bundle, ["checkpoint", "ownerObservation",
        "administratorObservation"], "cooperative phase observation");
      for (const field of ["ownerObservation", "administratorObservation"]) {
        const facts = requireRecord(bundle[field], field);
        const observedAt = requireNonNegativeInteger(
          facts.observedAtMillis, `${field} time`);
        if (observedAt < startedAt ||
            observedAt > dependencies.readClockMillis() ||
            observedAt <= (lastJointObservationAt.get(field) ?? -1)) {
          return failAdapter("Cooperative facts must belong to this phase.");
        }
        lastJointObservationAt.set(field, observedAt);
      }
      return {checkpoint: requireCheckpointForScope(
        bundle.checkpoint, scope, version, bootstrapHistorical),
      owner: {observation: bundle.ownerObservation},
      administrator: {observation: bundle.administratorObservation}};
    };
    let checkpoint: ShiftPlanningTrustedIntakeBarrierCheckpoint | null = null;
    try {
      checkpoint = requireCheckpointForScope(
        await dependencies.controlPlane.closeAndCollect(scope),
        scope, version, bootstrapHistorical,
      );
      phase = "initialReadBack";
      const initialPhase = await readFreshPhase({phase: "initial"});
      const initialReadBack = initialPhase.checkpoint;
      if (initialReadBack.checkpointDigest !== checkpoint.checkpointDigest) {
        return failAdapter("Initial closed barrier read-back drifted.");
      }
      checkpoint = initialReadBack;
      await freshOwner(checkpoint, initialPhase.owner);
      await freshAdministrator(checkpoint, initialPhase.administrator);
      phase = "operation";
      const result = await operation(checkpoint.evidence);
      phase = "finalReadBack";
      const finalPhase = await readFreshPhase({
        phase: "final", operationResult: result,
      });
      const finalReadBack = finalPhase.checkpoint;
      if (finalReadBack.checkpointDigest !== checkpoint.checkpointDigest) {
        return failAdapter("Final closed barrier read-back drifted.");
      }
      await freshOwner(finalReadBack, finalPhase.owner);
      await freshAdministrator(finalReadBack, finalPhase.administrator);
      return result;
    } catch (error) {
      // Failure closure may replace the original exception with a conflict.
      // The Develop operator records only its classification before that read.
      if (dependencies.onFirestoreError) {
        try {
          await dependencies.onFirestoreError(phase, error);
        } catch {
          // A diagnostic sink cannot prevent the durable incident and cleanup.
        }
      }
      await retainFailureClosure(
        dependencies,
        scope,
        phase,
        checkpoint, version,
        version !== 1 && scope.schemaVersion !== undefined &&
          incidentKind === "owner" ? {
            agreementDigest: scope.expectedOwnerAgreementDigest,
            reason, observationDigest,
          } : undefined,
        version === 3 && scope.schemaVersion === 3 &&
          incidentKind === "administrator" ? {
            agreementDigest: scope.expectedAdministratorAgreementDigest,
            reason: administratorReason, observationDigest,
          } : undefined, bootstrapHistorical,
      );
      throw error;
    }
  },
});


/**
 * Creates a strict v1 checkpoint; explicit owner capability is unsupported.
 * @param {object} input Exact strict scope, hold and evidence.
 * @return {ShiftPlanningTrustedIntakeBarrierCheckpoint} Strict checkpoint.
 */
export const createShiftPlanningTrustedIntakeBarrierCheckpoint = (input: {
  scope: ShiftPlanningClosedBarrierScope;
  holdRevision: string;
  evidence: unknown;
}): ShiftPlanningTrustedIntakeBarrierCheckpoint => createCheckpoint(input);

/**
 * Parses strict v1 checkpoints without a cooperative fallback.
 * @param {unknown} value Untrusted strict checkpoint.
 * @return {ShiftPlanningTrustedIntakeBarrierCheckpoint} Strict checkpoint.
 */
export const parseShiftPlanningTrustedIntakeBarrierCheckpoint = (
  value: unknown,
): ShiftPlanningTrustedIntakeBarrierCheckpoint => parseCheckpoint(value);

/**
 * Creates a v2 checkpoint of technical controls and the historical commitment.
 * Current owner validity must come from the separate fresh observation port.
 * @param {object} input Explicit cooperative scope, hold and evidence.
 * @return {ShiftPlanningTrustedIntakeBarrierCheckpoint} Version 2 checkpoint.
 */
export const createShiftPlanningOwnerAgreementIntakeBarrierCheckpoint = (
  input: {
  scope: ShiftPlanningClosedBarrierScope;
  holdRevision: string;
  evidence: unknown;
  },
): ShiftPlanningTrustedIntakeBarrierCheckpoint => createCheckpoint(input, 2);

/**
 * Preserves the original strict control-plane contract.
 * @param {object} dependencies Strict controls and immutable failure journal.
 * @return {ShiftPlanningIntakeBarrierAdapter} Strict adapter.
 */
export const createTrustedShiftPlanningIntakeBarrierAdapter = (dependencies: {
  controlPlane: ShiftPlanningTrustedIntakeBarrierControlPlane;
  failurePersistence: ShiftPlanningIntakeBarrierFailureClosurePersistence;
}): ShiftPlanningIntakeBarrierAdapter => createBarrierAdapter(dependencies);

/**
 * Uses the held-control/incident workflow with explicit cooperative policy.
 * Before and after the callback, a fresh owner observation and actual clock are
 * checked. On failure only the technical hold is certified; expiry never renews
 * the commitment, retracts a write, retries a callback, or opens intake.
 * @param {object} dependencies Controls, fresh owner port and journal.
 * @return {ShiftPlanningIntakeBarrierAdapter} Explicit version 2 adapter.
 */
export const createTrustedShiftPlanningOwnerAgreementIntakeBarrierAdapter = (
  dependencies: {
    controlPlane: ShiftPlanningTrustedIntakeBarrierControlPlane & {
      readBackOwnerObservation(scope: ShiftPlanningClosedBarrierScope):
        Promise<unknown>;
    };
    failurePersistence: ShiftPlanningIntakeBarrierFailureClosurePersistence;
    readClockMillis: () => number;
  },
): ShiftPlanningIntakeBarrierAdapter =>
  createBarrierAdapter(dependencies, 2);

/**
 * Creates an explicitly versioned develop-only administrative checkpoint.
 * @param {object} input Exact v3 scope and held technical evidence.
 * @return {ShiftPlanningTrustedIntakeBarrierCheckpoint} Version 3 checkpoint.
 */
export const createShiftPlanningAdministratorBarrierCheckpoint = (
  input: {scope: ShiftPlanningClosedBarrierScope; holdRevision: string;
    evidence: unknown},
): ShiftPlanningTrustedIntakeBarrierCheckpoint => createCheckpoint(input, 3);

/**
 * Reuses closure/CAS/incidents with both independent fresh cooperation readers.
 * No administrator agreement can fence a workload or reopen expired intake.
 * @param {object} dependencies Explicit v3 readers, journal and trusted clock.
 * @return {ShiftPlanningIntakeBarrierAdapter} Develop-only opt-in adapter.
 */
export const createTrustedShiftPlanningAdministratorBarrierAdapter = (
  dependencies: {
    controlPlane: ShiftPlanningTrustedIntakeBarrierControlPlane & {
      readBackOwnerObservation(scope: ShiftPlanningClosedBarrierScope):
        Promise<unknown>;
      readBackAdministratorObservation(scope: ShiftPlanningClosedBarrierScope):
        Promise<unknown>;
    };
    failurePersistence: ShiftPlanningIntakeBarrierFailureClosurePersistence;
    readClockMillis: () => number;
    onFirestoreError?: BarrierFailureObserver;
  },
): ShiftPlanningIntakeBarrierAdapter => createBarrierAdapter(dependencies, 3);

/**
 * Builds the held checkpoint for the ADR-0030 initializer.
 * @param {object} input Exact scope, hold and evidence.
 * @return {object} Immutable, operation-bound checkpoint.
 */
export const createDevelopCoverageBootstrapHistoricalBarrierCheckpoint = (
  input: Parameters<
    typeof createShiftPlanningAdministratorBarrierCheckpoint>[0],
): ShiftPlanningTrustedIntakeBarrierCheckpoint =>
  createCheckpoint(input, 3, true);

/**
 * Requires fresh joint reads around this create-only operation.
 * @param {object} dependencies Current control plane, incident store and clock.
 * @return {object} Held barrier dedicated to this initializer.
 */
export const createTrustedDevelopCoverageBootstrapHistoricalBarrierAdapter = (
  dependencies: Parameters<
    typeof createTrustedShiftPlanningAdministratorBarrierAdapter>[0],
): ShiftPlanningIntakeBarrierAdapter => {
  if (typeof dependencies.controlPlane.readBackCooperativeObservation !==
      "function") {
    return failAdapter("Coverage initialization requires joint observations.");
  }
  return createBarrierAdapter(dependencies, 3, true);
};
