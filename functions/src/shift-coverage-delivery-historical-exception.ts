import type {
  DocumentData,
  DocumentSnapshot,
  Firestore,
} from "@google-cloud/firestore";
import {KeyObject, verify} from "node:crypto";
import {
  canonicalShiftPlanningJson,
  createShiftPlanningDigest as digest,
} from "./shift-planning-digest.js";
import {
  coverageWorkbookFencePath,
  verifyCoverageWorkbookScope,
} from "./shift-coverage-workbook-fence.js";
import type {
  CoverageWorkbookFence,
  CoverageWorkbookFenceScope,
} from "./shift-coverage-workbook-fence.js";

export const protocol = "hu084-develop-delivery-history-v1";
// Binds the original operation, admin, two-row projection, four notice
// destinations (effectsDigest), inventory and three reviewed evidence files.
export const reviewedPacketDigest =
  "shift-planning:v1:sha256:" +
  "d252cade42f1ebed00aead87ad59c7783550c1fcca5808dd6131c1a4bbb52bc6";
const project = "reguerta-9f27f";
const baselineVersion = "317";
const maxEvidenceAge = 60_000;
const maxWindow = 60 * 60_000;
const maxTransactionTime = 270_000;
const fail = (code: string): never => {
  throw Object.assign(new Error(code), {code});
};
const hash = (v: string) =>
  /^shift-planning:v1:sha256:[a-f0-9]{64}$/.test(v);
type Scope = CoverageWorkbookFenceScope;
export type DeliveryExceptionPacket = Pick<
  Scope,
  | "environment"
  | "workbookId"
  | "operationId"
  | "caseId"
  | "caseRevision"
  | "actorId"
  | "recoveryId"
  | "effectsDigest"
  | "submissionDigest"
  | "projectionDigest"
> & {
  protocol: typeof protocol;
  projectId: string;
  topologyDigest: string;
  evidenceSetDigest: string;
};
type Payload = {
  protocol: typeof protocol;
  scopeDigest: string;
  packetDigest: string;
  generation: string;
  acceptedHistoricalRisk: true;
  ownerKeepsRestriction: true;
  administratorsKeepControls: true;
  issuedAtMillis: number;
  expiresAtMillis: number;
};
type Approval = {payload: Payload; signature: string};

export const assertPacket = (packet: DeliveryExceptionPacket) => {
  if (digest(packet) !== reviewedPacketDigest) {
    return fail("delivery_exception_packet_mismatch");
  }
  return packet;
};

const bind = (packet: DeliveryExceptionPacket, scope: Scope) => {
  assertPacket(packet);
  verifyCoverageWorkbookScope(scope);
  const keys = [
    "environment",
    "workbookId",
    "operationId",
    "caseId",
    "caseRevision",
    "actorId",
    "recoveryId",
    "effectsDigest",
    "submissionDigest",
    "projectionDigest",
  ] as const;
  if (
    !keys.every((key) => packet[key] === scope[key]) ||
    scope.stateRevision !== 2 ||
    scope.writeEpoch !== 2
  ) {
    return fail("delivery_exception_scope_mismatch");
  }
};

