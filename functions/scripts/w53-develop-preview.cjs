#!/usr/bin/env node
// Project only the fields needed for the Develop rehearsal. Never emit account data.
const assert = require("node:assert/strict");
const {Firestore} = require("@google-cloud/firestore");
const {buildMemberDirectoryDocument: project} = require("../lib/member-directory.js");

const labels = new Map([["par", "even"], ["impar", "odd"]]);
const opposite = {par: "impar", impar: "par"};

function preview(legacy, plus, directory) {
  const members = new Map([...plus].filter(([, u]) => u.isActive === true));
  const affected = new Set();
  for (const [id, u] of legacy) {
    if (labels.has(u.typeProducer) || labels.has(u.typeConsumer)) affected.add(id);
  }
  for (const [id, u] of members) {
    if (u.producerParity || u.ecoCommitment?.mode === "biweekly") affected.add(id);
  }

  const original = structuredClone([legacy, plus]);
  const normalized = structuredClone(plus);
  const nextLegacy = structuredClone(legacy);
  const nextPlus = structuredClone(plus);
  let managers = 0;
  let missingParity = 0;
  for (const [id, member] of members) {
    const row = project(id, member);
    assert.ok(row);
    if (row.ecoCommitment.mode === "biweekly" && !row.ecoCommitment.parity) missingParity++;
  }
  for (const id of affected) {
    const a = legacy.get(id);
    const b = members.get(id);
    assert.ok(a && b);
    const consumer = labels.has(a.typeConsumer);
    assert.notEqual(consumer, labels.has(a.typeProducer));
    const key = consumer ? "typeConsumer" : "typeProducer";
    const next = opposite[a[key]];
    nextLegacy.get(id)[key] = next;
    if (consumer) {
      assert.equal(b.ecoCommitment.mode, "biweekly");
      assert.equal(b.ecoCommitment.parity, a.typeConsumer);
      assert.equal(b.producerParity, null);
      assert.equal(b.isCommonPurchaseManager, a.typeProducer === "compras");
      if (b.isCommonPurchaseManager) managers++;
      normalized.get(id).ecoCommitment.parity = labels.get(a.typeConsumer);
      nextPlus.get(id).ecoCommitment.parity = labels.get(next);
    } else {
      assert.equal(a.isProducer, true);
      assert.ok(b.roles.includes("producer"));
      assert.equal(b.ecoCommitment.mode, "weekly");
      assert.equal(b.producerParity, labels.get(a.typeProducer));
      nextPlus.get(id).producerParity = labels.get(next);
    }
  }

  // Model the catalog and reminder inputs, not the native clients or a deployed trigger.
  const weeks = [];
  for (const week of [52, 53, 1, 2, 3]) {
    const [old, users] = week >= 52 ? [legacy, normalized] : [nextLegacy, nextPlus];
    const label = week % 2 ? "impar" : "par";
    const consumers = [];
    const producers = [];
    for (const id of affected) {
      const row = project(id, users.get(id));
      const a = old.get(id);
      assert.equal(row.isCommonPurchaseManager, a.typeProducer === "compras");
      assert.equal(row.ecoCommitment.parity, labels.get(a.typeConsumer) ?? null);
      assert.equal(row.producerParity, labels.get(a.typeProducer) ?? null);
      if (a.typeConsumer === label) consumers.push(id);
      if (a.typeProducer === label) producers.push(id);
    }
    assert.equal(producers.length, 1);
    weeks.push({week, consumers, producers});
  }
  for (let i = 2; i < weeks.length; i++) {
    assert.deepEqual(weeks[i].consumers, weeks[i - 2].consumers);
    assert.deepEqual(weeks[i].producers, weeks[i - 2].producers);
  }
  assert.deepEqual([legacy, plus], original);
  assert.deepEqual([affected.size, managers, weeks[0].consumers.length, weeks[1].consumers.length],
    [10, 2, 3, 5]);
  return {
    active: members.size, missingDirectory: [...members.keys()].filter((id) =>
      directory.get(id)?.isActive !== true).length,
    missingParity, affected: affected.size, managers,
    affectedWithDirectory: [...affected].filter((id) => directory.get(id)?.isActive === true).length,
    weeklyCounts: weeks.map(({week, consumers, producers}) =>
      ({week, consumers: consumers.length, producers: producers.length})),
  };
}

async function main() {
  assert.deepEqual(process.argv.slice(2), ["--read-develop"]);
  assert.ok(!process.env.FIRESTORE_EMULATOR_HOST);
  const db = new Firestore({projectId: "reguerta-9f27f"});
  try {
    const result = await db.runTransaction(async (tx) => {
      async function read(path, fields) {
        const snap = await tx.get(db.collection("develop/" + path).select(...fields).limit(101));
        assert.ok(snap.size <= 100);
        return new Map(snap.docs.map((d) => [d.id, d.data()]));
      }
      const a = await read("collections/users", ["typeConsumer", "typeProducer", "isProducer"]);
      const b = await read("plus-collections/users", ["displayName", "name", "surname",
        "roles", "isActive", "isCommonPurchaseManager", "producerParity",
        "ecoCommitment.mode", "ecoCommitment.parity"]);
      return preview(a, b, await read("plus-collections/memberDirectory", ["isActive"]));
    }, {readOnly: true});
    console.log(JSON.stringify(result, null, 2));
  } finally {
    await db.terminate();
  }
}

if (require.main === module) main().catch(() => {
  console.error("Develop preview stopped. Check cohort, directory inputs and access.");
  process.exitCode = 1;
});
module.exports = {preview};
