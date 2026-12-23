"use strict";
const {settlement} = require("./settlement.cjs");
const root = "develop/collections/";

// One snapshot for the worker and the report. Only the worker may apply proposed writes.
exports.inspect = async function inspect(db, tx, {validateOnly = false} = {}) {
  const updates = [];
  const [gate, clock] = await tx.getAll(db.doc("develop/orderWindow"), db.doc("develop/labClock"));
  const w = gate.data();
  if (!w || w.writer !== "collections" || !clock.exists ||
      !["2026-W53","2027-W01","2027-W02"].includes(w.key) || w.week !== Number(w.key.slice(-2))) return;
  const now = clock.get("now").toMillis();
  if (now < w.start.toMillis()) return;
  const closed = now >= w.end.toMillis();
  if (!w.enabled && !closed) return;
  const active = async (name, archived) => {
    const q = await tx.get(db.collection(root + name).where("week", "==", w.week));
    return q.docs.filter(d => !archived.includes(d.id));
  };
  const headers = await active("orders", w.archivedOrders);
  const rows = await active("orderLines", w.archivedLines);
  const products = await tx.get(db.collection(root + "products"));
  const states = await tx.get(db.collection("balances"));
  const report = await tx.get(db.doc("reviews/" + w.key));
  const orders = new Map(headers.map(h => [h.id, {buyer: h.get("userId"), count: 0}]));
  const items = new Map(products.docs.map(d => [d.id, {doc: d, units: 0, buyers: new Set(), status: "ok"}]));
  const issues = [];
  const matches = d => (d.get("year") ?? +w.key.slice(0, 4)) === +w.key.slice(0, 4) &&
    (d.get("weekKey") ?? w.key) === w.key;
  for (const d of rows) {
    const r = d.data(), parent = orders.get(r.orderId), item = items.get(r.productId);
    if (!parent || !item || !r.userId || parent.buyer !== r.userId || !matches(d) ||
        !Number.isSafeInteger(r.quantity) || r.quantity <= 0) {
      issues.push("invalid-line:" + d.id);
      if (item) item.status = "invalid";
      continue;
    }
    parent.count++;
    if (item.status === "ok" && item.buyers.has(r.userId)) item.status = "duplicate-review";
    item.buyers.add(r.userId);
    item.units += r.quantity;
  }
  const rejected = await require("./rejected.cjs").rejected(db,tx,w,headers);
  const seen = new Set();
  for (const h of headers) {
    const order = orders.get(h.id);
    if (!order.buyer || !matches(h) || seen.has(order.buyer)) {
      issues.push("review-header:" + h.id);
      for (const item of items.values()) if (item.buyers.has(order.buyer)) item.status = "invalid";
    }
    seen.add(order.buyer);
    // Legacy headers have no expected count. Nonempty is not proof of completeness.
    if (!order.count && !rejected.includes(h.id)) issues.push((closed ? "empty-at-close:" : "pending:") + h.id);
  }
  const tracked = new Set();
  for (const state of states.docs) {
    const item = items.get(state.id);
    if (!item || state.get("cycle") !== w.key) {
      issues.push("invalid-baseline:" + state.id);
      continue;
    }
    tracked.add(state.id);
    if (validateOnly) {
      if (item.status !== "ok") issues.push(item.status + ":" + state.id);
      continue;
    }
    const {fix, result} = settlement(state.data(), item.doc.get("stock"), item.units, item.status);
    if (fix) updates.push([item.doc.ref, {stock: result.settled}]);
    if (result.status !== "ok") issues.push(result.status + ":" + state.id);
    if (Object.entries(result).some(([k,v]) => state.get(k) !== v)) updates.push([state.ref, result]);
  }
  for (const [id, item] of items) {
    if (!tracked.has(id) && (item.units || item.status !== "ok")) issues.push("untracked:" + id);
  }
  // Distinguish an empty header from a partially received basket. Legacy cannot attest
  // completeness, so a close report lists observed counts without marking them complete.
  const unverified = closed ? [...orders].filter(([, value]) => value.count > 0)
    .map(([id, value]) => ({id, validLines: value.count})) : [];
  const summary = {closed, headers: headers.length, lines: rows.length, issues: issues.sort(), unverified};
  if (rejected.length) summary.rejected = rejected;
  return {summary, report, updates, headers, rows, items, states, w, now};
};