export const verifyExecution = (input: {
  packet: DeliveryExceptionPacket;
  scope: Scope;
  approval: Approval;
  publicKey: KeyObject;
  nowMillis: number;
}) => {
  const {packet, scope, approval, publicKey, nowMillis} = input;
  bind(packet, scope);
  const p = approval?.payload;
  if (
    !p ||
    publicKey?.type !== "public" ||
    publicKey.asymmetricKeyType !== "ed25519" ||
    !Number.isSafeInteger(nowMillis) ||
    !Number.isSafeInteger(p.issuedAtMillis) ||
    !Number.isSafeInteger(p.expiresAtMillis) ||
    p.issuedAtMillis > nowMillis ||
    p.expiresAtMillis <= nowMillis ||
    p.expiresAtMillis - p.issuedAtMillis > maxWindow ||
    typeof p.generation !== "string" ||
    !/^[A-Za-z0-9_-]{1,128}$/.test(p.generation)
  ) {
    return fail("delivery_exception_execution_required");
  }
  const expected = {
    protocol,
    packetDigest: reviewedPacketDigest,
    scopeDigest: digest(scope),
    generation: p.generation,
    acceptedHistoricalRisk: true,
    ownerKeepsRestriction: true,
    administratorsKeepControls: true,
    issuedAtMillis: p.issuedAtMillis,
    expiresAtMillis: p.expiresAtMillis,
  };
  if (
    digest(p) !== digest(expected) ||
    typeof approval.signature !== "string" ||
    !/^[A-Za-z0-9+/]{86}==$/.test(approval.signature) ||
    Object.keys(approval).length !== 2 ||
    !verify(
      null,
      Buffer.from(canonicalShiftPlanningJson(expected)),
      publicKey,
      Buffer.from(approval.signature, "base64"),
    )
  ) {
    return fail("delivery_exception_execution_required");
  }
  return p;
};

// Frozen identities of the migration continuation and acceptance receipts.
// The diagnostic may rediscover them in another order and at another time.
const reviewedAppliedDigest =
  "shift-planning:v1:sha256:" +
  "1897e765128d5236ab3527483acb317a49325c7e167a620986b659c1dfc6b3e8";

const twoUnresolved = [
  {
    source: "pre-instrumentation",
    reason:
      "provider-outcomes-and-workbook-targets-not-recorded-" +
      "for-all-submitted-external-writes",
  },
  {
    source: "retired-runtime",
    reason:
      "retired-containers-do-not-establish-terminal-state-of-" +
      "requests-previously-submitted-to-providers",
  },
];
type Report = {
  readOnly: boolean;
  releaseAllowed: boolean;
  environment: string;
  projectId: string;
  operationId: string;
  workbookId: string;
  topologyDigest: string | null;
  blockers: string[];
  startedAt: string;
  observedAt: string;
  sources: {
    drive: {
      version: string;
      ownerView: boolean;
      observedAt: number | string;
    };
    cloud: {observedAt: number | string};
    drain: {
      historicalCompleteness: string;
      unresolved: {source: string; reason: string}[];
      observedAt: number | string;
      observedPending: unknown[];
      knownApplied: {
        kind: string;
        operationId: string;
        projectionDigest: string;
      }[];
    };
  };
};
const instant = (value: string | number) =>
  typeof value === "number" ? value : Date.parse(value);

// Evaluate the actual connector report. Its original unknowns stay intact.
export const verifyExceptionReadiness = (
  packet: DeliveryExceptionPacket,
  report: Report,
  options: {lockedVersion?: string; nowMillis?: number} = {},
) => {
  assertPacket(packet);
  const now = options.nowMillis ?? Date.now();
  const version = options.lockedVersion ?? baselineVersion;
  if (
    !/^\d+$/.test(version) ||
    (options.lockedVersion !== undefined &&
      BigInt(version) <= BigInt(baselineVersion))
  ) {
    return fail("delivery_exception_version_changed");
  }
  const start = Date.parse(report.startedAt);
  const end = Date.parse(report.observedAt);
  const {drive, cloud, drain} = report.sources;
  if (
    !Number.isSafeInteger(now) ||
    !Number.isSafeInteger(start) ||
    !Number.isSafeInteger(end) ||
    start > end ||
    end > now ||
    now - start > maxEvidenceAge ||
    ![drive, cloud, drain].every((source) => {
      const t = instant(source.observedAt);
      return Number.isSafeInteger(t) && t >= start && t <= end;
    })
  ) {
    return fail("delivery_exception_inventory_stale");
  }
  if (
    report.projectId !== project ||
    report.environment !== packet.environment ||
    report.operationId !== packet.operationId ||
    report.workbookId !== packet.workbookId ||
    report.topologyDigest !== packet.topologyDigest ||
    report.readOnly !== true ||
    report.releaseAllowed !== false ||
    drive.ownerView !== true ||
    drive.version !== version ||
    digest(report.blockers) !== digest(["drain:unresolved-submissions"]) ||
    drain.historicalCompleteness !== "unknown" ||
    !Array.isArray(drain.observedPending) ||
    drain.observedPending.length !== 0 ||
    !Array.isArray(drain.unresolved) ||
    digest(
      [...drain.unresolved].sort((a, b) =>
        a.source.localeCompare(b.source, "en"),
      ),
    ) !== digest(twoUnresolved)
  ) {
    return fail("delivery_exception_inventory_changed");
  }
  if (!Array.isArray(drain.knownApplied) || drain.knownApplied.length !== 2) {
    return fail("delivery_exception_projection_changed");
  }
  const applied = drain.knownApplied
    .map(({kind, operationId, projectionDigest}) =>
      digest({kind, operationId, projectionDigest}),
    )
    .sort();
  if (digest(applied) !== reviewedAppliedDigest) {
    return fail("delivery_exception_projection_changed");
  }
};

