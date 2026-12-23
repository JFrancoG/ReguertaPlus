"use strict";
const {createHash} = require("node:crypto");

const project = "reguerta-9f27f";
const root = "develop/collections/";
const start = Date.parse("2027-01-04T00:00:00+01:00");
const weekMs = 7 * 86400000;
const end = start + 2 * weekMs;
const quiet = 10 * 60000;
const parity = (value) => ["par", "impar"].includes(value) ? value : "";
const flip = (value) => ({par: "impar", impar: "par"}[value] || "");
const digest = (value) => createHash("sha256").update(value).digest("hex");
// Only the 10 alternating Develop profiles on 16 Dec. Never infer the
// rotation from group sizes, or invert the calendar again after a swap.
const anchor = "e8b2a11174e44ad5e96f590a82f1d11c13eeb6b1a97103c1d5389e9b4eb5df2e";

function fingerprint(users, transform = parity) {
  const values = [...users].map(([id, u]) =>
    [id, transform(u.typeConsumer), transform(u.typeProducer)])
    .filter((row) => row[1] || row[2])
    .sort(([a], [b]) => a < b ? -1 : 1);
  return digest(JSON.stringify(values));
}

function evaluate(input, now, expected = anchor, inspect, includeClose = false) {
  const {users, products, orders, lines} = input;
  const swapped = fingerprint(users) !== expected;
  if (swapped && fingerprint(users, flip) !== expected) {
    throw new Error("Unrecognized Develop parity snapshot");
  }
  const findings = [];
  const weeks = (includeClose ? [53, 1, 2] : [1, 2]).map((week) => {
    const from = start + (week === 53 ? -1 : week - 1) * weekMs;
    const until = from + weekMs;
    const due = (week === 1) !== swapped ? "par" : "impar";
    const counts = {week, historical: 0, pending: 0, reviewed: 0, baskets: 0,
      waivers: 0, optionalWaivers: 0, flagged: 0, reasons: {}};
    const grouped = new Map();
    const inWeek = (doc) => doc.created >= from && doc.created < until;
    const flag = (id, reasons) => {
      counts.flagged++;
      for (const reason of reasons) {
        counts.reasons[reason] = (counts.reasons[reason] || 0) + 1;
      }
      const ref = digest("W53/" + week + "/" + id).slice(0, 20);
      findings.push({week, ref, reasons: [...reasons]});
    };
    for (const [id, line] of lines) {
      if (line.week !== week) continue;
      const key = line.orderId || "orphan:" + id;
      if (!grouped.has(key)) grouped.set(key, []);
      grouped.get(key).push(line);
    }
    const ids = new Set([...grouped.keys(), ...[...orders]
      .filter(([, o]) => o.week === week).map(([id]) => id)]);
    for (const id of ids) {
      const o = orders.get(id);
      const rows = grouped.get(id) || [];
      const docs = o ? [o, ...rows] : rows;
      const latest = Math.max(...docs.map((d) => d.updated));
      if (!docs.some(inWeek) && latest < (week === 53 ? from : start)) {
        if (o) counts.historical++;
        continue;
      }
      // Optional local report observer. Never include these details in cloud logs.
      const detail = (state, reasons = [], choice = {}) => {
        if (inspect) inspect({id, week, due, state, rows, order: o, latest,
          reasons: [...reasons], ...choice});
      };
      if (now - latest < quiet) {
        detail("pending");
        counts.pending++;
        continue;
      }
      if (!o || o.week !== week || !docs.every(inWeek) ||
          docs.some((d) => [d.year, d.isoYear].some((y) =>
            y != null && Number(y) !== (week === 53 ? 2026 : 2027)))) {
        const reasons = [o ? "ambiguousCycle" : "orphanLines"];
        flag(id, reasons);
        detail("check", reasons);
        continue;
      }
      if (!rows.length) {
        flag(id, ["emptyHeader"]);
        detail("check", ["emptyHeader"]);
        continue;
      }
      const reasons = new Set();
      const consumer = users.get(o.userId)?.typeConsumer;
      if (!["normal", "sin", "par", "impar"].includes(consumer)) {
        reasons.add("unknownConsumer");
      }
      let baskets = 0;
      let waivers = 0;
      for (const row of rows) {
        const product = products.get(row.productId);
        const vendor = users.get(product?.userId);
        if (row.userId !== o.userId || !Number.isSafeInteger(row.quantity) ||
            row.quantity <= 0 || !product?.container || !vendor?.isProducer ||
            !["normal", "compras", "par", "impar", ""].includes(vendor.typeProducer)) {
          reasons.add("unresolvedLine");
          continue;
        }
        if (parity(vendor.typeProducer) === flip(due)) reasons.add("wrongProducer");
        if (product.container === "Compromiso") baskets += row.quantity;
        if (product.container === "Renuncia") waivers += row.quantity;
      }
      const required = consumer === due || consumer === "normal";
      if (required && !baskets && !waivers && !reasons.has("unresolvedLine")) {
        reasons.add("missingChoice");
      }
      if (baskets && waivers) reasons.add("bothChoices");
      if (waivers > 1) reasons.add("reviewMultipleWaivers");
      if (baskets) counts.baskets++;
      if (waivers) counts.waivers++;
      if (waivers && !required && !reasons.has("unknownConsumer")) {
        counts.optionalWaivers++;
      }
      counts.reviewed++;
      if (reasons.size) flag(id, reasons);
      detail(reasons.size ? "check" : "ok", reasons,
        {required, baskets, waivers, consumer});
    }
    return counts;
  });
  return {swapped, weeks, findings};
}

