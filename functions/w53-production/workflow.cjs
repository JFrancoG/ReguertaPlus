"use strict";
const {Timestamp, FieldValue} = require("@google-cloud/firestore");
const {start, fingerprint, project} = require("../w53-develop/audit.cjs");
const {reconcile} = require("../w53-develop/close.cjs");
const {validateWithEvidence} = require("../w53-watch/validate.cjs");
const {readSnapshot} = require("./preview.cjs");
const {reviewed, inventory, verifyProfiles, projectSwap, check} = require("./rotation.cjs");

const path = "production/w53Audit2026";
const receipt = path + "/rotations/2027-W01";
const slots = {close: [15], verify: [20], recover: [25, 35, 45], rotate: [22, 30, 40, 50], confirm: [55]};
const minute = 60000;

function validSlot(kind, event, now) {
  const slot = Math.floor((Date.parse(event.scheduleTime) - start) / minute);
  const elapsed = (now - start) / minute;
  return slots[kind].includes(slot) && elapsed >= slot && elapsed < Math.min(slot + 5, 60);
}

function validateHistory({stats: s}) {
  check(
    s.validated === "OK" &&
      s.recognized === 36 &&
      s.weeks[1] === 3 &&
      s.weeks[2] === 33 &&
      s.affectedOrders === 20 &&
      s.missingIds === 13 &&
      s.convertedMissing === 4 &&
      s.matched === 286 &&
      s.converted === 30 &&
      s.variants === 51 &&
      s.canonical === 48 &&
      !s.unresolved,
    "HISTORY",
  );
}

async function capture(db, expected, allowed) {
  const ref = db.doc(path);
  if ((await ref.get()).exists) return false;
  const readTime = Timestamp.fromMillis(start);
  const candidate = await db.runTransaction(
    async (tx) => {
      const snapshot = await readSnapshot(tx, db, readTime, true);
      validateHistory(snapshot);
      const maps = await inventory(tx, db);
      const {before, after} = projectSwap(maps, expected);
      return {
        ...snapshot.saved,
        archive: snapshot.guard,
        before,
        after,
        parity: fingerprint(snapshot.data.users),
      };
    },
    {readOnly: true, readTime},
  );
  check(allowed(), "EXPIRED");
  try {
    await ref.create(candidate);
  } catch (e) {
    // A concurrent capture or a lost acknowledgement must refer to the same cutoff.
    if (![4, 6, 14].includes(e.code)) throw e;
  }
  const actual = await ref.get();
  check(require("node:util").isDeepStrictEqual(candidate, actual.data()), "CAPTURE_CONFLICT");
  return true;
}

async function run(db, kind, event, clock = Date.now, expected = reviewed) {
  // Test pins are accepted only by the loopback adapter.
  const local =
    db.projectId === "demo-reguerta-w53" && process.env.FIRESTORE_EMULATOR_HOST === "127.0.0.1:18453";
  check(
    local ||
      (db.projectId === project &&
        db.databaseId === "(default)" &&
        expected === reviewed &&
        clock === Date.now &&
        !process.env.FIRESTORE_EMULATOR_HOST),
    "PROJECT",
  );
  const allowed = () => validSlot(kind, event, clock());
  if (!allowed()) return "outside-window";
  const created = ["close", "recover"].includes(kind) && (await capture(db, expected, allowed));
  return db.runTransaction(
    async (tx) => {
      const ref = await tx.get(db.doc(path));
      const prior = await tx.get(db.doc(receipt));
      if (!ref.exists) {
        check(!prior.exists, "MISSING_BASELINE");
        return "missing";
      }
      const saved = ref.data();
      const snapshot = await readSnapshot(tx, db, undefined, true);
      validateHistory(snapshot);
      check(saved.archive === snapshot.guard && saved.before === expected, "BASELINE_DRIFT");
      check(validateWithEvidence(ref, snapshot.evidence) === "OK", "INVALID_CLOSE");
      const maps = await inventory(tx, db);
      const report = reconcile(saved, snapshot.data, clock(), saved.parity);
      const w53 = report.weeks.find((w) => w.week === 53);
      check(
        !report.changes.length &&
          !report.stock.length &&
          !report.findings.length &&
          w53.reviewed > 0 &&
          !w53.pending,
        "REVIEW_CLOSE",
      );
      if (prior.exists) {
        const row = prior.data();
        const post = verifyProfiles(maps, true);
        check(
          report.swapped &&
            row.baseline === saved.sha256 &&
            row.before === expected &&
            row.after === saved.after &&
            post.digest === saved.after &&
            prior.createTime.isEqual(prior.updateTime),
          "RECEIPT_DRIFT",
        );
        return "already-applied";
      }
      const result = projectSwap(maps, expected);
      check(!report.swapped && result.after === saved.after, "PARITY_DRIFT");
      if (kind === "confirm") return "missing-rotation";
      if (kind !== "rotate") return created ? (kind === "recover" ? "recovered" : "captured") : "verified";
      check(allowed(), "EXPIRED");
      for (const {path, patch} of result.patches) tx.update(db.doc(path), patch);
      tx.create(db.doc(receipt), {
        baseline: saved.sha256,
        before: result.before,
        after: result.after,
        committedAt: FieldValue.serverTimestamp(),
      });
      return "applied";
    },
    kind === "rotate" ? {maxAttempts: 3} : {readOnly: true},
  );
}
module.exports = {run, path, receipt, slots};