export const executionPath = (packet: DeliveryExceptionPacket) => {
  assertPacket(packet);
  return (
    "develop/plus-collections/shiftCoverageEffects/" +
    packet.operationId +
    "/workbookExceptionExecutions/" +
    packet.recoveryId
  );
};
export const heldRecord = (input: {
  packet: DeliveryExceptionPacket;
  scope: Scope;
  generation: string;
  lockedVersion: string;
  restrictionDigest: string;
  approval: Approval;
}) => {
  const {
    packet,
    scope,
    generation,
    lockedVersion,
    restrictionDigest,
    approval,
  } = input;
  bind(packet, scope);
  if (
    generation !== approval.payload.generation ||
    !/^\d+$/.test(lockedVersion) ||
    BigInt(lockedVersion) <= BigInt(baselineVersion) ||
    !hash(restrictionDigest)
  ) {
    return fail("delivery_exception_invalid_hold");
  }
  return {
    protocol,
    state: "held",
    scopeDigest: digest(scope),
    packetDigest: reviewedPacketDigest,
    generation,
    lockedVersion,
    restrictionDigest,
    approvalDigest: digest(approval),
  };
};

type Hold = ReturnType<typeof heldRecord>;
export type HistoricalExceptionReceipt = Pick<
  Hold,
  | "protocol"
  | "packetDigest"
  | "generation"
  | "lockedVersion"
  | "restrictionDigest"
  | "approvalDigest"
> & {historicalCompleteness: "unknown"};
type DriveObservation = {
  workbookId: string;
  scopeDigest: string;
  generation: string;
  version: string;
  restrictionDigest: string;
  readOnly: boolean;
  ownerRestricted: boolean;
};
export type DeliveryHistoricalException = {
  packet: DeliveryExceptionPacket;
  publicKey: KeyObject;
  readiness: {inspect(request: {operationId: string}): Promise<Report>};
  drive: {
    observeHeld(
      scope: Scope,
      generation: string,
    ): Promise<DriveObservation>;
  };
};
type Stored = DocumentSnapshot<DocumentData>;
const sameVersion = (a: Stored, b: Stored) =>
  a.exists &&
  b.exists &&
  !!a.updateTime &&
  !!b.updateTime &&
  a.updateTime.isEqual(b.updateTime);

