"use strict";

const assert = require("node:assert/strict");
const { randomUUID } = require("node:crypto");
const {
  createShiftPlanningDigest: digest,
} = require("../lib/shift-planning-digest.js");
const {
  coverageWorkbookFencePath,
} = require("../lib/shift-coverage-workbook-fence.js");
const {
  protocol,
  assertPacket,
  verifyExecution,
  heldRecord,
  verifyExceptionReadiness,
} = require("./develop-delivery-historical-exception.cjs");
const {
  runDevelopCoverageAcceptanceOperator,
} = require("../lib/shift-coverage-acceptance-operator.js");
const {
  createDevelopCoverageUnlockRevision,
} = require("./develop-coverage-unlock-revision.cjs");

function same(left, right) {
  assert.equal(digest(left), digest(right), "delivery_exception_state_changed");
}

// The session supplies the real, authenticated app and owner clients. The
// recovery command never accepts a workbook ID, notice list or free-form patch.
function createDeliveryExceptionRun({
  operator,
  packet,
  publicKey,
  readiness,
  makeDrive,
  readBearerAuthorization,
  nowMillis = Date.now,
}) {
  assertPacket(packet);
  const db = operator.firestore;
  const local =
    db.projectId === "demo-reguerta-hu084-coverage" &&
    process.env.GCLOUD_PROJECT === db.projectId &&
    process.env.FIRESTORE_EMULATOR_HOST === "127.0.0.1:8798";
  assert.equal(db.databaseId, "(default)");
  assert.ok(
    local ||
      (db.projectId === packet.projectId &&
        !process.env.FIRESTORE_EMULATOR_HOST &&
        !process.env.FIREBASE_AUTH_EMULATOR_HOST &&
        !process.env.FIRESTORE_HOST &&
        !process.env.DATASTORE_EMULATOR_HOST),
  );
  const effect = db.doc(
    "develop/plus-collections/shiftCoverageEffects/" + packet.operationId,
  );
  const hold = db.doc(coverageWorkbookFencePath(packet.workbookId));
  const approvalRef = effect
    .collection("workbookExceptionExecutions")
    .doc(packet.recoveryId);
  const admissionRef = effect
    .collection("workbookReconciliationAuthorizations")
    .doc(packet.recoveryId);
  const journalRef = effect
    .collection("workbookReconciliations")
    .doc(packet.recoveryId);
  const packetDigest = digest(packet);
  const ledgerFor = (scopeDigest) => {
    assert.match(scopeDigest, /^shift-planning:v1:sha256:[a-f0-9]{64}$/);
    return hold.collection("generations").doc(scopeDigest.slice(-64));
  };
  const command = {
    operationId: packet.operationId,
    recoveryId: packet.recoveryId,
  };
  const base = (scope, generation) => ({
    protocol,
    scopeDigest: digest(scope),
    packetDigest,
    generation,
  });
  const alreadyHeld = (v) =>
    heldRecord({
      packet,
      scope: v.scope,
      generation: v.generation,
      approval: v.approval,
      lockedVersion: v.held.version,
      restrictionDigest: v.held.restrictionDigest,
    });
  const matches = (v, doc) => {
    assert.equal(doc?.protocol, protocol);
    for (const [key, value] of Object.entries(base(v.scope, v.generation)))
      assert.equal(doc[key], value);
    const expected =
      v.stage === "held"
        ? alreadyHeld(v)
        : {
            ...base(v.scope, v.generation),
            state: ["revoked", "unlocked"].includes(v.stage)
              ? "revoked"
              : v.stage === "released"
                ? "released"
                : "preparing",
          };
    same(doc, expected);
  };
  function verify(v, live) {
    verifyExecution({
      packet,
      scope: v.scope,
      approval: v.approval,
      publicKey,
      nowMillis: live ? nowMillis() : v.approval.payload.issuedAtMillis,
    });
    assert.equal(v.generation, v.approval.payload.generation);
  }
  async function status() {
    return db.runTransaction(
      async (tx) => {
        const a = await tx.get(approvalRef);
        if (!a.exists) return null;
        const stored = a.data(),
          ref = ledgerFor(stored.payload.scopeDigest),
          snap = await tx.get(ref);
        const v = snap.data();
        assert.ok(v && v.packetDigest === packetDigest);
        same(stored, v.approval);
        verify(v, false);
        if (v.stage !== "released") matches(v, (await tx.get(hold)).data());
        return v;
      },
      { readOnly: true },
    );
  }
  const prepare = async () =>
    runDevelopCoverageAcceptanceOperator(
      operator,
      await readBearerAuthorization(),
      { ...command, mode: "prepare" },
    );
  const requireGeneration = async (tx, input) => {
    const key = digest(input.scope);
    const [h, l] = await tx.getAll(hold, ledgerFor(key));
    const v = l.data();
    assert.ok(v && v.stage === "unlocked" && v.generation === input.generation);
    matches(v, h.data());
    same(v.scope, input.scope);
    same(v.baseline, input.baseline);
    assert.equal(v.outcome, input.outcome);
    assert.equal(v.held?.version ?? null, input.heldRevision);
    assert.equal(v.unlockedVersion, input.unlockedRevision);
  };
  const config =
    require("../lib/shift-sheets-config.js").readShiftSheetsWorkerConfig(
      "develop",
      operator.settings,
    );
  const finishVersion = createDevelopCoverageUnlockRevision({
    firestore: db,
    sheets: operator.sheets,
    files: operator.files,
    config,
    requireGeneration,
  });
  async function begin(approval) {
    const prior = await status();
    if (prior) {
      same(prior.approval, approval);
      return prior;
    }
    const initial = await prepare();
    const { scope } = initial,
      generation = approval.payload.generation;
    const v = {
      ...base(scope, generation),
      scope,
      approval,
      stage: "reserved",
    };
    verify(v, true);
    const drive = makeDrive(scope, generation);
    const [preimage, baseline, report] = await Promise.all([
      drive.inspect(),
      finishVersion.capture(scope),
      readiness.inspect(command),
    ]);
    verifyExceptionReadiness(packet, report, { nowMillis: nowMillis() });
    assert.equal(baseline.workbookRevision, "317");
    assert.equal(preimage.version, "317");
    assert.equal(initial.authorizationPath, admissionRef.path);
    // Bind the reservation to the same file image that bracketed the parallel reads.
    // The restriction adapter submits the observed ETag with the actual change.
    same(await drive.inspect(), preimage);
    const ready = { ...v, preimage, baseline };
    await db.runTransaction(async (tx) => {
      const ledger = ledgerFor(digest(scope));
      const [h, l, a, b, j] = await tx.getAll(
        hold,
        ledger,
        approvalRef,
        admissionRef,
        journalRef,
      );
      verify(v, true);
      if (a.exists) {
        same(a.data(), approval);
        assert.ok(
          l.exists &&
            l.get("generation") === generation &&
            l.get("packetDigest") === packetDigest,
        );
        return;
      }
      assert.ok(
        !l.exists &&
          !b.exists &&
          !j.exists &&
          (!h.exists || h.get("state") === "released"),
        "delivery_exception_other_hold_or_execution",
      );
      tx.set(hold, { ...base(scope, generation), state: "preparing" });
      tx.create(ledger, ready);
      tx.create(approvalRef, approval);
      tx.create(admissionRef, initial.authorization);
    });
    return status();
  }
  // Advances only the persisted generation. A competing commit, cancellation
  // or release wins at most once. Every transition also verifies the same
  // shared Firestore document read by the transaction that creates the inboxes.
  async function transition(v, from, patch, nextHold, journalCheck) {
    const ledger = ledgerFor(digest(v.scope));
    await db.runTransaction(async (tx) => {
      const [h, l, j] = await tx.getAll(hold, ledger, journalRef);
      const fresh = l.data();
      assert.ok(
        fresh &&
          fresh.generation === v.generation &&
          fresh.packetDigest === packetDigest,
      );
      same(fresh.scope, v.scope);
      same(fresh.approval, v.approval);
      if (!from.includes(fresh.stage)) return;
      matches(fresh, h.data());
      const additional = journalCheck ? journalCheck(j, fresh) : {};
      tx.update(ledger, { ...patch, ...additional });
      tx.set(hold, nextHold);
    });
    return status();
  }
  async function acquire(v, { recoverOnly = false } = {}) {
    const drive = makeDrive(v.scope, v.generation);
    const claim = randomUUID();
    if (v.stage === "reserved") {
      assert.ok(!recoverOnly);
      verify(v, true);
      v = await transition(
        v,
        ["reserved"],
        { stage: "acquiring", acquisitionClaim: claim },
        { ...base(v.scope, v.generation), state: "preparing" },
      );
    }
    if (v.stage !== "acquiring") return v;
    let held;
    if (recoverOnly || v.acquisitionClaim !== claim) {
      // A previous process may already have submitted the PATCH. Only recover a positive receipt.
      held = await drive.observeHeld(v.scope, v.generation);
      assert.equal(
        BigInt(held.version),
        BigInt(v.preimage.version) + 1n,
        "drive_acquisition_unconfirmed",
      );
    } else {
      verify(v, true);
      held = await drive.acquire(v.preimage);
    }
    const next = { ...v, held };
    return transition(
      v,
      ["acquiring"],
      { stage: "held", held },
      alreadyHeld(next),
    );
  }
  function outcome(snapshot, v) {
    if (!snapshot.exists) return "abandoned";
    const proof = snapshot.get("historicalException");
    assert.equal(snapshot.get("bindingDigest"), digest(v.scope));
    assert.equal(snapshot.get("evidenceDigest"), v.scope.evidenceDigest);
    assert.equal(snapshot.get("workbookRevision"), v.held?.version);
    assert.equal(proof?.packetDigest, packetDigest);
    assert.equal(proof?.generation, v.generation);
    assert.equal(proof?.restrictionDigest, v.held?.restrictionDigest);
    assert.equal(proof?.approvalDigest, digest(v.approval));
    assert.equal(proof?.historicalCompleteness, "unknown");
    return "committed";
  }
  async function settle(decision) {
    assert.ok(decision === "afterCommit" || decision === "abandon");
    let v = await status();
    assert.ok(v);
    if (v.stage === "acquiring") v = await acquire(v, { recoverOnly: true });
    if (v.stage === "held" || v.stage === "reserved") {
      v = await transition(
        v,
        [v.stage],
        { stage: "revoked" },
        { ...base(v.scope, v.generation), state: "revoked" },
        (j, current) => {
          const result = outcome(j, current);
          assert.ok(
            decision === "abandon" || result === "committed",
            "delivery_exception_no_commit_receipt",
          );
          return { outcome: result };
        },
      );
    }
    if (v.stage === "revoked") {
      const drive = makeDrive(v.scope, v.generation);
      const unlocked = v.held
        ? await drive.release(v.held)
        : await drive.inspect();
      if (!v.held) assert.equal(unlocked.version, v.preimage.version);
      v = await transition(
        v,
        ["revoked"],
        { stage: "unlocked", unlockedVersion: unlocked.version },
        { ...base(v.scope, v.generation), state: "revoked" },
      );
    }
    if (v.stage === "unlocked") {
      await finishVersion.finalize({
        scope: v.scope,
        generation: v.generation,
        baseline: v.baseline,
        heldRevision: v.held?.version ?? null,
        unlockedRevision: v.unlockedVersion,
        outcome: v.outcome,
      });
      v = await transition(
        v,
        ["unlocked"],
        { stage: "released" },
        { ...base(v.scope, v.generation), state: "released" },
      );
    }
    assert.equal(v.stage, "released");
    return { outcome: v.outcome, version: v.unlockedVersion, stage: v.stage };
  }
  async function execute(approval) {
    let v = await begin(approval);
    if (v.stage === "reserved" || v.stage === "acquiring") v = await acquire(v);
    if (v.stage === "held") {
      try {
        verify(v, true);
        const drive = makeDrive(v.scope, v.generation);
        await runDevelopCoverageAcceptanceOperator(
          {
            ...operator,
            historicalException: { packet, publicKey, readiness, drive },
          },
          await readBearerAuthorization(),
          { ...command, mode: "reconcile" },
        );
      } catch (error) {
        // The transaction may have reached Firestore before the response was
        // lost. Revocation reads its journal in the same transaction.
        const terminal = await settle("abandon");
        if (terminal.outcome === "committed") return terminal;
        throw error;
      }
    }
    return settle("afterCommit");
  }
  return { prepare, status, execute, settle };
}

module.exports = { createDeliveryExceptionRun };
