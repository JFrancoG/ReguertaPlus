"use strict";
const {Firestore, Timestamp} = require("@google-cloud/firestore");
const {contentHash, digest, evaluate, snapshot, project, start, end, weekMs, quiet} = require("./audit.cjs");

const path = "develop/w53Audit2026";
const ref = (type, id) => digest("W53/" + type + "/" + id).slice(0, 20);
const version = (doc) => doc.version ?? doc.updated * 1000;
const due = (week, swapped) => (week === 1) !== swapped ? "par" : "impar";

function comparisonKey(doc, schema) {
  // A v1 reference contains only times. Never infer its original content.
  if (schema === 1) return version(doc);
  if (doc.contentHash) return doc.contentHash;
  // In-memory rehearsal fixtures contain the persisted fields directly.
  const {created, updated, version: ignored, ...fields} = doc;
  return contentHash(fields);
}

// Only label missing products from the verified 2025 archive. Keep the line
// in the baseline so an edit or deletion after close remains detectable.
function archived2025(data, line) {
  const parent = data.orders.get(line.orderId);
  return line.week === 2 && parent?.week === line.week &&
    line.userId && line.userId === parent.userId && line.productId && !data.products.has(line.productId) &&
    [line, parent].every(row => row.created >= Date.parse("2025-03-26T00:00:00Z") &&
      row.created <= row.updated && row.updated < Date.parse("2025-03-27T00:00:00Z") &&
      [row.year, row.isoYear].every(y => y == null || Number(y) === 2025));
}

// Compact, pseudonymous and immutable. Include all three weeks so that
// preorders already deducted at close are not deducted again.
function projectState(data, schema) {
  const orders = {}, lines = {}, products = {};
  for (const [id, o] of data.orders) {
    if (o.week === 53) orders[ref(53, id)] = comparisonKey(o, schema);
  }
  for (const [id, l] of data.lines) {
    lines[ref("line", id)] = {w: l.week, v: comparisonKey(l, schema),
      ...(schema === 2 && archived2025(data, l) ? {archiveYear: 2025} : {}),
      o: ref(l.week, l.orderId || "orphan:" + id),
      p: l.productId ? ref("product", l.productId) : null,
      q: Number.isSafeInteger(l.quantity) && l.quantity > 0 ? l.quantity : null};
  }
  for (const [id, p] of data.products) {
    products[ref("product", id)] = Number.isSafeInteger(p.stock) ? p.stock : null;
  }
  return {orders, lines, products};
}

function seal(data, expected) {
  evaluate(data, start, expected);
  const payload = JSON.stringify(projectState(data, 2));
  if (Buffer.byteLength(payload) > 950000) throw new Error("Close snapshot too large");
  return {schema: 2, project, cutoff: start, payload, sha256: digest(payload)};
}

function unpack(saved) {
  if (![1, 2].includes(saved?.schema) || saved.project !== project || saved.cutoff !== start ||
      typeof saved.payload !== "string" || digest(saved.payload) !== saved.sha256) {
    throw new Error("Invalid W53 snapshot");
  }
  return JSON.parse(saved.payload);
}

