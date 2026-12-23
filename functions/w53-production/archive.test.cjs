"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const {preview} = require("./archive.cjs");
const {fingerprint, start, digest} = require("../w53-develop/audit.cjs");
const {unpack, reconcile} = require("../w53-develop/close.cjs");
const {validateWithEvidence} = require("../w53-watch/validate.cjs");
const resolve = id => id === "half" ? "kg" : undefined;

const {sample} = require("../test/w53-production-orders.cjs");

test("all 36 exceptions keep their own hashes and a shared kg SKU retains both quantities", () => {
  const {data, plus} = sample();
  data.lines.set("full", {...data.lines.get("l0"), productId: "kg", quantity: 2});
  plus.lines.set("full", {...plus.lines.get("l0"), quantity: 2});
  const original = structuredClone({data, plus});
  const {saved, stats, quantities} = preview(data, plus, resolve);
  assert.equal(stats.original, "REVISAR_LINEAS");
  assert.equal(stats.validated, "OK");
  assert.equal(stats.recognized, 36);
  assert.equal(stats.affectedOrders, 20);
  assert.equal(stats.missingIds, 13);
  assert.equal(stats.convertedMissing, 4);
  assert.deepEqual(stats.weeks, {1: 3, 2: 33});
  assert.equal(stats.lines, 37);
  assert.equal(stats.canonical, 13);
  assert.equal(quantities.get("kg"), 4);
  assert.deepEqual(Object.values(unpack(saved).products), [8]);
  assert.deepEqual({data, plus}, original);
});

test("reject missing evidence, current orders, W53, mismatched owners, dates, weeks and units", () => {
  for (const change of [
    (l, b, d, p) => p.products.get("half").unitQty = 1000,
    (l, b, d, p) => p.products.get("kg").vendorId = "other",
    (l, b, d, p) => p.products.get("half").unitAbbreviation = "kg",
    (l, b, d, p) => p.products.delete("kg"), (l, b, d, p) => p.orders.delete("o0"),
    (l, b, d, p) => p.lines.delete("l0"), (l, b, d) => d.orders.get("o0").updated = start,
    l => l.updated = start, l => l.created = start, l => l.year = 2027, l => l.week = 53,
    l => l.userId = "other", l => l.orderId = "other", l => l.quantity = 0,
    (l, b) => b.weekKey = "2027-W01", (l, b) => b.week = 2,
    (l, b) => b.orderId = "other", (l, b) => b.userId = "other",
    (l, b) => b.productId = "other", (l, b) => b.quantity = 1,
  ]) {
    const {data, plus} = sample();
    change(data.lines.get("l0"), plus.lines.get("l0"), data, plus);
    assert.equal(preview(data, plus, resolve).stats.validated, "REVISAR_LINEAS");
  }
});

test("every later edit or deletion is detected and evidence cannot transfer to another version", () => {
  const {data, plus} = sample();
  const {saved, evidence} = preview(data, plus, resolve);
  for (const id of data.lines.keys()) {
    const current = structuredClone(data);
    const check = () => reconcile(saved, current, start + 3600000, fingerprint(data.users));
    current.lines.get(id).quantity++;
    assert.ok(check().stock.length);
    current.lines.delete(id);
    assert.ok(check().stock.length);
  }
  const state = unpack(saved);
  Object.values(state.lines)[0].v = digest("different");
  const payload = JSON.stringify(state);
  const t = {toMillis: () => start, isEqual: v => v === t};
  assert.equal(validateWithEvidence({exists: true, createTime: t, updateTime: t,
    data: () => ({...saved, payload, sha256: digest(payload)})}, evidence), "REVISAR_LINEAS");
});
