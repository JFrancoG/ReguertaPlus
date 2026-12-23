"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const {initializeApp, deleteApp} = require("firebase-admin/app");
const {getFirestore} = require("firebase-admin/firestore");
const {runLegacyOrderMigration} = require("../scripts/migrate-legacy-orders.cjs");
const {preview} = require("../w53-production/archive.cjs");

// Reproduce the stale alias with synthetic keys occupying an old candidate pair.
const figs = "3LdNWBheI22Zqzv7wumo", kaki = "WbxQuHm6JBqrHrqptVvm";
const companyName = "Yemaya";
const products = new Map([
  ["fig-box", ["Higos", 2, "g"]],
  [figs, ["Higos", 4, "kg aprox."]],
  [kaki, ["Kaki persimon", 5, "kg"]],
  ["potato-half", ["Patata peq. Guarnición ", 0.5, "g"]],
  ["potato", ["Patata peq. Guarnición", 1, "kg"]],
].map(([id, [name, price, unit]]) => [id, {
  name, price, companyName, vendorId: "vendor", pricingMode: id === "fig-box" ? "fixed" : "weight", isEcoBasket: false,
  packContainerName: id === "fig-box" ? "Caja" : "A granel", packContainerQty: 1, unitName: unit, unitPlural: unit,
  unitAbbreviation: unit, unitQty: unit === "g" ? 500 : 1, stockQty: 12,
}]));
// Original packs, historical amount, output SKU, sale units and price per unit.
const rows = [
  ["fig-box", 3, 6, "fig-box", 3, 2], [figs, 1, 4, figs, 1, 4],
  ["potato-half", 1, 0.5, "potato", 0.5, 1], ["potato", 2, 2, "potato", 2, 1],
  [kaki, 1, 5, kaki, 1, 5],
];

test("W53 historical evidence retains both formats and rejects a fig-to-kaki substitution", () => {
  const t = Date.parse("2026-01-03T10:00Z");
  const order = {week: 1, userId: "buyer", created: t, updated: t};
  const data = {users: new Map(), products: new Map([["other", {stock: 1}]]),
    orders: new Map([["o", order]]), lines: new Map()};
  const target = {...order, weekKey: "2026-W01"};
  const plus = {products, orders: new Map([["o", target]]), lines: new Map()};
  for (const [productId, quantity, , canonical, units] of rows) {
    data.lines.set(productId, {...order, orderId: "o", productId, quantity});
    plus.lines.set(productId, {...target, orderId: "o", productId: canonical, quantity: units});
  }
  const {stats, quantities} = preview(data, plus);
  assert.equal(stats.validated, "OK");
  assert.equal(stats.lines, 5);
  assert.deepEqual([...quantities], [["fig-box", 3], [figs, 1], ["potato", 2.5], [kaki, 1]]);
  plus.lines.get(figs).productId = kaki;
  assert.equal(preview(data, plus).stats.validated, "REVISAR_LINEAS");
});

test("isolated weekly migration preserves keys, amounts, quantities and source versions", async () => {
  const projectId = "demo-reguerta-hu086-order-migration";
  assert.equal(process.env.FIRESTORE_EMULATOR_HOST, "127.0.0.1:18453");
  assert.equal(process.env.GCLOUD_PROJECT, projectId);
  const app = initializeApp({projectId}, "yemaya-lab");
  const firestore = getFirestore(app);
  try {
    const src = "production/collections/", catalog = "production/plus-collections/products/";
    const dst = "develop/plus-collections/";
    const seed = firestore.batch();
    const order = {week: 28, year: 2026, userId: "buyer"};
    seed.create(firestore.doc(src + "orders/o"), {...order, name: "Test", surname: "Member"});
    for (const [id, product] of products) seed.create(firestore.doc(catalog + id), product);
    rows.forEach(([productId, quantity, subtotal], i) => {
      seed.create(firestore.doc(src + "orderLines/l" + i),
        {...order, orderId: "o", companyName, productId, quantity, subtotal});
    });
    await seed.commit();
    const controls = () => Promise.all([src + "orders", src + "orderLines", catalog.slice(0, -1)]
      .map(async path => (await firestore.collection(path).get()).docs.map(d => [d.id, d.data(), d.updateTime])));
    const before = await controls();
    const run = (expectedPlanDigest = null) => runLegacyOrderMigration({
      projectId, targetEnvironment: "develop", weekKey: "2026-W28",
      apply: !!expectedPlanDigest, expectedPlanDigest,
    }, {firestore});
    const dry = await run();
    assert.deepEqual(dry.blockers, []);
    assert.equal(dry.counts.plannedWrites, 6);
    const applied = await run(dry.planDigest);
    assert.equal(applied.appliedWrites, 6);
    assert.equal(applied.readBack.counts.plannedWrites, 0);
    const migrated = await firestore.doc(dst + "orders/o").get();
    assert.equal(migrated.get("total"), 17.5);
    assert.deepEqual(migrated.get("totalsByVendor"), {vendor: 17.5});
    const lines = await firestore.collection(dst + "orderlines").get();
    assert.equal(lines.size, 5);
    for (const [i, [, , subtotal, productId, units, price]] of rows.entries()) {
      const row = lines.docs.find(d => d.id === "l" + i).data();
      assert.equal(row.pricingModeAtOrder, products.get(productId).pricingMode);
      assert.equal(row.packContainerName, products.get(productId).packContainerName);
      assert.deepEqual([row.orderId, row.userId, row.weekKey, row.vendorId, row.productId,
        row.quantity, row.subtotal, row.priceAtOrder, row.unitAbbreviation],
      ["o", "buyer", "2026-W28", "vendor", productId, units, subtotal, price, products.get(productId).unitAbbreviation]);
    }
    const replay = await run();
    assert.deepEqual(replay.blockers, []);
    assert.equal(replay.counts.plannedWrites, 0);
    assert.deepEqual(await controls(), before);
  } finally { await deleteApp(app); }
});

