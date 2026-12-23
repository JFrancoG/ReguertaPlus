"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const {Firestore, Timestamp} = require("@google-cloud/firestore");
const {start, project, snapshot, fingerprint} = require("../../w53-develop/audit.cjs");
const {path, seal, unpack, reconcile, closeReference, ref} = require("../../w53-develop/close.cjs");
const {recovery, options} = require("./recovery.cjs");

const at = m => start + m * 60000;
const event = m => ({scheduleTime: new Date(at(m)).toISOString()});
const projectId = "demo-w53-recovery";
const transient = () => Object.assign(Error("unavailable"), {code: 14});

test("Madrid recovery schedule excludes other dates and delayed events", async () => {
  assert.equal(options.schedule, "25,35,45 0 4 1 *");
  assert.equal(options.timeZone, "Europe/Madrid");
  assert.equal(event(25).scheduleTime, "2027-01-03T23:25:00.000Z");
  for (const [slot, now] of [[15, 15], [20, 20], [25, 24], [25, 36], [45, 55],
    [45, 60], [45, 61], [60, 60], [45, 525645], [525645, 525645]]) {
    const job = recovery({clock: () => at(now)});
    assert.equal(await job.run(event(slot)), "outside-window");
  }
});

test("automatic W53 recovery in the local emulator", {timeout: 60000}, async t => {
  assert.equal(process.env.GCLOUD_PROJECT, projectId);
  assert.equal(process.env.FIRESTORE_EMULATOR_HOST, "127.0.0.1:18453");
  const db = new Firestore({projectId, host: process.env.FIRESTORE_EMULATOR_HOST, ssl: false});
  const root = "develop/collections/";
  const collections = ["orders", "orderLines", "users", "products"];
  const capture = async () => Promise.all(collections.map(async name =>
    (await db.collection(root + name).get()).docs.map(d => [d.id, d.data(), d.updateTime])));
  const parity = fingerprint(new Map());
  // Firestore emulator time is wall time. Preserve its timestamp equality,
  // translating creation time into the simulated January window for the checker.
  function target(name, clock) {
    const doc = db.doc(name);
    let committed;
    return {
      async get() {
        const d = await doc.get();
        if (!d.exists) return d;
        const stamp = Timestamp.fromMillis(committed);
        return {exists: true, data: () => d.data(), createTime: stamp,
          updateTime: d.createTime.isEqual(d.updateTime) ? stamp : d.updateTime};
      },
      async create(value) {
        const now = clock();
        await doc.create(value);
        committed = now;
      },
    };
  }
  try {
    const order = {week: 53, userId: "member", year: 2026};
    await db.doc(root + "orders/last").create(order);
    await db.doc(root + "orderLines/last").create({...order, productId: "basket", orderId: "last", quantity: 1});
    await db.doc(root + "products/basket").create({stock: 20, name: "Ecocesta"});
    // Freeze actual query results, then seed a separate W01 order and stock
    // movement. Never ask the emulator to serve a future historical timestamp.
    const frozen = new Map();
    for (const name of collections) {
      const result = await db.collection(root + name).get();
      frozen.set(root + name, {size: result.size, docs: result.docs});
    }
    const next = {week: 1, userId: "member", year: 2027};
    await db.doc(root + "orders/next").create(next);
    await db.doc(root + "orderLines/next").create({...next, productId: "basket", orderId: "next", quantity: 2});
    await db.doc(root + "products/basket").update({stock: 19});
    const before = await capture();
    const local = {projectId: project, collection: p => db.collection(p),
      runTransaction: (...args) => db.runTransaction(...args)};
    function readAt(ms, offset = 0) {
      assert.equal(ms, start);
      const historical = {projectId: project,
        collection: name => ({name, where() {return this;}, select() {return this;}, limit() {return this;}}),
        runTransaction(fn, opts) {
          assert.equal(opts.readOnly, true);
          assert.equal(opts.readTime.toMillis(), start);
          return fn({get: q => ({...frozen.get(q.name), readTime: Timestamp.fromMillis(ms + offset)})});
        }};
      return snapshot(historical, undefined, {includeClose: true, readTime: Timestamp.fromMillis(ms)});
    }
    const saved = seal(await readAt(start), parity);
    let now = at(15);
    const clock = () => now;
    const run = (reference, reader = readAt) => recovery({reference, readAt: reader, clock, parity});
    const main = target(path, clock);
    // Primary fails at the historical transaction, before it can create anything.
    await assert.rejects(closeReference({...local, doc: p => {
      assert.equal(p, path);
      return main;
    }, runTransaction: async () => { throw transient(); }}, now, true), /unavailable/);
    assert.equal((await main.get()).exists, false);

    await t.test("00:25 restores only the midnight state, later runs do nothing", async () => {
      now = at(25);
      assert.equal(await run(main).run(event(25)), "recovered");
      const stored = await db.doc(path).get();
      assert.deepEqual(stored.data(), saved);
      const base = unpack(saved);
      assert.equal(base.products[ref("product", "basket")], 20);
      assert.equal(Object.keys(base.lines).length, 1);
      const live = await snapshot(local, undefined, {includeClose: true});
      const report = reconcile(saved, live, Math.max(at(25), Date.now() + 3600000), parity);
      assert.equal(report.changes.length, 0);
      assert.deepEqual(report.stock.map(s => [s.netUnits, s.observed, s.expected]), [[2, 19, 18]]);
      for (const m of [35, 45]) {
        now = at(m);
        assert.equal(await run(main, assert.fail).run(event(m)), "already-present");
      }
      assert.ok(stored.updateTime.isEqual((await db.doc(path).get()).updateTime));
    });
    await t.test("transient outage at 25 and 35, recovered at 45", async () => {
      const dest = target("lab/outage", clock);
      const job = run(dest, ms => {
        if (now < at(45)) throw transient();
        return readAt(ms);
      });
      for (const m of [25, 35]) {
        now = at(m);
        await assert.rejects(job.run(event(m)), /unavailable/);
        assert.equal((await dest.get()).exists, false);
      }
      now = at(45);
      assert.equal(await job.run(event(45)), "recovered");
      assert.deepEqual((await dest.get()).data(), saved);
    });
    await t.test("wrong read time, damaged reference and expired read fail closed", async () => {
      const dest = target("lab/blocked", clock);
      now = at(45);
      await assert.rejects(run(dest, ms => readAt(ms, 1)).run(event(45)), /Wrong read time/);
      assert.equal(await run(dest, ms => { now = at(60); return readAt(ms); }).run(event(45)), "expired");
      assert.equal((await dest.get()).exists, false);
      now = at(45);
      await dest.create({...saved, sha256: "invalid"});
      await assert.rejects(run(dest).run(event(45)), /SHA256_INVALIDO/);
      assert.equal((await dest.get()).data().sha256, "invalid");
    });
    await t.test("simultaneous runs create one reference and a lost acknowledgement is safe", async () => {
      now = at(25);
      const dest = target("lab/race", clock);
      const job = run(dest);
      const results = await Promise.all([job.run(event(25)), job.run(event(25))]);
      assert.equal(results.filter(x => x === "recovered").length, 1);
      assert.deepEqual((await dest.get()).data(), saved);
      const lost = target("lab/lost", clock);
      const uncertain = {...lost, async create(value) { await lost.create(value); throw transient(); }};
      assert.equal(await run(uncertain).run(event(25)), "confirmed-after-error");
      assert.deepEqual((await lost.get()).data(), saved);
    });
    await t.test("persistent failures leave no reference and do not substitute current data", async () => {
      const dest = target("lab/absent", clock);
      const job = run(dest, async () => { throw transient(); });
      for (const m of [25, 35, 45]) {
        now = at(m);
        await assert.rejects(job.run(event(m)), /unavailable/);
      }
      now = at(60);
      assert.equal(await job.run(event(45)), "outside-window");
      assert.equal((await dest.get()).exists, false);
    });
    await t.test("a different winner stays untouched and is reported as a conflict", async () => {
      now = at(35);
      const dest = target("lab/conflict", clock);
      const other = await readAt(start);
      other.products.get("basket").stock = 13;
      const different = seal(other, parity);
      const racing = {...dest, async create(value) {
        await dest.create(different);
        await dest.create(value);
      }};
      await assert.rejects(run(racing).run(event(35)), /Conflicting W53 snapshot/);
      assert.deepEqual((await dest.get()).data(), different);
    });
    await t.test("malformed history is rejected before creating a document", async () => {
      now = at(25);
      const dest = target("lab/invalid", clock);
      const bad = await readAt(start);
      bad.products.get("basket").stock = -1;
      await assert.rejects(run(dest, () => bad).run(event(25)), /REVISAR_SALDOS/);
      assert.equal((await dest.get()).exists, false);
    });
    assert.deepEqual(await capture(), before);
    assert.equal((await db.collection(path + "/adjustments").get()).size, 0);
  } finally {
    await db.terminate();
  }
});
