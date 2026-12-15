import type {DocumentSnapshot, Firestore, Timestamp, Transaction} from
  "@google-cloud/firestore";
import {KeyObject, randomUUID, verify} from "node:crypto";
import {canonicalShiftPlanningJson, createShiftPlanningDigest as digest} from
  "./shift-planning-digest.js";
import type {ShiftPlanningWriterControlEvidence} from
  "./shift-planning-intake-barrier.js";
import {assertShiftPlanningOwnerMaintenanceWindow,
  parseShiftPlanningOwnerMaintenanceAgreement} from
  "./shift-planning-owner-maintenance.js";
import type {ShiftPlanningOwnerMaintenanceAgreement,
  ShiftPlanningOwnerMaintenanceObservation} from
  "./shift-planning-owner-maintenance.js";
import {SHIFT_PLANNING_OWNER_AGREEMENT_WRITERS,
  SHIFT_PLANNING_OWNER_AGREEMENT_OWNER_WRITER_ID} from
  "./shift-planning-writer-inventory.js";

import type {HistoricalExceptionReceipt} from
  "./shift-coverage-delivery-historical-exception.js";

export type CoverageWorkbookFenceScope = {
  environment: "develop"; workbookId: string; operationId: string;
  recoveryId: string; actorId: string; caseId: string; caseRevision: number;
  effectsDigest: string; submissionDigest: string; sourceDigest: string;
  projectionDigest: string; requestDigest: string; evidenceDigest: string;
  stateRevision: number; writeEpoch: number; authorityDigest: string;
};

export interface HeldCoverageWorkbookFence {
  historicalException?: HistoricalExceptionReceipt;
  recheck(image: {workbookRevision: string; workbookDigest: string}):
    Promise<void>;
  assertHeldInTransaction(transaction: Transaction): Promise<void>;
}

export interface CoverageWorkbookFence {
  withFence<T>(scope: CoverageWorkbookFenceScope,
    action: (held: HeldCoverageWorkbookFence) => Promise<T>): Promise<T>;
}

// The human owner is the one cooperative exception. Automated use of their
// credentials is covered by the OAuth/SA, Apps Script and privilege controls.
export const coverageWorkbookWriterInventory = Object.freeze(
  SHIFT_PLANNING_OWNER_AGREEMENT_WRITERS.filter((w) =>
    w.writerId !== SHIFT_PLANNING_OWNER_AGREEMENT_OWNER_WRITER_ID &&
    (w.targets.includes("workbook.shifts") ||
     w.writerId === "iam-firestore-admin-and-server-writers"))
    .map(({writerId, requiredState}) =>
      Object.freeze({writerId, requiredState}))
    .sort((a, b) => a.writerId.localeCompare(b.writerId, "en")),
);

type Control = Pick<ShiftPlanningWriterControlEvidence,
  "writerId" | "state" | "controlRevision" | "controlDigest" |
  "initialReadBackRevision" | "initialReadBackDigest" |
  "finalReadBackRevision" | "finalReadBackDigest" | "closedAtMillis" |
  "initialReadBackAtMillis" | "finalReadBackAtMillis" |
  "pendingWorkCount" | "inFlightWorkCount"> & {
    // Auditable receipts from the live principal/runtime census and the drain
    // of already-authorized remote requests, including unknown SDK outcomes.
    census: Array<{source: string; revision: string; resourceSetDigest: string;
      unresolved: number}>;
    drain: {admittedWritesDigest: string; settledWritesDigest: string;
      providerReceiptsDigest: string; unresolved: number};
  };

