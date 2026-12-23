"use strict";
const {Firestore} = require("@google-cloud/firestore");
const {createHash} = require("node:crypto");
const {isDeepStrictEqual: same} = require("node:util");
const {buildLegacyOrderMigrationPlan} = require("../scripts/migrate-legacy-orders.cjs");
const {figFormat} = require("../scripts/legacy-weight.cjs");
const project = "reguerta-9f27f";
const legacy = "production/collections/";
const plus = "production/plus-collections/";
const weeks = [30, 31, 33];
const allowed = ["productId", "productName", "quantity", "priceAtOrder",
  "unitAbbreviation", "unitName", "unitPlural"];
function check(condition, reason) {
  if (!condition) throw Error(reason);
}
function cents(value) {
  check(Number.isFinite(value) && value >= 0 && Math.abs(value * 100 - Math.round(value * 100)) < 1e-6,
    "CURRENCY");
  return Math.round(value * 100);
}
// Only legacy companion lines may contain Float32 representation noise.
function legacyCents(value) {
  const rounded = Math.round(value * 100) / 100;
  check(Number.isFinite(value) && Math.abs(value - rounded) < 0.00001, "LEGACY_PRECISION");
  return cents(rounded);
}
function patchFor(a, b, projected, figId, kakiId) {
  check(weeks.includes(a.week) && b.week === a.week && b.weekKey === "2026-W" + a.week &&
    a.orderId === b.orderId && a.userId === b.userId && a.companyName === "Yemaya" &&
    b.companyName === a.companyName && b.vendorId === projected.vendorId, "REFERENCE");
  check(a.productId === figId && b.productId === kakiId && b.productName === "Kaki persimon" &&
    b.priceAtOrder === 5 && b.unitAbbreviation === "kg" && b.unitName === "kilo" &&
    b.unitPlural === "kilos" && b.quantity * 2 === a.quantity, "UNEXPECTED_TARGET");
  check(Number.isSafeInteger(a.quantity) && a.quantity > 0 && cents(a.subtotal) === 400 * a.quantity &&
    cents(b.subtotal) === cents(a.subtotal), "AMOUNT");
  const patch = Object.fromEntries(allowed.map(k => [k, projected[k]]));
  const result = {...b, ...patch};
  check(result.productId === figId && result.productName === "Higos" &&
    result.unitAbbreviation === "kg aprox." && result.quantity === a.quantity &&
    result.priceAtOrder === 4 && cents(result.quantity * result.priceAtOrder) === cents(b.subtotal),
  "PROJECTION");
  // Only compare managed sale fields. Ignore display names and generated dates.
  for (const key of Object.keys(b)) {
    check(Object.hasOwn(projected, key) && same(result[key], projected[key]), "FIELD_DRIFT");
  }
  return patch;
}

