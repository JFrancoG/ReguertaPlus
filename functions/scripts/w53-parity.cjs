#!/usr/bin/env node
// HU-091: production is read-only. Only the local demo accepts mutations.
const {createHash} = require("node:crypto");
const {Firestore} = require("@google-cloud/firestore");

const LIVE = "reguerta-9f27f";
const DEMO = "demo-reguerta-w53";
const legacy = "production/collections/users";
const plus = "production/plus-collections/users";
const fields = [
  ["typeConsumer", "typeProducer", "isProducer", "isActive"],
  ["ecoCommitment.mode", "ecoCommitment.parity", "producerParity",
    "roles", "isActive", "isCommonPurchaseManager"],
];
const flip = {par: "impar", impar: "par"};
const canonical = {par: "even", impar: "odd"};

function requireState(ok) {
  if (!ok) throw Error("Unexpected W53 state. Stop and review the audit.");
}

// Match only the observed 2026 cohort. The postimage uses canonical Plus values.
// Reject drift instead of interpreting unknown encodings as weekly commitments.
function plan(left, right, reverse = false) {
  const changes = [];
  const counts = {par: 0, impar: 0, managers: 0, producers: {par: 0, impar: 0},
    legacyOnly: 0, inactiveOnly: 0, unchangedPairs: 0};
  const ids = [...new Set([...left.keys(), ...right.keys()])].sort();
  const fingerprint = createHash("sha256").update("2026-W53/2027-W01");
  for (const id of ids) {
    const a = left.get(id);
    const b = right.get(id);
    fingerprint.update(JSON.stringify([id, ...[a, b].map((row, i) =>
      fields[i].map((key) => {
        const value = key.split(".").reduce((v, k) => v?.[k], row);
        return value === undefined ? [] : [value];
      }))]));
    if (!b) {
      requireState(Object.keys(a).length === 0);
      counts.legacyOnly++;
      continue;
    }
    const eco = b.ecoCommitment;
    if (!a) {
      requireState(b.isActive === false && eco?.mode === "biweekly" &&
        eco.parity === "impar" && b.producerParity === null);
      counts.inactiveOnly++;
      continue;
    }
    const manager = a.typeProducer === "compras";
    const producer = Object.hasOwn(flip, a.typeProducer);
    const consumer = Object.hasOwn(flip, a.typeConsumer);
    requireState(b.isActive === true && a.isActive === undefined &&
      Array.isArray(b.roles) && b.roles.includes("producer") === a.isProducer &&
      b.isCommonPurchaseManager === manager &&
      a.isProducer === (manager || producer || a.typeProducer === "normal") &&
      (a.isProducer || a.typeProducer === "") &&
      (a.typeProducer === "" || manager || producer || a.typeProducer === "normal") &&
      (producer ? b.producerParity === canonical[a.typeProducer] : b.producerParity === null));
    if (consumer) {
      requireState((manager || !a.isProducer) && eco?.mode === "biweekly" &&
        eco.parity === (reverse ? canonical[a.typeConsumer] : a.typeConsumer));
      counts[a.typeConsumer]++;
      if (manager) counts.managers++;
      const next = flip[a.typeConsumer];
      changes.push([id, {typeConsumer: next},
        {"ecoCommitment.parity": reverse ? next : canonical[next]}]);
    } else {
      requireState(eco?.mode === "weekly" && eco.parity === "" &&
        a.typeConsumer === (a.isProducer && !manager ? "sin" : "normal"));
      if (!producer) {
        counts.unchangedPairs++;
        continue;
      }
      counts.producers[a.typeProducer]++;
      const next = flip[a.typeProducer];
      changes.push([id, {typeProducer: next}, {producerParity: canonical[next]}]);
    }
  }
  requireState(counts.par === (reverse ? 4 : 3) && counts.impar === (reverse ? 3 : 4) &&
    counts.managers === 2 && counts.producers.par === 1 && counts.producers.impar === 1 &&
    counts.legacyOnly === 4 && counts.inactiveOnly === 1 && counts.unchangedPairs === 24);
  return {changes, counts, digest: fingerprint.digest("hex")};
}

async function read(tx, db, reverse) {
  const rows = [];
  for (const [i, path] of [legacy, plus].entries()) {
    const snapshot = await tx.get(db.collection(path).select(...fields[i]).limit(101));
    requireState(snapshot.size <= 100);
    rows.push(new Map(snapshot.docs.map((d) => [d.id, d.data()])));
  }
  return plan(...rows, reverse);
}

async function audit(db, reverse = false) {
  return db.runTransaction(async (tx) => {
    const {counts, changes, digest} = await read(tx, db, reverse);
    const refs = changes.map(([id]) => db.doc("production/plus-collections/memberDirectory/" + id));
    const directory = await tx.getAll(...refs, {
      fieldMask: ["ecoCommitment.parity", "producerParity", "isActive"],
    });
    const matching = directory.filter((d, i) => {
      const field = Object.keys(changes[i][2])[0];
      // The patch holds the destination, not the current assignment.
      const user = changes[i][1];
      return d.get("isActive") === true &&
        d.get(field) === canonical[flip[user.typeConsumer ?? user.typeProducer]];
    });
    return {counts, digest, affectedPairs: changes.length,
      directoryPresent: directory.filter((d) => d.exists).length,
      directoryMatching: matching.length};
  }, {readOnly: true});
}

async function rehearse(action, digest) {
  const host = process.env.FIRESTORE_EMULATOR_HOST;
  requireState(/^127\.0\.0\.1:[0-9]+$/.test(host) &&
    ["swap", "restore"].includes(action) && /^[a-f0-9]{64}$/.test(digest));
  const db = new Firestore({projectId: DEMO, host, ssl: false});
  try {
    const reverse = action === "restore";
    await db.runTransaction(async (tx) => {
      const current = await read(tx, db, reverse);
      requireState(current.digest === digest);
      for (const [id, oldPatch, newPatch] of current.changes) {
        tx.update(db.collection(legacy).doc(id), oldPatch);
        tx.update(db.collection(plus).doc(id), newPatch);
      }
    });
    return await audit(db, !reverse);
  } finally {
    await db.terminate();
  }
}

async function main(args) {
  if (args.length === 2 && ["--demo-swap", "--demo-restore"].includes(args[0])) {
    console.log(JSON.stringify(await rehearse(args[0].slice(7), args[1]), null, 2));
    return;
  }
  if (args.length === 1 && args[0] === "--demo-audit") {
    const host = process.env.FIRESTORE_EMULATOR_HOST;
    requireState(/^127\.0\.0\.1:[0-9]+$/.test(host));
    const local = new Firestore({projectId: DEMO, host, ssl: false});
    try {
      console.log(JSON.stringify(await audit(local), null, 2));
    } finally {
      await local.terminate();
    }
    return;
  }
  requireState(args.length === 1 && args[0] === "--audit-production" &&
    !process.env.FIRESTORE_EMULATOR_HOST);
  const db = new Firestore({projectId: LIVE});
  try {
    console.log(JSON.stringify(await audit(db), null, 2));
  } finally {
    await db.terminate();
  }
}

if (require.main === module) main(process.argv.slice(2)).catch((error) => {
  console.error("W53 audit stopped", Number.isInteger(error.code) ? error.code : "check inputs");
  process.exitCode = 1;
});
module.exports = {plan, audit, rehearse, DEMO, legacy, plus};
