import type {DocumentData, Firestore} from "@google-cloud/firestore";
import {createPublicKey, KeyObject, randomUUID, sign} from "node:crypto";
import {canonicalShiftPlanningJson, createShiftPlanningDigest as digest} from
  "./shift-planning-digest.js";
import {DEVELOP_HISTORICAL_WORKBOOK} from "./shift-planning-historical-risk.js";
import {coverageWorkbookControlManifest, coverageWorkbookFencePath,
  coverageWorkbookWriterInventory, verifyCoverageWorkbookObservation,
  verifyCoverageWorkbookScope} from "./shift-coverage-workbook-fence.js";
import type {CoverageWorkbookFenceObservation, CoverageWorkbookFenceScope} from
  "./shift-coverage-workbook-fence.js";

type Scope = CoverageWorkbookFenceScope;
type Proof = CoverageWorkbookFenceObservation;
type ReaderRequest = {scope: Scope; generation: string; challenge: string;
  requestedAtMillis: number};
type Settlement = "committed" | "abandoned";

export interface CoverageWorkbookControlProviders {
  // Independently load the sealed scope from the backend authorization and
  // current effect. The control issuer never trusts a supplied scope alone.
  approvedScope(scope: Pick<Scope, "operationId" | "actorId" | "recoveryId">):
    Promise<Scope>;
  // For every writer, read actual census, control and provider settlement
  // receipts under a durable exclusion already owned by this generation.
  // Unavailable evidence must reject. This port must not renew or restore
  // rights, extend the window, or establish exclusions via a Drive write.
  readRetainedWriter(request: ReaderRequest, writerId: string):
    Promise<Proof["controls"][number]>;
  readWorkbookImage(request: ReaderRequest):
    Promise<Pick<Proof, "workbookRevision" | "workbookDigest">>;
  readOwnerAgreement(request: ReaderRequest, manifestDigest: string):
    Promise<Pick<Proof, "ownerAgreement" | "ownerObservation">>;
  // The provider must apply & verify restoration conditional on this exact
  // generation. A delayed duplicate cannot restore a later generation.
  restoreGeneration(scope: Scope, generation: string): Promise<void>;
}

const stop = (): never => {
  throw new Error("coverage_workbook_controller_conflict");
};
const protocol = "coverage-workbook-exclusive-v1";
const heldStates = ["preparing", "held"];
const same = (data: DocumentData | undefined, scope: Scope,
  generation: string) => data?.protocol === protocol &&
  data.scopeDigest === digest(scope) && data.generation === generation;

/**
 * Private control issuer. Registering the exclusion and revoking it touch only
 * Firestore. Never reopen writers on an exception. If a result is ambiguous,
 * retry the same phase and generation. The per-scope tombstone prevents reusing
 * a released hold even after a different recovery owns the workbook.
 * @param {object} input Independent signer, provider clients, store and clock.
 * @return {object} Reserve, admit, observe and settle one workbook hold.
 */