const {buildLegacyOrderMigrationPlan} = require("../scripts/migrate-legacy-orders.cjs");
const {isDeepStrictEqual} = require("node:util");
const labProject = "demo-reguerta-hu086-order-migration";
const fixed = {name: "Member", surname: "Fixture", year: 2026};
const inventory = [...products].map(([id, data]) => ({id, data}));
function projectWeek(week, sourceOrders, sourceOrderLines) {
  return buildLegacyOrderMigrationPlan({
    projectId: labProject, targetEnvironment: "develop", weekKey: "2026-W" + week,
    products: inventory, sourceOrders, sourceOrderLines, targetOrders: [], targetOrderLines: [],
  });
}

test("a reused ID, a stale label or a mismatched fig amount requires review", () => {
  const order = {week: 30, userId: "buyer", ...fixed};
  for (const change of [{productName: "Spaghetti"}, {subtotal: 4}, {priceAtOrder: 4},
    {companyName: "Other"}]) {
    const plan = projectWeek(30, [{id: "o", data: order}], [{id: "l", data: {
      ...order, orderId: "o", companyName, productId: "fig-box", quantity: 1, subtotal: 2, ...change,
    }}]);
    assert.deepEqual(plan.blockers, [{code: "ambiguous-fig-history", count: 1}]);
    assert.equal(plan.counts.plannedWrites, 0);
  }
  assert.throws(() => projectWeek(23, [], []), /week/);
});

// Synthetic allocations reproduce the audited weekly counts, kilograms and euros.
// The test has no live execution mode or user-supplied paths.
const allocation = [[30, [2, 1, 1, 1, 1, 1]], [31, [1, 1]], [33, [2, 2]]];
const fields = ["productId", "productName", "quantity", "priceAtOrder", "pricingModeAtOrder",
  "unitName", "unitPlural", "unitQty", "unitAbbreviation", "packContainerName", "packContainerQty",
  "productImageUrl"];

function fixtureRows() {
  const cases = [];
  for (const [week, units] of allocation) {
    const orders = units.map((quantity, i) => ({id: "order-" + week + "-" + i,
      data: {...fixed, week, userId: "member-" + i}}));
    const lines = orders.map(({id, data}, i) => ({id: "line-" + id, data: {
      week, year: 2026, orderId: id, userId: data.userId, productId: figs,
      companyName, quantity: units[i], subtotal: 4 * units[i],
    }}));
    const plan = projectWeek(week, orders, lines);
    assert.deepEqual(plan.blockers, []);
    const writes = plan.groups.flatMap(g => g.writes);
    for (const line of lines) {
      const expected = writes.find(w => w.collection === "orderlines" && w.documentId === line.id).data;
      assert.equal(expected.productId, figs);
      assert.equal(expected.quantity, line.data.quantity);
      assert.equal(expected.priceAtOrder, 4);
      assert.equal(expected.subtotal, line.data.subtotal);
      const old = {...expected, productId: kaki, productName: "Kaki persimon",
        priceAtOrder: 5, quantity: expected.quantity / 2, unitName: "kg", unitPlural: "kg",
        unitAbbreviation: "kg", productImageUrl: "https://example.test/kaki.jpg"};
      cases.push({id: line.id, source: line.data, old, expected});
    }
  }
  return cases;
}

