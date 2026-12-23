"use strict";
const {weightResolver} = require("../scripts/legacy-weight.cjs");
const {fingerprint, start, digest} = require("../w53-develop/audit.cjs");
const {ref, seal, unpack, reconcile} = require("../w53-develop/close.cjs");
const {validate, validateWithEvidence} = require("../w53-watch/validate.cjs");

function historical(row, week) {
  if (!row || row.week !== week || ![1, 2].includes(week)) return false;
  const from = Date.parse(week === 1 ? "2026-01-01T00:00:00Z" : "2026-01-09T00:00:00Z");
  const until = Date.parse(week === 1 ? "2026-01-06T00:00:00Z" : "2026-01-13T00:00:00Z");
  return row.created >= from && row.created <= row.updated && row.updated < until &&
    [row.year, row.isoYear].every(y => y == null || Number(y) === 2026);
}

function validPair(data, plus, source, target) {
  const a = plus.products.get(source), b = plus.products.get(target);
  const old = data.products.get(source), kg = data.products.get(target);
  return a?.pricingMode === "weight" && a.unitQty === 500 && a.unitAbbreviation === "g" &&
    b?.pricingMode === "weight" && b.unitQty === 1 && b.unitAbbreviation === "kg" &&
    a.vendorId && a.vendorId === b.vendorId &&
    (!old || (old.quantityWeight === 500 && old.unity === "gramos")) &&
    (!kg || (kg.quantityWeight === 1 && kg.unity === "kilo")) &&
    (!old || !kg || (old.userId && old.userId === kg.userId));
}

function match(id, l, data, plus, resolve) {
  const o = data.orders.get(l.orderId), p = plus.orders.get(l.orderId), b = plus.lines.get(id);
  const w = l.week, key = "2026-W0" + w;
  if (!historical(l, w) || !historical(o, w) || !l.userId || o.userId !== l.userId ||
      !l.productId || !Number.isSafeInteger(l.quantity) || l.quantity <= 0 ||
      !p || !b || b.orderId !== l.orderId ||
      ![p, b].every(x => x.week === w && x.weekKey === key && x.userId === l.userId)) return;
  const kilo = resolve(l.productId);
  if (kilo && !validPair(data, plus, l.productId, kilo)) return;
  const product = kilo || l.productId, quantity = kilo ? l.quantity / 2 : l.quantity;
  if (b.productId !== product || b.quantity !== quantity || !plus.products.has(product)) return;
  return {product, quantity, converted: Boolean(kilo)};
}

// Never replace a legacy stock key or collapse two lines in the reference.
// Aggregate only the cross-catalogue comparison, using the migration's mapping.
function preview(data, plus, resolve = weightResolver(plus.products)) {
  const parity = fingerprint(data.users);
  const saved = seal(data, parity);
  const baseline = unpack(saved);
  const evidence = new Map(), quantities = new Map(), missing = new Set(), canonical = new Set();
  const parents = new Set(), variants = new Set();
  const stats = {weeks: {1: 0, 2: 0}, matched: 0, converted: 0, convertedMissing: 0, unresolved: 0};
  for (const [id, l] of data.lines) {
    const m = match(id, l, data, plus, resolve);
    if (!m) {
      if (!data.products.has(l.productId) || historical(l, l.week)) stats.unresolved++;
      continue;
    }
    stats.matched++;
    if (m.converted) stats.converted++;
    variants.add(l.productId);
    quantities.set(m.product, (quantities.get(m.product) || 0) + m.quantity);
    if (data.products.has(l.productId)) continue;
    const k = ref("line", id), row = baseline.lines[k];
    evidence.set(k, JSON.stringify([l.week, row.v, ref(l.week, l.orderId), ref("product", l.productId), l.quantity]));
    stats.weeks[l.week]++;
    if (m.converted) stats.convertedMissing++;
    missing.add(l.productId);
    canonical.add(m.product);
    parents.add(l.orderId);
  }
  const time = {toMillis: () => start + 900000, isEqual: other => time === other};
  const doc = {exists: true, createTime: time, updateTime: time, data: () => saved};
  const report = reconcile(saved, data, start + 22 * 60000, parity);
  const guard = digest(JSON.stringify([...evidence].sort()));
  return {saved, evidence, quantities, guard, stats: {...stats, original: validate(doc),
    validated: validateWithEvidence(doc, evidence), recognized: evidence.size,
    affectedOrders: parents.size, missingIds: missing.size, missingCanonical: canonical.size,
    variants: variants.size, canonical: quantities.size, lines: Object.keys(baseline.lines).length,
    stockReviews: report.stock.length, findings: report.findings.length}};
}
module.exports = {preview, validPair};
