"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const {Firestore, Timestamp} = require("@google-cloud/firestore");
const {mailbox} = require("./w53-production-notices.cjs");
const {fixture} = require("./w53-production-users.cjs");
const {sample} = require("./w53-production-orders.cjs");
const {start} = require("../w53-develop/audit.cjs");
const {plan, legacy, plus, audit} = require("../scripts/w53-parity.cjs");
const {directory, simulate} = require("../w53-production/directory-preview.cjs");
const {inventory, projectSwap, verifyProfiles} = require("../w53-production/rotation.cjs");
const {run, path, receipt} = require("../w53-production/workflow.cjs");
const {readSnapshot} = require("../w53-production/preview.cjs");
const stamp = (t) => Timestamp.fromMillis(t);
const left = "production/collections/",
  right = "production/plus-collections/";
const host = "127.0.0.1:18453";

function seedData() {
  const [a, b] = fixture();
  for (const [id, row] of b) row.name = id;
  Object.assign(b.get("u9"), {roles: ["member", "admin"]});
  const {desired} = simulate(a, b, new Map());
  const {data, plus: archive} = sample();
  for (const id of ["half", "kg"])
    Object.assign(archive.products.get(id), {
      name: "Patata peq. guarnición",
      companyName: "Yemaya",
      packContainerName: "A granel",
      price: id === "half" ? 0.5 : 1,
    });
  // The missing half-kilo SKU and two mapped pairs reproduce the three mergers.
  const halves = ["3LdNWBheI22Zqzv7wumo", "o5P60R7CosF0AeVHT7qN"];
  const kilos = ["WbxQuHm6JBqrHrqptVvm", "p3MPemhBg7RFw4agiVSJ"];
  for (const [i, half] of halves.entries()) {
    const kg = kilos[i];
    data.products.set(half, {stock: 10, quantityWeight: 500, unity: "gramos", userId: "u8"});
    data.products.set(kg, {stock: 30, quantityWeight: 1, unity: "kilo", userId: "u8"});
    archive.products.set(half, {pricingMode: "weight", unitQty: 500, unitAbbreviation: "g", vendorId: "v"});
    archive.products.set(kg, {pricingMode: "weight", unitQty: 1, unitAbbreviation: "kg", vendorId: "v"});
  }
  const whole = ["kg", ...kilos, ...Array.from({length: 33}, (_, i) => "p" + i)];
  for (let i = 0; i < 33; i++) {
    data.products.set("p" + i, {stock: 12});
    archive.products.set("p" + i, {pricingMode: "fixed"});
  }
  for (let i = 0; i < 250; i++) {
    const orderId = "more" + (i % 33),
      l = "more" + i;
    const o = {week: 2, userId: "u3"},
      target = {...o, weekKey: "2026-W02"};
    const productId = i < 26 ? halves[i % 2] : whole[i % 36];
    data.orders.set(orderId, o);
    archive.orders.set(orderId, target);
    data.lines.set(l, {...o, orderId, productId, quantity: 1});
    archive.lines.set(l, {
      ...target,
      orderId,
      productId: i < 26 ? kilos[i % 2] : productId,
      quantity: i < 26 ? 0.5 : 1,
    });
  }
  for (const [i, container] of ["Compromiso", "Renuncia"].entries()) {
    const o = {week: 53, year: 2026, userId: "u" + (i + 3)},
      id = "current" + i;
    data.products.set(id, {container, stock: 20, userId: "u8"});
    data.orders.set(id, o);
    data.lines.set(id, {...o, orderId: id, productId: id, quantity: 1});
  }
  return new Map([
    [legacy, a],
    [plus, b],
    [directory, desired],
    [left + "products", data.products],
    [left + "orders", data.orders],
    [left + "orderLines", data.lines],
    [right + "products", archive.products],
    [right + "orders", archive.orders],
    [right + "orderlines", archive.lines],
  ]);
}