async function repair(db, cases, apply) {
  assert.equal(process.env.FIRESTORE_EMULATOR_HOST, "127.0.0.1:18453");
  assert.equal(db.projectId, labProject);
  assert.equal(cases.length, 10);
  return db.runTransaction(async tx => {
    const pending = [];
    for (const {id, source, old, expected} of cases) {
      const original = await tx.get(db.doc("legacyLines/" + id));
      const target = await tx.get(db.doc("plusLines/" + id));
      const row = target.data();
      assert.deepEqual(original.data(), source);
      for (const key of ["orderId", "userId", "week", "subtotal"]) assert.equal(row[key], source[key]);
      assert.equal(row.vendorId, expected.vendorId);
      assert.equal(row.weekKey, expected.weekKey);
      const patch = Object.fromEntries(fields.map(k => [k, expected[k]]));
      if (fields.every(k => isDeepStrictEqual(row[k], patch[k]))) continue;
      assert.ok(fields.every(k => isDeepStrictEqual(row[k], old[k])), "unexpected target");
      pending.push([target.ref, patch]);
    }
    assert.ok([0, 10].includes(pending.length), "partial repair");
    if (apply) for (const [ref, patch] of pending) tx.update(ref, patch);
    return pending.length;
  });
}

test("repair ten misclassified lines atomically, retaining amounts, references and unrelated records", async () => {
  assert.equal(process.env.GCLOUD_PROJECT, labProject);
  assert.equal(process.env.FIRESTORE_EMULATOR_HOST, "127.0.0.1:18453");
  const app = initializeApp({projectId: labProject}, "yemaya-repair");
  const db = getFirestore(app);
  try {
    const cases = fixtureRows();
    const seed = db.batch();
    for (const {id, source, old} of cases) {
      seed.create(db.doc("legacyLines/" + id), source);
      seed.create(db.doc("plusLines/" + id), {...old, preserved: "unchanged"});
      seed.create(db.doc("headers/" + source.orderId), {total: source.subtotal, userId: source.userId});
    }
    seed.create(db.doc("plusLines/week23"), {productName: "Spaghetti", weekKey: "2026-W23",
      productId: "fig-box", quantity: 1, subtotal: 4});
    seed.create(db.doc("plusLines/real-kaki"), {productId: kaki, productName: "Kaki persimon",
      weekKey: "2026-W30", quantity: 1, subtotal: 5});
    for (const [id, item] of products) seed.create(db.doc("catalog/" + id), item);
    await seed.commit();
    const snapshot = async () => (await Promise.all(["legacyLines", "headers", "catalog", "plusLines"]
      .map(async name => (await db.collection(name).get()).docs.map(d => [d.ref.path, d.data(), d.updateTime])))).flat();
    const before = await snapshot();
    assert.equal(await repair(db, cases, false), 10);
    const bad = structuredClone(cases);
    bad[9].old.priceAtOrder = 6;
    await assert.rejects(repair(db, bad, true), /unexpected target/);
    assert.deepEqual(await snapshot(), before);
    assert.equal(await repair(db, cases, true), 10);
    const after = await snapshot();
    const changed = after.filter((v, i) => !isDeepStrictEqual(v, before[i]));
    assert.equal(changed.length, 10);
    for (const {id, expected} of cases) {
      const [, actual] = changed.find(([path]) => path === "plusLines/" + id);
      assert.deepEqual(actual, {...expected, preserved: "unchanged",
        createdAt: actual.createdAt, updatedAt: actual.updatedAt});
      const prior = before.find(([path]) => path === "plusLines/" + id)[1];
      assert.deepEqual([actual.createdAt, actual.updatedAt], [prior.createdAt, prior.updatedAt]);
    }
    for (const [week, count, kg, euros] of [[30, 6, 7, 28], [31, 2, 2, 8], [33, 2, 4, 16]]) {
      const rows = changed.map(([, row]) => row).filter(r => r.week === week);
      assert.equal(rows.length, count);
      assert.equal(rows.reduce((s, r) => s + r.quantity, 0), kg);
      assert.equal(rows.reduce((s, r) => s + r.subtotal, 0), euros);
    }
    assert.equal(await repair(db, cases, true), 0);
    assert.deepEqual(await snapshot(), after);
  } finally { await deleteApp(app); }
});
