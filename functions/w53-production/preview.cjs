"use strict";
const {Firestore, Timestamp} = require("@google-cloud/firestore");
const {project, contentHash, start, fingerprint} = require("../w53-develop/audit.cjs");
const {reconcile} = require("../w53-develop/close.cjs");
const {preview, validPair} = require("./archive.cjs");
const {weightResolver} = require("../scripts/legacy-weight.cjs");

const left = "production/collections/";
const right = "production/plus-collections/";
const keys = ["week", "userId", "year", "isoYear"];
const line = [...keys, "orderId", "productId", "quantity"];

async function scan(db, readTime) {
  if (db.projectId !== "reguerta-9f27f") throw Error("PROJECT");
  return db.runTransaction(tx => readSnapshot(tx, db, readTime),
    readTime ? {readOnly: true, readTime} : {readOnly: true});
}

async function readSnapshot(tx, db, readTime, fullOrders = false) {
  let at;
  async function read(path, fields, weeks, max = 2000) {
    const compareContent = fullOrders && weeks && path.startsWith(left);
    let q = db.collection(path);
    if (!compareContent) q = q.select(...fields);
    if (weeks) q = q.where("week", "in", weeks);
    const snap = await tx.get(q.limit(max + 1));
    if (snap.size > max) throw Error("LIMIT");
    if (readTime && !snap.readTime.isEqual(readTime)) throw Error("READ_TIME");
    at = snap.readTime;
    return new Map(snap.docs.map(d => {
      const raw = d.data();
      // Live W53 comparisons survive metadata-only restores. The archive still
      // pins historical versions. The read-only CLI always uses field masks.
      const value = compareContent ? Object.fromEntries(
        fields.filter(k => Object.hasOwn(raw,k)).map(k => [k,raw[k]])) : raw;
      return [d.id, {...value, created: d.createTime.toMillis(), updated: d.updateTime.toMillis(),
        contentHash: compareContent && value.week === 53 ? contentHash(raw) :
          contentHash([value, d.updateTime.seconds, d.updateTime.nanoseconds])}];
    }));
  }
  const data = {
    users: await read(left + "users", ["typeConsumer", "typeProducer", "isProducer"], null, 100),
    products: await read(left + "products", ["stock", "container", "userId", "quantityWeight", "unity"]),
    orders: await read(left + "orders", keys, [53, 1, 2]),
    lines: await read(left + "orderLines", line, [53, 1, 2]),
  };
  const plus = {
    products: await read(right + "products", ["unitQty", "unitAbbreviation", "pricingMode", "vendorId",
      "name", "companyName", "packContainerName", "price"]),
    orders: await read(right + "orders", ["week", "userId", "weekKey"], [1, 2]),
    lines: await read(right + "orderlines", [...line, "weekKey"], [1, 2]),
  };
  const kiloId = weightResolver(plus.products);
  const result = preview(data, plus, kiloId);
  let reviewPairs = 0;
  const sku = new Set([...data.products.keys()].map(id => {
    const target = kiloId(id);
    if (!target || !data.products.has(target)) return id;
    if (validPair(data, plus, id, target)) return target;
    reviewPairs++;
    return id;
  }));
  const stats = {...result.stats, readAt: new Date(at.toMillis()).toISOString(),
    orders: data.orders.size, w53: [...data.orders.values()].filter(o => o.week === 53).length,
    legacyProducts: data.products.size, groupedByKnownPairs: sku.size, reviewPairs};
  return {...result, stats, data};
}

async function main() {
  if (process.argv.length !== 3 || process.argv[2] !== "--read-production" ||
      process.env.FIRESTORE_EMULATOR_HOST || project !== "reguerta-9f27f") throw Error("SCOPE");
  const db = new Firestore({projectId: project, databaseId: "(default)"});
  try {
    const past = await scan(db, Timestamp.fromMillis(Math.floor(Date.now() / 1000) * 1000 - 2700000));
    const now = await scan(db);
    const report = reconcile(past.saved, now.data, start + 22 * 60000, fingerprint(past.data.users));
    const comparison = {sameReference: past.saved.sha256 === now.saved.sha256,
      sameEvidence: past.guard === now.guard, changes: report.changes.length, stock: report.stock.length};
    console.log(JSON.stringify({past: past.stats, current: now.stats, comparison}, null, 2));
    if (![past, now].every(({stats: s}) => s.validated === "OK" && s.recognized === 36 &&
        s.weeks[1] === 3 && s.weeks[2] === 33 && s.affectedOrders === 20 && s.missingIds === 13 &&
        s.convertedMissing === 4 && !s.unresolved && !s.findings && !s.stockReviews) ||
        !comparison.sameReference || !comparison.sameEvidence || comparison.changes || comparison.stock) {
      process.exitCode = 2;
    }
  } finally { await db.terminate(); }
}
module.exports = {readSnapshot};
if (require.main === module) main().catch(e => {
  console.error("W53 preview failed", ["SCOPE", "LIMIT", "READ_TIME", "PROJECT"].includes(e.message) ?
    e.message : "CHECK_INPUTS");
  process.exitCode = 1;
});
