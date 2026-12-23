"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const {Firestore} = require("@google-cloud/firestore");
const {evaluate, fingerprint, snapshot, project, start, end} = require("./audit.cjs");

const swap = (input) => {
  const flipped = structuredClone(input);
  for (const user of flipped.users.values()) {
    for (const field of ["typeConsumer", "typeProducer"]) {
      const replacement = {par: "impar", impar: "par"}[user[field]];
      if (replacement) user[field] = replacement;
    }
  }
  return flipped;
};

function samples() {
  const users = new Map(["par", "impar", "normal", "sin"].map((typeConsumer) =>
    [typeConsumer, {typeConsumer}]));
  const products = new Map();
  for (const typeProducer of ["par", "impar", "normal"]) {
    const userId = "vendor" + typeProducer;
    users.set(userId, {isProducer: true, typeProducer});
    for (const container of ["Compromiso", "Renuncia", "kg"]) {
      products.set(container + typeProducer, {container, userId});
    }
  }
  return {users, products, lines: new Map(), orders: new Map()};
}

function add(data, week, userId, items, id = "order") {
  const created = week === 1 ? start : start + 7 * 86400000;
  const header = {userId, week, created, updated: created};
  data.orders.set(id, header);
  items.forEach((productId, i) => data.lines.set(id + i,
    {...header, productId, orderId: id, quantity: 1}));
}

for (const week of [1, 2]) {
  test("W" + week + " original and exchanged cohorts, including waiver vendors", () => {
    const data = samples();
    const due = week === 1 ? "par" : "impar";
    const off = week === 1 ? "impar" : "par";
    add(data, week, due, ["kgnormal"], "missing");
    add(data, week, "normal", ["kgnormal"], "weekly");
    add(data, week, due, ["Compromiso" + due], "basket");
    add(data, week, due, ["Renuncia" + due], "waiver");
    add(data, week, due, ["Renuncia" + off], "wrong");
    add(data, week, off, ["Renuncianormal"], "optional");
    add(data, week, "sin", ["Compromisonormal", "Renuncianormal"], "both");
    add(data, week, off, ["kgnormal"], "none");
    add(data, week, due, ["kg" + off, "Renuncianormal"], "wrongProduce");
    add(data, week, due, ["Renuncianormal", "Renuncianormal"], "duplicate");
    const anchor = fingerprint(data.users);
    const result = evaluate(data, end, anchor);
    const applied = evaluate(swap(data), end, anchor);
    assert.deepEqual(result.weeks, applied.weeks);
    assert.equal(applied.swapped, true);
    const row = result.weeks[week - 1];
    assert.deepEqual(row.reasons, {missingChoice: 2, bothChoices: 1, wrongProducer: 2,
      reviewMultipleWaivers: 1});
    assert.equal(row.waivers, 6);
    assert.equal(row.flagged, 6);
    assert.equal(row.reviewed, 10);
    assert.ok(!JSON.stringify(result).includes("wrongProduce\""));
  });
}

test("history, active writes and ambiguous records never become missing choices", () => {
  const d = samples();
  add(d, 1, "par", [], "empty");
  add(d, 1, "par", ["bad"], "broken");
  add(d, 1, "par", ["kgnormal"], "reused");
  add(d, 1, "par", ["kgnormal"], "orphan");
  d.orders.delete("orphan");
  d.orders.set("historical", {week: 1, created: 0, updated: 0});
  d.orders.get("reused").created = 0;
  add(d, 1, "par", ["kgnormal"], "pending");
  d.lines.get("pending0").updated = end - 5000;
  const r = evaluate(d, end, fingerprint(d.users)).weeks[0];
  assert.deepEqual(r.reasons, {emptyHeader: 1, unresolvedLine: 1, orphanLines: 1, ambiguousCycle: 1});
  assert.equal(r.pending, 1);
  assert.equal(r.historical, 1);
});

test("incomplete exchange and unrelated projects stop before reporting", async () => {
  const d = samples();
  const anchor = fingerprint(d.users);
  d.users.get("par").typeConsumer = "impar";
  assert.throws(() => evaluate(d, end, anchor), /snapshot/);
  await assert.rejects(snapshot({projectId: "other"}), /project/);
});

test("real Develop catalog with in-memory orders only", {skip: process.env.W53_READ_DEVELOP !== "1"}, async () => {
  assert.ok(!process.env.FIRESTORE_EMULATOR_HOST);
  const db = new Firestore({projectId: project});
  try {
    const data = await snapshot(db);
    const baseline = evaluate(data, Date.now());
    const users = [...data.users];
    const products = [...data.products];
    for (const week of [1, 2]) {
      const parity = (week === 1) !== baseline.swapped ? "par" : "impar";
      const user = users.find(([, u]) => u.typeConsumer === parity)[0];
      const pick = (kind, right) => products.find(([, p]) => {
        const vendor = data.users.get(p.userId);
        return vendor?.isProducer && ["par", "impar"].includes(vendor.typeProducer) &&
          (vendor.typeProducer === parity) === right && p.container === kind;
      })[0];
      const basket = pick("Compromiso", true);
      const waiver = pick("Renuncia", true);
      const other = products.find(([, p]) => data.users.get(p.userId)?.isProducer &&
        data.users.get(p.userId).typeProducer === "normal" && p.container &&
        !["Compromiso", "Renuncia"].includes(p.container))[0];
      const sample = {...data, orders: new Map(), lines: new Map()};
      [[basket], [waiver], [basket, waiver], [other], [pick("Renuncia", false)]]
        .forEach((items, i) => add(sample, week, user, items, "sample" + i));
      const row = evaluate(sample, end).weeks[week - 1];
      assert.deepEqual(row.reasons, {bothChoices: 1, missingChoice: 1, wrongProducer: 1});
      assert.deepEqual(evaluate(swap(sample), end).weeks[week - 1], row);
    }
    const after = await snapshot(db);
    assert.deepEqual(after.orders, data.orders);
    assert.deepEqual(after.lines, data.lines);
  } finally {
    await db.terminate();
  }
});
