"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const {Firestore, Timestamp} = require("@google-cloud/firestore");
const {fixture} = require("../test/w53-recovery-lab/fixture.cjs");
const {project, start, snapshot, digest} = require("../w53-develop/audit.cjs");
const {seal, path, unpack} = require("../w53-develop/close.cjs");
const {validate} = require("../w53-watch/validate.cjs");
const {plan, roots, simulate} = require("./plan.cjs");
const {rotate, receipt, prepare, inWindow} = require("./rotate.cjs");
const {read, verify, rehearsal} = require("../w53-rotation-check/verify.cjs");
const time = m => start + m * 60000 + 4900;
const event = m => ({scheduleTime: new Date(time(m)).toISOString()});
const stamp = Timestamp.fromMillis(time(15));
const closed = value => ({exists: true, createTime: stamp, updateTime: stamp, data: () => value});

test("only scheduled slots after verification, including recovery offsets", () => {
  for (const m of [22, 30, 40, 50]) assert.ok(inWindow(event(m), time(m)));
  for (const m of [-1, 15, 20, 25, 45, 59, 60, 525622]) assert.ok(!inWindow(event(m), time(m)));
  assert.ok(!inWindow(event(22), time(30)));
});

test("inconsistent cohort, projection or receipt cannot flip any profile", () => {
  const {maps, expected, data} = fixture();
  const doc = closed(seal(data, expected));
  const {result, next} = simulate(maps, expected);
  assert.equal(result.patches.length, 30);
  assert.equal(next[0].get("u6").typeProducer, "compras");
  assert.equal(next[2].get("u6").ecoCommitment.parity, "even");
  assert.equal(next[1].get("u0").ecoCommitment.parity, "odd");
  assert.equal(next[2].get("u8").producerParity, "odd");
  assert.deepEqual(next[1].get("inactive"), maps[1].get("inactive"));
  assert.throws(() => prepare(doc, data, next, null, time(30), expected), /WITHOUT_RECEIPT/);
  assert.throws(() => prepare(doc, data, maps, {}, time(30), expected), /RECEIPT_DRIFT/);
  for (const change of [m => m[2].delete("u8"), m => m[1].get("u8").producerParity = "odd",
    m => m[0].get("u3").typeConsumer = "par", m => m[1].get("u6").isActive = false]) {
    const copy = structuredClone(maps);
    change(copy);
    assert.throws(() => plan(copy, expected));
  }
});

test("archived missing products require matching line and order from the 2025 import", () => {
  const {data, expected} = fixture();
  const t = Date.parse("2025-03-26T14:00:00Z");
  const order = {week: 2, created: t, updated: t, userId: "u"};
  data.orders.set("o", order);
  const line = {...order, productId: "absent", quantity: 1, orderId: "o"};
  data.lines.set("l", line);
  const check = () => validate(closed(seal(data, expected)));
  assert.equal(check(), "OK");
  assert.equal(Object.keys(unpack(seal(data, expected)).lines).length, 1);
  for (const edit of [{updated: time(1)}, {isoYear: 2027}, {week: 53}, {userId: "other"},
    {orderId: "unknown"}, {quantity: -1}]) {
    data.lines.set("l", {...line, ...edit});
    assert.equal(check(), "REVISAR_LINEAS");
  }
  data.lines.set("l", line);
  order.updated = time(1);
  assert.equal(check(), "REVISAR_LINEAS");
});

test("missing or damaged close, late edits and stock mismatch prevent rotation", () => {
  const {maps, data, expected} = fixture();
  const saved = seal(data, expected);
  const run = doc => prepare(doc, data, maps, null, time(22), expected);
  assert.throws(() => run({exists: false}), /FALTA_REFERENCIA/);
  assert.throws(() => run(closed({...saved, sha256: digest("bad")})), /SHA256/);
  data.products.get("p").stock--;
  assert.throws(() => run(closed(saved)), /REVIEW_CLOSE/);
  data.products.get("p").stock++;
  data.orders.set("late", {week: 53, created: time(1), updated: time(1)});
  assert.throws(() => run(closed(saved)), /REVIEW_CLOSE/);
});