// The controller reads paginated inventories for the workbook and the
// principals capable of restoring writers. IAM is scoped to changing the hold
// or its credentials. Other Firebase writers do not enter this control.
export const coverageWorkbookCensusSources = (writerId: string) => {
  switch (writerId) {
  case "iam-firestore-admin-and-server-writers":
    return ["effective-iam-and-impersonation", "hold-record-writers"];
  case "workbook-human-and-offline-editors":
    return ["drive-effective-editors-and-groups", "pending-offline-editors"];
  case "workbook-apps-script-and-addons":
    return ["script-deployments-and-triggers", "installed-addons"];
  case "workbook-api-oauth-and-service-accounts":
    return ["drive-effective-oauth-clients", "service-accounts-and-workloads"];
  case "workbook-shared-drive-and-admin-authority":
    return ["drive-inheritance-and-admins", "sharing-and-regrant-authority"];
  case "https-export-shifts-to-google-sheets":
  case "worker-shift-coverage-effects":
  case "trigger-on-shift-planning-request-created":
  case "trigger-on-shift-written":
  case "trigger-on-delivery-calendar-override-written":
    return ["deployed-functions-run-jobs-and-revisions",
      "ingress-eventarc-and-queued-deliveries"];
  default: return rejectFence();
  }
};

export type CoverageWorkbookFenceObservation = {
  protocol: "coverage-workbook-exclusive-v1"; challenge: string;
  scopeDigest: string; generation: string; observedAtMillis: number;
  workbookRevision: string; workbookDigest: string; controls: Control[];
  ownerAgreement: ShiftPlanningOwnerMaintenanceAgreement;
  ownerObservation: ShiftPlanningOwnerMaintenanceObservation;
};

export const coverageWorkbookFencePath = (book: string) =>
  "develop/plus-collections/shiftPlanningState/coverageWorkbookFences/" +
  "workbooks/" + digest(book).slice(-64);

export const coverageWorkbookControlManifest = (scopeDigest: string,
  generation: string, controls: readonly Control[]) => digest({
  protocol: "coverage-workbook-exclusive-v1", scopeDigest, generation,
  writers: controls.map(({writerId, controlRevision, controlDigest,
    census, drain}) => ({writerId, controlRevision, controlDigest,
    census, drain})).sort((a, b) =>
    a.writerId.localeCompare(b.writerId, "en")),
});

const rejectFence = (): never => {
  throw new Error("coverage_workbook_fence_unverified");
};
// Owner agreements use the planning digest namespace. Keep the Sheets digest
// intact inside a canonical planning envelope, bound to the concrete book.
export const coverageWorkbookOwnerSourceDigest = (workbookId: string,
  projectionDigest: string) => digest({workbookId, projectionDigest});
const isSheetsDigest = (v: unknown) => typeof v === "string" &&
  /^shift-sheets:v1:sha256:[a-f0-9]{64}$/.test(v);
const isDigest = (v: unknown) => typeof v === "string" &&
  /^shift-planning:v1:sha256:[a-f0-9]{64}$/.test(v);
const freshMillis = 60_000;
// https://firebase.google.com/docs/firestore/quotas#limits
// A server read time is after transaction start. Reserve its full hard lifetime
// so the commit cannot cross the owner's deadline, even with a delayed ACK.
const transactionLifetimeMillis = 270_000;

const readFence = (snap: DocumentSnapshot) => {
  if (!snap.exists || !snap.updateTime || !snap.readTime) return rejectFence();
  return {record: snap.data(), version: snap.updateTime,
    serverAt: snap.readTime.toMillis()};
};