async function preview(db) {
  check(db.projectId === project, "PROJECT");
  return db.runTransaction(async tx => {
    const versions = new Map();
    function collect(docs) {
      return new Map(docs.map(d => {
        check(d.exists, "MISSING");
        versions.set(d.ref.path, [d.updateTime.seconds, d.updateTime.nanoseconds]);
        return [d.id, {id: d.id, data: d.data(), createTime: d.createTime, updateTime: d.updateTime}];
      }));
    }
    const query = async (path, fields, field, values, cap) => {
      const q = db.collection(path).where(field, "in", values).select(...fields.split(" "));
      const snap = await tx.get(q.limit(cap + 1));
      check(snap.size <= cap, "LIMIT");
      return collect(snap.docs);
    };
    const exact = async (path, ids, fields) => collect(await tx.getAll(
      ...ids.map(id => db.collection(path).doc(id)), {fieldMask: fields.split(" ")}));
    const products = [...(await query(plus + "products",
      "name companyName vendorId unitQty unitAbbreviation unitName unitPlural pricingMode price " +
      "packContainerName packContainerPlural packContainerQty packContainerAbbreviation productImageUrl isEcoBasket",
      "name", ["Higos", "Kaki persimon"], 30)).values()].filter(p => p.data.companyName === "Yemaya");
    const fig = products.find(p => figFormat(p.data) === "bulk");
    const box = products.find(p => figFormat(p.data) === "box");
    const kaki = products.find(p => p.data.name === "Kaki persimon");
    check(products.length === 3 && fig && box && kaki && kaki.data.price === 5 &&
      products.every(p => p.data.vendorId === fig.data.vendorId), "CATALOG");
    const original = (await exact(legacy + "products", [fig.id],
      "name companyName userId price container quantityWeight unity")).get(fig.id).data;
    check(original.name === "Higos" && original.companyName === "Yemaya" &&
      original.userId === fig.data.vendorId && original.price === 4 && original.container === "A granel" &&
      original.quantityWeight === 1 && original.unity === "kilo aprox.", "LEGACY_PRODUCT");
    const src = await query(legacy + "orderLines",
      "week year orderId productId quantity subtotal userId companyName productName priceAtOrder",
      "productId", [fig.id, box.id], 100);
    const dst = await query(plus + "orderlines",
      "week weekKey orderId productId quantity subtotal userId companyName vendorId productName priceAtOrder " +
      "pricingModeAtOrder unitQty unitName unitPlural unitAbbreviation packContainerName packContainerPlural " +
      "packContainerQty packContainerAbbreviation productImageUrl ecoBasketOption",
      "productId", [fig.id, box.id, kaki.id], 100);
    const excluded = [...dst.values()].filter(({data: d}) => d.productId === box.id &&
      d.weekKey === "2026-W23" && d.productName === "Spaghetti" && d.subtotal === 4);
    check(excluded.length === 1, "W23_CONTROL");
    const lines = [...src.values()].filter(s => s.data.productId === fig.id && weeks.includes(s.data.week));
    const ids = [...new Set(lines.map(s => s.data.orderId))].sort();
    check(ids.length === 10 && lines.length === 10, "COHORT");
    const headers = await exact(legacy + "orders", ids, "week year userId");
    const targets = await exact(plus + "orders", ids, "week weekKey userId total totalsByVendor");
    const all = await query(plus + "orderlines", "orderId vendorId subtotal", "orderId", ids, 300);
    const old = await query(legacy + "orderLines", "orderId subtotal", "orderId", ids, 300);
    check(all.size === old.size && [...old].every(([id, {data: d}]) =>
      all.get(id)?.data.orderId === d.orderId && cents(all.get(id).data.subtotal) === legacyCents(d.subtotal)), "SIBLINGS");
    const patches = new Map(), summary = [];
    for (const week of weeks) {
      const sourceOrderLines = lines.filter(s => s.data.week === week);
      const sourceOrders = sourceOrderLines.map(s => {
        const h = headers.get(s.data.orderId);
        const t = targets.get(h.id).data;
        check(h.data.week === week && t.week === week && t.weekKey === "2026-W" + week &&
          h.data.userId === s.data.userId && t.userId === h.data.userId &&
          s.createTime.toDate().getUTCFullYear() === 2026, "HEADER");
        // No real names are read. Only the line projection will be used.
        return {...h, data: {...h.data, name: "Preview", surname: "Only"}};
      });
      const plan = buildLegacyOrderMigrationPlan({projectId: project, weekKey: "2026-W" + week,
        sourceOrders, sourceOrderLines, products, targetOrders: [], targetOrderLines: []});
      check(!plan.blockers.length, "MIGRATION");
      const writes = plan.groups.flatMap(g => g.writes).filter(w => w.collection === "orderlines");
      let kg = 0, amount = 0, before = 0;
      for (const {id, data: a} of sourceOrderLines) {
        const b = dst.get(id)?.data, projected = writes.find(w => w.documentId === id)?.data;
        check(b && projected && !patches.has(id), "LINE");
        const patch = patchFor(a, b, projected, fig.id, kaki.id);
        patches.set(id, patch);
        kg += patch.quantity;
        amount += cents(b.subtotal);
        before += b.quantity;
      }
      summary.push([week, sourceOrderLines.length, before, kg, amount / 100]);
    }
    check(same(summary, [[30, 6, 3.5, 7, 28], [31, 2, 1, 2, 8], [33, 2, 2, 4, 16]]), "TOTALS");
    check(!patches.has(excluded[0].id) && patches.size === 10, "SCOPE");
    let total = 0;
    for (const [id, {data: header}] of targets) {
      const vendors = new Map();
      for (const [lineId, {data: d}] of all) {
        if (d.orderId !== id) continue;
        const row = {...d, ...patches.get(lineId)};
        vendors.set(row.vendorId, (vendors.get(row.vendorId) || 0) + cents(row.subtotal));
      }
      check(vendors.size === Object.keys(header.totalsByVendor).length &&
        [...vendors].every(([key, amount]) => cents(header.totalsByVendor[key]) === amount), "VENDOR_TOTAL");
      check([...vendors.values()].reduce((s, n) => s + n, 0) === cents(header.total), "ORDER_TOTAL");
      total += cents(header.total);
    }
    const fingerprint = createHash("sha256").update(JSON.stringify([
      [...versions].sort(), [...patches].sort()])).digest("hex");
    return {summary, proposed: patches.size, orders: targets.size, allLines: all.size,
      orderTotalsEUR: total / 100, excludedW23: excluded.length, fingerprint};
  }, {readOnly: true});
}
if (require.main === module) {
  check(process.argv.length === 3 && process.argv[2] === "--read-production" &&
    !process.env.FIRESTORE_EMULATOR_HOST, "SCOPE");
  const db = new Firestore({projectId: project, databaseId: "(default)"});
  preview(db).then(console.log).catch(e => {
    console.error("Preview blocked", /^[A-Z_]+$/.test(e.message) ? e.message : "READ_ERROR");
    process.exitCode = 1;
  }).finally(() => db.terminate());
}
module.exports = {patchFor};
