"use strict";
const {FieldValue} = require("@google-cloud/firestore");
const cycle = "2027-W01";
const positive = n => Number.isSafeInteger(n) && n > 0;
const sorted = map => [...map].sort(([a],[b]) => a < b ? -1 : a > b ? 1 : 0)
  .map(([id, units]) => ({id, units}));
function unpack(rows = []) {
  if (!Array.isArray(rows)) return null;
  const result = new Map();
  for (const row of rows) {
    if (!row || typeof row.id !== "string" || !row.id || !positive(row.units) || result.has(row.id)) return null;
    result.set(row.id, row.units);
  }
  return result;
}


// A legacy cart has one quantity per order and product. Repeated copies
// reserve once. Never guess which of two different quantities was intended.
function reservations(rows, id) {
  const orders = new Map();
  for (const row of rows) {
    if (row.get("productId") !== id) continue;
    const {orderId, quantity} = row.data();
    if (orders.has(orderId) && orders.get(orderId) !== quantity) return null;
    orders.set(orderId, quantity);
  }
  return orders;
}

function changes(previous, current, kind) {
  const result = [];
  for (const key of new Set([...previous.keys(), ...current.keys()])) {
    const delta = (current.get(key) || 0) - (previous.get(key) || 0);
    if (!delta) continue;
    if (kind === "restock") {
      if (previous.has(key)) return null;
      result.push({kind, delivery: key, delta});
    } else {
      result.push({kind: delta > 0 ? "debit" : "return", order: key, delta: -delta});
    }
  }
  return result;
}

function plan(state, item, rows, receipts) {
  const s = state.data();
  const observed = item.doc.get("stock");
  const old = unpack(s.reservations);
  const prior = unpack(s.deliveries);
  const sum = map => [...map.values()].reduce((a,b) => a+b, 0);
  if (!old || !prior || ![s.opening, s.settled, s.corrections, s.replenished, observed, s.version ?? 0]
    .every(n => Number.isSafeInteger(n) && n >= 0) ||
    !Number.isSafeInteger(s.opening + s.replenished) || (s.units ?? 0) !== sum(old) ||
    s.replenished !== sum(prior) || s.settled !== s.opening + s.replenished - sum(old)) {
    return {error: "invalid-baseline"};
  }
  const deliveries = new Map();
  for (const d of receipts) {
    if (d.get("productId") !== state.id) continue;
    if (d.get("cycle") !== cycle || d.get("producer") !== item.doc.get("userId") ||
        !positive(d.get("units"))) return {error: "invalid-restock"};
    deliveries.set(d.id, d.get("units"));
  }
  const additions = changes(prior, deliveries, "restock");
  if (!additions) return {error: "invalid-restock"};
  const current = reservations(rows, state.id);
  if (!current) return {error: "conflicting-quantity"};
  const units = sum(current);
  const replenished = sum(deliveries);
  const total = s.opening + replenished;
  if (![units,total].every(Number.isSafeInteger)) return {error: "invalid"};
  if (units > total) return {error: "shortage"};
  const settled = total - units;
  const fix = observed !== settled;
  const movements = [...additions, ...changes(old, current, "order")];
  const journal = fix || movements.length > 0;
  const version = (s.version ?? 0) + Number(journal);
  const result = {units, settled, replenished, version, status: item.status,
    corrections: s.corrections + Number(fix), reservations: sorted(current), deliveries: sorted(deliveries)};
  const entry = journal && {cycle, version, before: s.settled, observed, after: settled,
    adjustment: settled - observed, movements, status: item.status, at: FieldValue.serverTimestamp()};
  return {fix, result, entry};
}

module.exports = {plan};