const verifyControls = (proof: CoverageWorkbookFenceObservation,
  requestedAt: number, now: number) => {
  if (!Array.isArray(proof.controls) ||
      proof.controls.length !== coverageWorkbookWriterInventory.length ||
      !Number.isSafeInteger(requestedAt) || !Number.isSafeInteger(now) ||
      !Number.isSafeInteger(proof.observedAtMillis) ||
      proof.observedAtMillis < requestedAt ||
      proof.observedAtMillis > now || now - requestedAt > freshMillis) {
    return rejectFence();
  }
  for (const {writerId, requiredState} of coverageWorkbookWriterInventory) {
    const c = proof.controls.find((item) => item.writerId === writerId);
    if (!c || c.state !== requiredState || !c.controlRevision?.trim() ||
        !isDigest(c.controlDigest) || c.pendingWorkCount !== 0 ||
        c.inFlightWorkCount !== 0 ||
        c.initialReadBackRevision !== c.controlRevision ||
        c.finalReadBackRevision !== c.controlRevision ||
        c.initialReadBackDigest !== c.controlDigest ||
        c.finalReadBackDigest !== c.controlDigest ||
        !Number.isSafeInteger(c.closedAtMillis) || c.closedAtMillis < 0 ||
        !Number.isSafeInteger(c.initialReadBackAtMillis) ||
        !Number.isSafeInteger(c.finalReadBackAtMillis) ||
        c.closedAtMillis > c.initialReadBackAtMillis ||
        c.initialReadBackAtMillis >= c.finalReadBackAtMillis ||
        c.finalReadBackAtMillis < requestedAt ||
        c.finalReadBackAtMillis > proof.observedAtMillis) return rejectFence();
    const sources = coverageWorkbookCensusSources(writerId);
    if (!Array.isArray(c.census) || sources.length !== c.census.length ||
        !sources.every((key) => c.census.some((item) => item.source === key &&
          item.revision?.trim() && isDigest(item.resourceSetDigest) &&
          item.unresolved === 0)) ||
        !c.drain || !isDigest(c.drain.admittedWritesDigest) ||
        c.drain.settledWritesDigest !== c.drain.admittedWritesDigest ||
        !isDigest(c.drain.providerReceiptsDigest) || c.drain.unresolved !== 0) {
      return rejectFence();
    }
  }
};

export const verifyCoverageWorkbookScope = (
  bound: CoverageWorkbookFenceScope,
) => {
  if (bound.environment !== "develop" ||
      ![bound.workbookId, bound.operationId, bound.recoveryId, bound.actorId,
        bound.caseId].every((id) => typeof id === "string" &&
        id.trim() === id && id.length > 0 && !id.includes("/")) ||
      ![bound.caseRevision, bound.stateRevision, bound.writeEpoch]
        .every((n) => Number.isSafeInteger(n) && n >= 0) ||
      ![bound.effectsDigest, bound.submissionDigest, bound.sourceDigest,
        bound.evidenceDigest, bound.authorityDigest].every(isDigest) ||
      ![bound.projectionDigest, bound.requestDigest].every(isSheetsDigest)) {
    return rejectFence();
  }
};

export const verifyCoverageWorkbookObservation = (
  bound: CoverageWorkbookFenceScope, proof: CoverageWorkbookFenceObservation,
  challenge: string, requestedAt: number, now: number,
) => {
  verifyCoverageWorkbookScope(bound);
  const scopeDigest = digest(bound);
  if (proof.protocol !== "coverage-workbook-exclusive-v1" ||
      proof.scopeDigest !== scopeDigest || proof.challenge !== challenge ||
      !proof.generation?.trim() || !/^\d+$/.test(proof.workbookRevision) ||
      proof.workbookDigest !== bound.projectionDigest ||
      !isSheetsDigest(proof.workbookDigest)) {
    return rejectFence();
  }
  verifyControls(proof, requestedAt, now);
  const manifest = coverageWorkbookControlManifest(scopeDigest,
    proof.generation, proof.controls);
  const agreement = parseShiftPlanningOwnerMaintenanceAgreement(
    proof.ownerAgreement);
  const intent = agreement.payload.intent;
  const ownerSource = coverageWorkbookOwnerSourceDigest(
    bound.workbookId, proof.workbookDigest);
  if (intent.affectedScopeDigest !== scopeDigest ||
      intent.expectedWriteEpoch !== bound.writeEpoch ||
      digest({schemaVersion: 1, stateRevision: bound.stateRevision,
        writeEpoch: bound.writeEpoch,
        activeRevision: intent.expectedActiveRevision,
        activeDigest: intent.expectedActiveDigest}) !==
          bound.authorityDigest ||
      intent.permissionControl !== null || intent.operations.length !== 1 ||
      intent.sourceRevision !== proof.workbookRevision ||
      intent.sourceDigest !== ownerSource ||
      proof.ownerObservation.observedAtMillis < requestedAt) {
    return rejectFence();
  }
  assertShiftPlanningOwnerMaintenanceWindow({agreement,
    observation: proof.ownerObservation, environment: "develop",
    operationId: bound.recoveryId, operationKind: "maintenance-entry",
    operationManifestDigest: manifest, workbookFileId: bound.workbookId,
    sourceRevision: proof.workbookRevision,
    sourceDigest: ownerSource,
    nowMillis: now, maximumEvidenceAgeMillis: freshMillis,
    requireFreshWindow: true});
  return {ownerExpiresAt: intent.endsAtMillis, record: {
    protocol: proof.protocol, state: "held" as const,
    scopeDigest, generation: proof.generation, manifestDigest: manifest,
    ownerAgreementDigest: agreement.digest}};
};