// A restore replaces Firestore metadata. Hash persisted fields before projecting
// the report, including application timestamps and fields outside the report.
function contentHash(fields) {
  const {Timestamp, GeoPoint, DocumentReference, VectorValue} = require("@google-cloud/firestore");
  function canonical(value) {
    if (value === null || typeof value !== "object") {
      return [typeof value, Object.is(value, -0) ? "-0" : String(value)];
    }
    if (Array.isArray(value)) return ["array", value.map(canonical)];
    if (value instanceof Timestamp) return ["timestamp", value.seconds, value.nanoseconds];
    if (Buffer.isBuffer(value)) return ["bytes", value.toString("base64")];
    if (value instanceof GeoPoint) return ["point", value.latitude, value.longitude];
    if (value instanceof DocumentReference) return ["reference", value.path];
    if (VectorValue && value instanceof VectorValue) return ["vector", canonical(value.toArray())];
    if (Object.getPrototypeOf(value) !== Object.prototype && Object.getPrototypeOf(value) !== null) {
      throw new Error("Unsupported order field");
    }
    return ["map", Object.keys(value).sort().map(key => [key, canonical(value[key])])];
  }
  return digest(JSON.stringify(canonical(fields)));
}

async function snapshot(db, projectReport, {includeClose = false, readTime, transaction} = {}) {
  if (db.projectId !== project) throw new Error("Unexpected project");
  const readSnapshot = async (tx) => {
    async function read(name, ...fields) {
      let query = db.collection(root + name);
      const orderData = name === "orders" || name === "orderLines";
      if (orderData) {
        query = query.where("week", "in", includeClose ? [53, 1, 2] : [1, 2]);
      }
      const compareContent = includeClose && orderData;
      if (!compareContent) query = query.select(...fields);
      const result = await tx.get(query.limit(2001));
      if (readTime && !result.readTime.isEqual(readTime)) throw new Error("Wrong read time");
      if (result.size > 2000) throw new Error("Develop query limit exceeded");
      return new Map(result.docs.map((d) => {
        const raw = d.data();
        const projected = compareContent ? Object.fromEntries(
          fields.filter(key => Object.hasOwn(raw, key)).map(key => [key, raw[key]])) : raw;
        return [d.id, {...projected,
          ...(compareContent ? {contentHash: contentHash(raw)} : {}),
          ...(includeClose ? {version: d.updateTime.seconds * 1000000 + Math.floor(d.updateTime.nanoseconds / 1000)} : {}),
          created: d.createTime.toMillis(), updated: d.updateTime.toMillis()}];
      }));
    }
    const users = await read("users", "typeConsumer", "typeProducer", "isProducer");
    const products = await read("products", "container", "userId", ...(includeClose ? ["stock"] : []));
    const fields = ["week", "userId", "year", "isoYear"];
    const orders = await read("orders", ...fields);
    const lines = await read("orderLines", ...fields, "orderId", "productId", "quantity");
    const data = {users, products, orders, lines};
    return projectReport ? projectReport(data, tx) : data;
  };
  if (transaction) return readSnapshot(transaction);
  return db.runTransaction(readSnapshot, readTime ? {readOnly: true, readTime} : {readOnly: true});
}

module.exports = {contentHash, evaluate, fingerprint, snapshot, project, start, end, weekMs, quiet, digest};