const keys = (a, b) => new Set([...Object.keys(a), ...Object.keys(b)]);
function reconcile(saved, data, now, expected, inspect) {
  const before = unpack(saved);
  const after = projectState(data, saved.schema);
  const result = evaluate(data, now, expected, inspect, true);
  const {swapped} = result;
  const changes = [], stock = [];
  const delta = new Map(), latest = new Map(), invalid = new Set();
  const linked = new Map();
  const lineDocs = new Map([...data.lines].map(([id, l]) => [ref("line", id), l]));
  const productDocs = new Map([...data.products].map(([id, p]) => [ref("product", id), p]));
  const action = (old, cur) => old == null ? "Created" : cur == null ? "Deleted" : "Updated";
  for (const id of keys(before.orders, after.orders)) {
    const a = before.orders[id], b = after.orders[id];
    if (a !== b) changes.push({week: 53, ref: id, reasons: ["header" + action(a, b)]});
  }
  for (const id of keys(before.lines, after.lines)) {
    const a = before.lines[id], b = after.lines[id];
    if (a && b && a.v === b.v && a.w === b.w) continue;
    const doc = lineDocs.get(id);
    for (const [row, sign] of [[a, -1], [b, 1]]) {
      if (!row) continue;
      if (!row.p || !row.q) {
        if (row.p) invalid.add(row.p);
        changes.push({week: row.w, ref: row.o, line: id, reasons: ["unresolvedMovement"]});
        continue;
      }
      delta.set(row.p, (delta.get(row.p) || 0) + sign * row.q);
      latest.set(row.p, Math.max(latest.get(row.p) || 0, doc?.updated || 0));
      if (!linked.has(row.p)) linked.set(row.p, new Set());
      linked.get(row.p).add(row.o);
    }
    if (a?.w !== 53 && b?.w !== 53) continue;
    const row = b?.w === 53 ? b : a;
    const reasons = ["line" + action(a, b)];
    if (a && b && (a.w !== b.w || a.o !== b.o)) reasons.push("lineMoved");
    const detail = {week: 53, ref: row.o, line: id, product: row.p, reasons};
    if (b?.w === 53) {
      // A late addition can be valid for W53 and invalid for the open rotation.
      const when = a ? doc.updated : doc.created;
      const active = when >= start && when < end ? (when < start + weekMs ? 1 : 2) : null;
      detail.activeWeek = active;
      const vendor = data.users.get(productDocs.get(b.p)?.userId);
      if (!vendor?.isProducer || !["normal", "compras", "", "par", "impar"].includes(vendor.typeProducer)) {
        reasons.push("unresolvedProducer");
      } else if (active && ["par", "impar"].includes(vendor.typeProducer) &&
          vendor.typeProducer !== due(active, swapped)) reasons.push("wrongProducerAtWrite");
      if (!active) reasons.push("verifyWriteWindow");
      if (after.orders[row.o] == null) reasons.push("orphanLines");
    }
    changes.push(detail);
  }
  for (const id of keys(before.products, {...after.products, ...Object.fromEntries(delta)})) {
    const initial = before.products[id], observed = after.products[id];
    const units = delta.get(id) || 0;
    const target = initial - units;
    const uncertain = invalid.has(id) || ![initial, observed, target, units].every(Number.isSafeInteger);
    if (!uncertain && target === observed && observed >= 0) continue;
    const updated = Math.max(latest.get(id) || 0, productDocs.get(id)?.updated || 0);
    const reason = uncertain ? "unresolvedStock" : now - updated < quiet ?
      "pendingStock" : observed < 0 ? "negativeStock" : "stockMismatch";
    stock.push({product: id, reason, initial: initial ?? null, observed: observed ?? null,
      netUnits: uncertain ? null : units, expected: uncertain ? null : target,
      difference: uncertain ? null : observed - target,
      orders: [...(linked.get(id) || [])].slice(0, 10)});
  }
  return {...result, changes, stock};
}

async function closeReference(db, now, create = false) {
  if (db.projectId !== project || now < start) throw new Error("Unexpected close");
  const doc = db.doc(path);
  const existing = await doc.get();
  if (existing.exists) return existing.data();
  if (!create || now - start >= 3600000) throw new Error("Missing W53 snapshot");
  const data = await snapshot(db, undefined, {includeClose: true, readTime: Timestamp.fromMillis(start)});
  const saved = seal(data);
  try {
    await doc.create(saved);
  } catch (e) {
    if (e.code !== 6) throw e;
  }
  const stored = (await doc.get()).data();
  unpack(stored);
  if (stored.sha256 !== saved.sha256) throw new Error("Conflicting W53 snapshot");
  return stored;
}

async function audit(db, now, {create = false} = {}) {
  // Before the actual cutoff, exercise the same historical read without persisting it.
  const preview = now < start;
  const saved = preview ? seal(await snapshot(db, undefined, {includeClose: true,
    readTime: Timestamp.fromMillis(now - 900000)})) : await closeReference(db, now, create);
  const current = await snapshot(db, undefined, {includeClose: true});
  return {preview, ...reconcile(saved, current, now)};
}
async function readDevelop() {
  const db = new Firestore({projectId: project, databaseId: "(default)"});
  try {
    return await audit(db, Date.now());
  } finally {
    await db.terminate();
  }
}
module.exports = {ref, unpack, audit, closeReference, seal, reconcile, path, readDevelop};