/**
 * The separately provisioned controller owns the record and the durable
 * writer exclusions. It must invalidate the record before enabling ANY
 * technical writer, retain controls on loss of contact, and verify fresh
 * provider evidence before signing each challenge. In particular it must fence
 * regrant paths, owner automation and settle all prior writes. The owner may
 * retain personal edit capability under ADR-0021 only for the signed window.
 * Arbitrary HTTP input or an operator signing their own assertions cannot
 * provide this authority. This adapter never acquires or releases Drive access.
 * @param {object} input Pinned controller trust, Firestore and clock.
 * @return {CoverageWorkbookFence} Verifier for an already-held workbook.
 */
export const createCoverageWorkbookFence = (input: {
  firestore: Firestore;
  controllerPublicKey: KeyObject;
  observe(scope: CoverageWorkbookFenceScope, challenge: string):
    Promise<{observation: CoverageWorkbookFenceObservation; signature: string}>;
  nowMillis(): number;
}): CoverageWorkbookFence => {
  const key = input.controllerPublicKey;
  if (key.type !== "public" || key.asymmetricKeyType !== "ed25519") {
    return rejectFence();
  }
  return {async withFence(scope, action) {
    const bound = Object.freeze({...scope});
    verifyCoverageWorkbookScope(bound);
    const ref = input.firestore.doc(
      coverageWorkbookFencePath(bound.workbookId));
    let version: Timestamp | undefined;
    let recordDigest: string | undefined;
    let ownerDeadline = 0;
    let checkedAt = 0;
    let rechecked = false;
    let used = false;
    let active = true;
    const observe = async (image?: {
      workbookRevision: string; workbookDigest: string;
    }) => {
      if (!active) return rejectFence();
      const requestedAt = input.nowMillis();
      const challenge = randomUUID();
      const signed = await input.observe(bound, challenge);
      const bytes = canonicalShiftPlanningJson(signed.observation);
      const proof: CoverageWorkbookFenceObservation = JSON.parse(bytes);
      if (!verify(null, Buffer.from(bytes),
        key, Buffer.from(signed.signature, "base64")) ||
          (image && (image.workbookRevision !== proof.workbookRevision ||
            image.workbookDigest !== proof.workbookDigest))) {
        return rejectFence();
      }
      const {record, ownerExpiresAt} = verifyCoverageWorkbookObservation(
        bound, proof, challenge, requestedAt, input.nowMillis());
      const snapshot = readFence(await ref.get());
      const required = digest(record);
      if (digest(snapshot.record) !== required ||
          (version && !snapshot.version.isEqual(version)) ||
          (recordDigest && recordDigest !== required)) return rejectFence();
      version = snapshot.version;
      recordDigest = required;
      ownerDeadline = ownerExpiresAt;
      checkedAt = proof.observedAtMillis;
    };
    await observe();
    try {
      const result = await action({
        async recheck(image) {
          rechecked = false;
          if (!image) return rejectFence();
          await observe(image);
          rechecked = true;
        },
        async assertHeldInTransaction(tx) {
          if (!active || !rechecked || !version) return rejectFence();
          const latest = readFence(await tx.get(ref));
          const now = Math.max(input.nowMillis(), latest.serverAt);
          if (!Number.isSafeInteger(now) || !latest.version.isEqual(version) ||
              digest(latest.record) !== recordDigest ||
              Math.abs(now - checkedAt) > freshMillis ||
              now + transactionLifetimeMillis >= ownerDeadline) {
            return rejectFence();
          }
          used = true;
        },
      });
      if (!used) return rejectFence();
      return result;
    } finally {
      active = false;
    }
  }};
};