export const createDevelopDeliveryExceptionFence = (
  input: DeliveryHistoricalException & {
    firestore: Firestore;
    nowMillis(): number;
  },
): CoverageWorkbookFence => {
  const db = input.firestore;
  const packet = Object.freeze({...assertPacket(input.packet)});
  const dbProject = Reflect.get(db, "projectId");
  const emulator = process.env.FIRESTORE_EMULATOR_HOST;
  const local =
    dbProject === "demo-reguerta-hu084-coverage" &&
    process.env.GCLOUD_PROJECT === dbProject &&
    emulator === "127.0.0.1:8798";
  if (
    db.databaseId !== "(default)" ||
    !(
      local ||
      (dbProject === project &&
        !emulator &&
        !process.env.FIREBASE_AUTH_EMULATOR_HOST)
    ) ||
    process.env.FIRESTORE_HOST ||
    process.env.DATASTORE_EMULATOR_HOST
  ) {
    return fail("delivery_exception_develop_required");
  }
  const auth = db.doc(executionPath(packet));
  const book = db.doc(coverageWorkbookFencePath(packet.workbookId));
  return {
    async withFence(rawScope, action) {
      const scope = Object.freeze({...rawScope});
      bind(packet, scope);
      const [firstHold, firstApproval] = await db.getAll(book, auth);
      if (!firstHold.exists || !firstApproval.exists) {
        return fail("delivery_exception_hold_required");
      }
      const approval = firstApproval.data() as Approval;
      const payload = verifyExecution({
        packet,
        scope,
        approval,
        publicKey: input.publicKey,
        nowMillis: input.nowMillis(),
      });
      const expected = heldRecord({
        packet,
        scope,
        approval,
        generation: payload.generation,
        restrictionDigest: firstHold.get("restrictionDigest"),
        lockedVersion: firstHold.get("lockedVersion"),
      });
      const assertRecord = (snap: Stored) => {
        if (digest(snap.data()) !== digest(expected)) {
          return fail("delivery_exception_hold_changed");
        }
      };
      assertRecord(firstHold);
      let checkedAt = 0;
      const observe = async () => {
        const requestedAt = input.nowMillis();
        const [report, actual] = await Promise.all([
          input.readiness.inspect({operationId: scope.operationId}),
          input.drive.observeHeld(scope, payload.generation),
        ]);
        if (Date.parse(report.startedAt) < requestedAt) {
          return fail("delivery_exception_inventory_stale");
        }
        verifyExceptionReadiness(packet, report, {
          lockedVersion: expected.lockedVersion,
          nowMillis: input.nowMillis(),
        });
        if (
          actual.workbookId !== scope.workbookId ||
          actual.scopeDigest !== expected.scopeDigest ||
          actual.generation !== expected.generation ||
          actual.version !== expected.lockedVersion ||
          actual.restrictionDigest !== expected.restrictionDigest ||
          actual.readOnly !== true ||
          actual.ownerRestricted !== true
        ) {
          return fail("delivery_exception_native_hold_changed");
        }
        checkedAt = Date.parse(report.startedAt);
      };
      await observe();
      const audit: HistoricalExceptionReceipt = {
        protocol,
        packetDigest: reviewedPacketDigest,
        approvalDigest: expected.approvalDigest,
        generation: expected.generation,
        lockedVersion: expected.lockedVersion,
        restrictionDigest: expected.restrictionDigest,
        historicalCompleteness: "unknown",
      };
      let active = true;
      let rechecked = false;
      let used = false;
      try {
        const result = await action({
          historicalException: audit,
          async recheck(image) {
            if (
              !active ||
              image?.workbookDigest !== scope.projectionDigest ||
              image.workbookRevision !== expected.lockedVersion
            ) {
              return fail("delivery_exception_image_changed");
            }
            rechecked = false;
            await observe();
            rechecked = true;
          },
          async assertHeldInTransaction(tx) {
            if (!active || !rechecked) {
              return fail("delivery_exception_check_order");
            }
            const [current, decision] = await tx.getAll(book, auth);
            if (
              !sameVersion(current, firstHold) ||
              !sameVersion(decision, firstApproval) ||
              digest(decision.data()) !== expected.approvalDigest
            ) {
              return fail("delivery_exception_hold_changed");
            }
            assertRecord(current);
            const now = Math.max(
              input.nowMillis(),
              current.readTime.toMillis(),
              decision.readTime.toMillis(),
            );
            if (
              !Number.isSafeInteger(now) ||
              now < checkedAt ||
              now - checkedAt > maxEvidenceAge ||
              now + maxTransactionTime >= payload.expiresAtMillis
            ) {
              return fail("delivery_exception_window_expired");
            }
            used = true;
          },
        });
        if (!used) return fail("delivery_exception_check_order");
        return result;
      } finally {
        active = false;
      }
    },
  };
};