async function scenario(local, id, first) {
  const prefix = "cases/" + id + "/";
  const doc = (p) => local.doc(prefix + p),
    collection = (p) => local.collection(prefix + p);
  const rows = seedData(),
    pin = plan(rows.get(legacy), rows.get(plus)).digest;
  for (const [root, map] of rows) {
    const batch = local.batch();
    for (const [key, value] of map)
      batch.create(
        collection(root).doc(key),
        root === plus && key === "u9"
          ? {...value, authUid: "admin", normalizedEmail: "admin@example.invalid"}
          : value,
      );
    await batch.commit();
  }
  await doc(right + "authLinks/admin").create({memberId: "u9"});
  const controls = () =>
    Promise.all(
      [...rows.keys()]
        .slice(3)
        .map(async (p) =>
          (await collection(p).get()).docs.map((d) => [d.id, d.updateTime.toMillis(), d.data()]),
        ),
    );
  const before = await controls();
  let slot = 0,
    captureAt,
    freeze = false,
    fault;
  const clock = () => start + slot * 60000 + 1000,
    frozen = [],
    attempts = [];
  // Replay the frozen midnight queries and adapt fixture times. Inject faults
  // on reads only. All writes and independent reads target loopback Firestore.
  const db = {
    projectId: local.projectId,
    doc,
    collection,
    runTransaction: (fn, opts) => {
      const past = opts?.readTime;
      if (past) {
        assert.equal(past.toMillis(), start);
        assert.equal(opts.readOnly, true);
        attempts.push(slot);
        if (slot < first) throw Error("OUTAGE");
      }
      return local.runTransaction(
        async (tx) => {
          let n = 0;
          const wrapped = {
            getAll: (...args) => tx.getAll(...args),
            get: async (q) => {
              if (past) return frozen[n++];
              const s = await tx.get(q);
              if (!s.docs) {
                if (q.path === doc(path).path && s.exists) {
                  const t = stamp(start + captureAt * 60000);
                  return {
                    exists: true,
                    data: () => s.data(),
                    createTime: t,
                    updateTime: fault !== "tamper" && s.createTime.isEqual(s.updateTime) ? t : s.updateTime,
                  };
                }
                return s;
              }
              const docs = s.docs.map((d) => {
                const v = d.data();
                if (fault === "directory" && d.id === "u1" && v.userId === "u1")
                  v.ecoCommitment.parity = "odd";
                if (fault === "wrongProducer" && d.id === "current0" && v.stock) v.userId = "u7";
                if (fault === "stock" && d.id === "current0" && v.stock) v.stock--;
                if (fault === "archive" && d.id === "l0" && v.weekKey) v.quantity++;
                if (fault === "header" && d.id === "current0" && v.week === 53 && !v.orderId)
                  v.extra = "late";
                if (fault === "line" && d.id === "current0" && v.orderId) v.quantity++;
                if (fault === "empty" && d.id === "current0" && v.orderId) return null;
                if (!v.week)
                  return {id: d.id, data: () => v, createTime: d.createTime, updateTime: d.updateTime};
                const t = stamp(
                  v.week === 53
                    ? start - 3600000
                    : Date.parse(v.week === 1 ? "2026-01-03T12:00Z" : "2026-01-10T12:00Z"),
                );
                return {id: d.id, data: () => v, createTime: t, updateTime: t};
              });
              const result = {docs: docs.filter(Boolean), size: s.size, readTime: stamp(start)};
              if (freeze) frozen.push(result);
              return result;
            },
            set: (r, p) => tx.set(r, p),
            update: (r, p) => tx.update(r, p),
            create: (r, p) => {
              if (fault === "abort") throw Error("ABORT");
              tx.create(r, p);
            },
          };
          return fn(wrapped);
        },
        past ? {readOnly: true} : opts,
      );
    },
  };
  freeze = true;
  const summary = await db.runTransaction(
    async (tx) => {
      const scan = await readSnapshot(tx, db);
      const maps = await inventory(tx, db);
      assert.throws(() => projectSwap(maps), /NOT_APPROVED/);
      const proposed = projectSwap(maps, pin);
      assert.equal(proposed.patches.length, 27);
      return scan.stats;
    },
    {readOnly: true},
  );
  freeze = false;
  assert.equal(summary.orders, 55);
  assert.equal(summary.matched, 286);
  assert.equal(summary.converted, 30);
  assert.equal(summary.recognized, 36);
  assert.equal(summary.w53, 2);
  assert.equal((await audit(db)).directoryMatching, 9);
  const box = mailbox();
  async function fire(kind, m, sink = box) {
    slot = m;
    if (["close", "recover"].includes(kind) && slot >= first && !captureAt) captureAt = m;
    try {
      const status = await run(db, kind, {scheduleTime: new Date(clock()).toISOString()}, clock, pin);
      sink.send(kind, m, status);
      return status;
    } catch (error) {
      sink.send(kind, m, "blocked");
      throw error;
    }
  }
  await assert.rejects(run({...db, projectId: "unrelated"}, "rotate", {}, clock, pin), /PROJECT/);
  assert.equal(await fire("rotate", 0), "outside-window");
  if (first > 15) {
    await assert.rejects(fire("close", 15), /OUTAGE/);
    assert.equal(await fire("verify", 20), "missing");
    assert.equal(await fire("rotate", 22), "missing");
    for (const m of [25, 35, 45]) {
      if (m >= first) break;
      await assert.rejects(fire("recover", m), /OUTAGE/);
      assert.equal(await fire("rotate", m + 5), "missing");
    }
    if (first > 45) {
      assert.equal(await fire("confirm", 55), "missing");
      assert.equal((await doc(path).get()).exists, false);
      assert.equal((await doc(receipt).get()).exists, false);
      assert.deepEqual(await controls(), before);
      assert.deepEqual(attempts, [15, 25, 35, 45]);
      await box.backup();
      assert.deepEqual(box.codes(), ["CLOSE_REVIEW", "RECOVERY_FAILED", "ROTATION_FAILED"]);
      return;
    }
    if (id === "late-header") {
      fault = "header";
      await assert.rejects(fire("recover", first), /REVIEW_CLOSE/);
      assert.equal((await doc(path).get()).exists, true);
      assert.equal((await doc(receipt).get()).exists, false);
      fault = null;
      assert.equal(await fire("recover", first), "verified");
    } else assert.equal(await fire("recover", first), "recovered");
  } else {
    assert.equal(await fire("close", 15), "captured");
    assert.equal(await fire("verify", 20), "verified");
  }
  const baseline = await doc(path).get();
  const when = first === 15 ? 22 : first + 5;
  if (first === 15) {
    for (const [issue, reason] of [
      ["directory", /DIRECTORY_DRIFT/],
      ["stock", /REVIEW_CLOSE/],
      ["tamper", /INVALID_CLOSE/],
      ["wrongProducer", /REVIEW_CLOSE/],
      ["archive", /HISTORY/],
      ["header", /REVIEW_CLOSE/],
      ["line", /REVIEW_CLOSE/],
    ]) {
      fault = issue;
      await assert.rejects(fire("rotate", when), reason);
      assert.equal((await doc(receipt).get()).exists, false);
    }
    fault = null;
    const missing = mailbox();
    assert.equal(await fire("confirm", 55, missing), "missing-rotation");
    await missing.backup();
    assert.deepEqual(missing.codes(), ["ROTATION_FAILED"]);
    fault = "abort";
    await assert.rejects(fire("rotate", when), /ABORT/);
    assert.equal((await doc(receipt).get()).exists, false);
    assert.equal((await audit(db)).directoryMatching, 9);
    fault = null;
  }
  assert.equal(await fire("rotate", when), "applied");
  const post = await db.runTransaction((tx) => inventory(tx, db), {readOnly: true});
  const result = verifyProfiles(post, true);
  assert.deepEqual([result.counts.par, result.counts.impar, result.counts.managers], [4, 3, 2]);
  assert.equal((await audit(db, true)).directoryMatching, 9);
  for (const [i, root] of [legacy, plus, directory].entries()) {
    const ids = [...rows.get(root)]
      .filter(([k, v]) => !require("node:util").isDeepStrictEqual(v, post[i].get(k)))
      .map(([k]) => k);
    assert.deepEqual(
      ids,
      Array.from({length: 9}, (_, j) => "u" + j),
    );
  }
  assert.equal(await fire("rotate", when), "already-applied");
  if (first === 15) assert.equal(await fire("recover", 25), "already-applied");
  // Verify a lost confirmation without changing the successful trace.
  const lost = mailbox();
  await lost.backup(async () => ({entries: box.logs}));
  assert.deepEqual(lost.codes(), ["BACKUP_FAILED"]);
  assert.equal(await fire("confirm", 55), "already-applied");
  await box.backup();
  const expected =
    first === 15 ? ["CLOSE_OK"] : ["CLOSE_REVIEW", id === "late-header" ? "RECOVERY_FAILED" : "RECOVERED"];
  assert.deepEqual(box.codes(), [...expected, "ROTATION_OK"]);
  assert.equal(await fire("recover", 60), "outside-window");
  if (first === 15) {
    const membership = () =>
      Promise.all(
        [legacy, plus, directory, right + "authLinks"].map(async (root) =>
          (await collection(root).get()).docs.map((d) => [
            d.id,
            [d.updateTime.seconds, d.updateTime.nanoseconds],
            d.data(),
          ]),
        ),
      );
    const permissions = await membership();
    await require("./w53-production-portal.cjs").exercise(
      {...db, getAll: (...args) => local.getAll(...args)},
      pin,
      (issue) => {
        fault = issue;
      },
    );
    assert.deepEqual(await membership(), permissions);
  }
  assert.ok(baseline.updateTime.isEqual((await doc(path).get()).updateTime));
  assert.deepEqual(await controls(), before);
}

test("production workflow in loopback Firestore", {skip: !process.env.FIRESTORE_EMULATOR_HOST}, async (t) => {
  assert.equal(process.env.FIRESTORE_EMULATOR_HOST, host);
  const local = new Firestore({projectId: "demo-reguerta-w53", host, ssl: false});
  try {
    await t.test("late edit blocks the last recovery check", () => scenario(local, "late-header", 45));
    for (const m of [15, 25, 35, 45, 99])
      await t.test(m === 99 ? "all attempts fail" : "capture at " + m, () => scenario(local, "s" + m, m));
  } finally {
    await local.terminate();
  }
});