test("Firestore swaps 30 fields atomically once, including recovered closes", {timeout: 60000}, async () => {
  const id = "demo-w53-rotation";
  assert.equal(process.env.GCLOUD_PROJECT, id);
  assert.equal(process.env.FIRESTORE_EMULATOR_HOST, "127.0.0.1:18453");
  const local = new Firestore({projectId: id, host: process.env.FIRESTORE_EMULATOR_HOST, ssl: false});
  const db = {projectId: project, collection: p => local.collection(p), doc: p => local.doc(p),
    runTransaction: (...args) => local.runTransaction(...args)};
  const {maps, expected} = fixture();
  const {next} = simulate(maps, expected);
  const product = local.doc("develop/collections/products/p");
  const order = local.doc("develop/collections/orders/o");
  const line = local.doc("develop/collections/orderLines/l");
  const controls = async () => (await local.getAll(product, order, line)).map(d => [d.data(), d.updateTime]);
  const checkMaps = async expectedMaps => {
    for (const [i, root] of roots.entries()) {
      const records = await local.collection(root).get();
      assert.deepEqual(new Map(records.docs.map(d => [d.id, d.data()])), expectedMaps[i]);
    }
  };
  const run = (m, store = db) => rotate(store, event(m), () => time(m), expected, doc =>
    doc.exists ? {...closed(doc.data()), createTime: Timestamp.fromMillis(time(35)),
      updateTime: Timestamp.fromMillis(time(35))} : doc);
  try {
    const seed = local.batch();
    for (const [i, root] of roots.entries()) {
      for (const [key, value] of maps[i]) seed.create(local.collection(root).doc(key), value);
    }
    seed.create(product, {stock: 20});
    seed.create(order, {week: 2, userId: "u1"});
    seed.create(line, {week: 2, userId: "u1", productId: "p", orderId: "o", quantity: 1});
    await seed.commit();
    const before = await controls();
    assert.equal(await run(22), "waiting-for-close");
    assert.equal(await run(30), "waiting-for-close");
    await checkMaps(maps);
    const pins = {...simulate(maps, expected).result, expected};
    const preview = await read(db);
    assert.deepEqual(rehearsal(preview, pins), {consumers: 8, producers: 2, active: 43});
    assert.throws(() => verify(preview, time(55), pins), /FALTA_REFERENCIA/);
    const saved = seal(await snapshot(db, undefined, {includeClose: true}), expected);
    await db.doc(path).create(saved);
    const fail = {...db, runTransaction: fn => local.runTransaction(tx => {
      tx.create = () => { throw Error("receipt unavailable"); };
      return fn(tx);
    })};
    await assert.rejects(run(40, fail), /receipt unavailable/);
    await checkMaps(maps);
    assert.equal((await db.doc(receipt).get()).exists, false);
    assert.deepEqual((await Promise.all([run(40), run(40)])).sort(), ["already-applied", "applied"]);
    await checkMaps(next);
    const record = await db.doc(receipt).get();
    assert.equal(record.get("baseline"), saved.sha256);
    assert.equal(await run(50), "already-applied");
    assert.ok(record.updateTime.isEqual((await db.doc(receipt).get()).updateTime));
    assert.deepEqual((await db.doc(path).get()).data(), saved);
    const state = await read(db);
    const commit = Timestamp.fromMillis(time(40));
    assert.ok(Math.abs(record.createTime.toMillis() - record.get("committedAt").toMillis()) < 5000);
    const doc = {ref: record.ref, createTime: commit, updateTime: commit,
      data: () => ({...record.data(), committedAt: Timestamp.fromMillis(time(40) - 25)})};
    // Shift only emulator timestamp metadata to the January test clock.
    const input = {...state, close: closed(state.close.data()), receipts: [doc]};
    const runCheck = overrides => verify({...input, ...overrides}, time(55), pins);
    assert.deepEqual(runCheck({}), {consumers: 8, producers: 2, active: 43});
    for (const receipts of [[], [doc, doc], [{...doc, updateTime: stamp}],
      [{...doc, ref: {path: "wrong"}}]]) assert.throws(() => runCheck({receipts}), /RECEIPT/);
    for (const key of ["baseline", "before", "after", "consumers", "producers", "committedAt"]) {
      assert.throws(() => runCheck({receipts: [{...doc, data: () => ({...doc.data(), [key]: null})}]}),
        /RECEIPT_/);
    }
    for (let i = 0; i < 3; i++) {
      const altered = structuredClone(state.maps);
      altered[i].set("u0", maps[i].get("u0"));
      assert.throws(() => runCheck({maps: altered}));
    }
    const drift = structuredClone(state.data);
    drift.products.get("p").stock++;
    assert.throws(() => runCheck({data: drift}), /RECONCILIATION/);
    await checkMaps(next);
    assert.deepEqual(await controls(), before);
  } finally { await local.terminate(); }
});