export const createCoverageWorkbookFenceController = (input: {
  firestore: Firestore; privateKey: KeyObject;
  providers: CoverageWorkbookControlProviders; nowMillis(): number;
}) => {
  const {firestore: db, privateKey, providers} = input;
  if (privateKey.type !== "private" || privateKey.asymmetricKeyType !==
      "ed25519") return stop();
  const references = (scope: Scope) => {
    verifyCoverageWorkbookScope(scope);
    const project = Reflect.get(db, "projectId");
    const emulator = process.env.FIRESTORE_EMULATOR_HOST;
    const local = project === "demo-reguerta-hu084-coverage" &&
      process.env.GCLOUD_PROJECT === project && emulator === "127.0.0.1:8798";
    if (db.databaseId !== "(default)" || !(local ||
        (project === "reguerta-9f27f" && !emulator &&
          scope.workbookId === DEVELOP_HISTORICAL_WORKBOOK))) return stop();
    const hold = db.doc(coverageWorkbookFencePath(scope.workbookId));
    const ledger = hold.collection("generations").doc(digest(scope).slice(-64));
    return {hold, ledger};
  };
  const verifyApproval = async (scope: Scope) => {
    const original = await providers.approvedScope({operationId:
      scope.operationId, recoveryId: scope.recoveryId, actorId: scope.actorId});
    if (digest(original) !== digest(scope)) return stop();
  };
  const collect = async (scope: Scope, generation: string,
    challenge: string) => {
    const requestedAtMillis = input.nowMillis();
    const request = {scope, generation, challenge, requestedAtMillis};
    const [controls, image] = await Promise.all([
      Promise.all(coverageWorkbookWriterInventory.map(({writerId}) =>
        providers.readRetainedWriter(request, writerId))),
      providers.readWorkbookImage(request),
    ]);
    const scopeDigest = digest(scope);
    const manifest = coverageWorkbookControlManifest(scopeDigest, generation,
      controls);
    const owner = await providers.readOwnerAgreement(request, manifest);
    const proof: Proof = {protocol, scopeDigest, generation, challenge,
      observedAtMillis: input.nowMillis(),
      workbookRevision: image.workbookRevision,
      workbookDigest: image.workbookDigest, controls,
      ownerAgreement: owner.ownerAgreement,
      ownerObservation: owner.ownerObservation};
    // Detach provider results before signature. The consumer uses the very
    // same validation and then serializes release against its inbox commit.
    const observation: Proof = JSON.parse(canonicalShiftPlanningJson(proof));
    const {record} = verifyCoverageWorkbookObservation(scope, observation,
      challenge, requestedAtMillis, input.nowMillis());
    return {record, observation};
  };
  const reserve = async (scope: Scope) => {
    scope = Object.freeze({...scope});
    const {hold, ledger} = references(scope);
    await verifyApproval(scope);
    const generation = randomUUID();
    return db.runTransaction(async (tx) => {
      const [book, prior] = await tx.getAll(hold, ledger);
      if (prior.exists) {
        const existing = prior.get("generation");
        if (typeof existing !== "string" || !same(prior.data(), scope,
          existing) || !same(book.data(), scope, existing) ||
          !heldStates.includes(book.get("state")) ||
          prior.get("state") !== book.get("state")) return stop();
        return existing;
      }
      if (book.exists && book.get("state") !== "released") return stop();
      const entry = {protocol, scopeDigest: digest(scope), generation,
        state: "preparing"};
      tx.set(hold, entry);
      tx.create(ledger, entry);
      return generation;
    });
  };
  const admit = async (scope: Scope, generation: string) => {
    scope = Object.freeze({...scope});
    const {hold, ledger} = references(scope);
    await verifyApproval(scope);
    const {record} = await collect(scope, generation, randomUUID());
    return db.runTransaction(async (tx) => {
      const [book, prior] = await tx.getAll(hold, ledger);
      if (!same(book.data(), scope, generation) ||
          !same(prior.data(), scope, generation) ||
          prior.get("state") !== book.get("state")) return stop();
      if (book.get("state") === "held") {
        if (digest(book.data()) !== digest(record)) return stop();
        return;
      }
      if (book.get("state") !== "preparing") return stop();
      tx.set(hold, record);
      tx.set(ledger, record);
    });
  };
  const observe = async (scope: Scope, challenge: string) => {
    scope = Object.freeze({...scope});
    const {hold, ledger} = references(scope);
    if (!/^[a-f0-9-]{36}$/.test(challenge)) return stop();
    const initial = await hold.get();
    const generation = initial.get("generation");
    if (typeof generation !== "string" || !same(initial.data(), scope,
      generation) || initial.get("state") !== "held") return stop();
    await verifyApproval(scope);
    const {record, observation} = await collect(scope, generation, challenge);
    await db.runTransaction(async (tx) => {
      const [book, prior] = await tx.getAll(hold, ledger);
      if (!initial.updateTime ||
          !book.updateTime?.isEqual(initial.updateTime) ||
          digest(book.data()) !== digest(record) ||
          digest(prior.data()) !== digest(record)) return stop();
    }, {readOnly: true});
    return {observation, signature: sign(null,
      Buffer.from(canonicalShiftPlanningJson(observation)), privateKey)
      .toString("base64")};
  };
  const settle = async (scope: Scope, generation: string,
    decision: "afterCommit" | "abandon") => {
    scope = Object.freeze({...scope});
    const {hold, ledger} = references(scope);
    if (decision !== "afterCommit" && decision !== "abandon") return stop();
    const result = db.doc("develop/plus-collections/shiftCoverageEffects/" +
      scope.operationId + "/workbookReconciliations/" + scope.recoveryId);
    // This is the same book document read inside the inbox transaction. A
    // competing commit either wins before revocation, or can no longer admit.
    const disposition = await db.runTransaction(async (tx) => {
      const [book, prior, journal] = await tx.getAll(hold, ledger, result);
      if (!same(prior.data(), scope, generation)) return stop();
      const outcome: Settlement = journal.exists ? "committed" : "abandoned";
      if ((journal.exists && (journal.get("bindingDigest") !== digest(scope) ||
          journal.get("evidenceDigest") !== scope.evidenceDigest ||
          journal.get("actorId") !== scope.actorId ||
          journal.get("operationId") !== scope.operationId ||
          journal.get("recoveryId") !== scope.recoveryId)) ||
          (!journal.exists && decision === "afterCommit")) return stop();
      if (prior.get("state") === "released") {
        if (prior.get("outcome") !== outcome) return stop();
        return {outcome, restored: true};
      }
      if (!same(book.data(), scope, generation) ||
          prior.get("state") !== book.get("state")) return stop();
      if (book.get("state") === "revoked") {
        if (book.get("outcome") !== outcome) return stop();
      } else {
        if (!heldStates.includes(book.get("state"))) return stop();
        for (const ref of [hold, ledger]) {
          tx.update(ref, {state: "revoked", outcome});
        }
      }
      return {outcome, restored: false};
    });
    if (disposition.restored) return disposition.outcome;
    // There is no path to this call from a thrown/unknown revocation commit.
    // If the provider ACK is lost, retrying the same generation is safe.
    await providers.restoreGeneration(scope, generation);
    await db.runTransaction(async (tx) => {
      const [book, prior] = await tx.getAll(hold, ledger);
      if (!same(prior.data(), scope, generation) ||
          prior.get("outcome") !== disposition.outcome) return stop();
      if (prior.get("state") === "released") return;
      if (!same(book.data(), scope, generation) ||
          book.get("state") !== "revoked" || prior.get("state") !== "revoked" ||
          book.get("outcome") !== disposition.outcome) return stop();
      for (const ref of [hold, ledger]) tx.update(ref, {state: "released"});
    });
    return disposition.outcome;
  };
  return {reserve, admit, observe, settle, publicKey:
    createPublicKey(privateKey)};
};
