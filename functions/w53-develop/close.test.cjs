"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const {Firestore} = require("@google-cloud/firestore");
const {audit, closeReference, seal, reconcile, path} = require("./close.cjs");
const {fingerprint, project, start, weekMs, quiet, snapshot} = require("./audit.cjs");

const now = start + 3600000;
const header = {userId: "privateBuyer", week: 53, created: start - 1000000, updated: start - 1000000};
const line = {...header, productId: "secretApple", orderId: "empty", quantity: 1};
function sample() {
  const users = new Map([["privateBuyer", {typeConsumer: "par"}],
    ["outgoing", {isProducer: true, typeProducer: "impar"}],
    ["incoming", {isProducer: true, typeProducer: "par"}]]);
  const products = new Map([["secretApple", {container: "ud", userId: "outgoing", stock: 10}],
    ["basket", {container: "Compromiso", userId: "incoming", stock: 10}]]);
  const data = {users, products, orders: new Map([["empty", {...header}]]), lines: new Map()};
  const expected = fingerprint(users);
  const close = seal(data, expected);
  const run = (time = now) => reconcile(close, data, time, expected);
  return {data, expected, close, run};
}

test("W53 empty header gains a late line, both physical stock outcomes", () => {
  const {data, close, run} = sample();
  data.users.get("privateBuyer").typeConsumer = "impar";
  data.users.get("incoming").typeProducer = "impar";
  data.users.get("outgoing").typeProducer = "par";
  data.lines.set("privateLine", {...line, created: start + 1, updated: start + 1});
  assert.equal(run(start + quiet).stock[0].reason, "pendingStock");
  const report = run();
  assert.deepEqual(report.changes[0].reasons, ["lineCreated", "wrongProducerAtWrite"]);
  assert.equal(report.changes[0].activeWeek, 1);
  assert.equal(report.stock[0].expected, 9);
  assert.equal(report.stock[0].difference, 1);
  assert.deepEqual(report.stock[0].orders, [report.changes[0].ref]);
  assert.doesNotMatch(JSON.stringify({close, report}), /secretApple|privateBuyer|privateLine|outgoing/);
  data.products.get("secretApple").stock--;
  assert.deepEqual(run().stock, []);
  assert.equal(run().changes.length, 1);
  assert.deepEqual(run(), run());
});

test("W53 updates, removals, first header, move and product replacement", () => {
  const {data, expected} = sample();
  data.lines.set("one", {...line});
  data.lines.set("two", {...line});
  data.orders.set("removed", {...header});
  const close = seal(data, expected);
  data.orders.delete("removed");
  data.orders.set("new", {...header, created: start + 2, updated: start + 2});
  Object.assign(data.orders.get("empty"), {updated: start + 2, total: 3});
  data.lines.delete("two");
  data.lines.set("one", {...line, orderId: "new", updated: start + 3, productId: "basket", quantity: 3});
  const result = reconcile(close, data, now, expected);
  assert.deepEqual(result.changes.flatMap((r) => r.reasons).sort(),
    ["headerCreated", "headerDeleted", "headerUpdated", "lineDeleted", "lineMoved", "lineUpdated"]);
  assert.deepEqual(result.stock.map((s) => s.expected).sort((a, b) => a - b), [7, 12]);
  data.products.get("secretApple").stock = 12;
  data.products.get("basket").stock = 7;
  assert.equal(reconcile(close, data, now, expected).stock.length, 0);
});

test("W53, W01 and W02 use original odd, even, odd and include stock movements once", () => {
  const {data, run} = sample();
  for (const [week, created, productId] of [[53, start - 1000000, "basket"],
    [1, start + 1, "secretApple"], [2, start + weekMs, "basket"]]) {
    const id = "order" + week;
    data.orders.set(id, {...header, created, updated: created, week});
    data.lines.set(id, {...line, orderId: id, created, updated: created, week, productId});
  }
  data.orders.delete("empty");
  data.products.get("basket").stock -= 2;
  data.products.get("secretApple").stock--;
  const r = run(now + weekMs);
  assert.deepEqual(r.weeks.map((w) => [w.week, w.reasons.wrongProducer]), [[53, 1], [1, 1], [2, 1]]);
  assert.equal(r.stock.length, 0);
});

test("no double charge for preorders, distinguish stock-only change and unresolved quantity", () => {
  const {data, expected} = sample();
  data.lines.set("pre", {...line, week: 1});
  const close = seal(data, expected);
  data.lines.get("pre").updated = now - quiet;
  const report = () => reconcile(close, data, now, expected);
  assert.deepEqual(report().stock, []);
  data.products.get("secretApple").stock += 3;
  assert.equal(report().stock[0].netUnits, 0);
  data.lines.get("pre").quantity = -1;
  assert.equal(report().stock[0].reason, "unresolvedStock");
  data.products.delete("basket");
  assert.ok(report().stock.some((s) => s.observed === null));
  assert.throws(() => reconcile({...close, payload: "{}"}, data, now, expected), /Invalid/);
});

test("late W53 in W02 checks the actual writing window, not the current run date", () => {
  const {data, run} = sample();
  const created = start + weekMs;
  data.lines.set("l", {...line, created, updated: created});
  const r = run(now + weekMs);
  assert.equal(r.changes[0].activeWeek, 2);
  assert.deepEqual(r.changes[0].reasons, ["lineCreated"]);
});

test("private baseline never recreated from current data, CLI has no create permission", async () => {
  const {close} = sample();
  let exists = false;
  const db = {projectId: project, doc: (target) => {
    assert.equal(target, "develop/w53Audit2026");
    return {get: async () => ({exists, data: () => close})};
  }};
  await assert.rejects(closeReference(db, start - 1, true), /Unexpected/);
  await assert.rejects(closeReference(db, start), /Missing/);
  await assert.rejects(closeReference(db, now, true), /Missing/);
  exists = true;
  assert.equal(await closeReference(db, now, true), close);
  await assert.rejects(closeReference({...db, projectId: "other"}, start, true), /Unexpected/);
});

test("Develop real read-only preview and synthetic late line over the live catalog",
  {skip: process.env.W53_READ_DEVELOP !== "1"}, async () => {
    assert.ok(!process.env.FIRESTORE_EMULATOR_HOST);
    const db = new Firestore({projectId: project});
    try {
      const read = () => snapshot(db, undefined, {includeClose: true});
      const initial = await read();
      const original = (await db.doc(path).get()).updateTime;
      const preview = await audit(db, Math.min(Date.now(), start - 1));
      assert.ok(preview.preview);
      const data = structuredClone(initial);
      const producer = [...data.products].find(([, p]) =>
        data.users.get(p.userId)?.typeProducer === (preview.swapped ? "par" : "impar") &&
        p.stock > 1 && p.container !== "Compromiso" && p.container !== "Renuncia");
      data.orders.set("fixture", {...header});
      const saved = seal(data);
      data.lines.set("fixtureLine", {...line, orderId: "fixture", productId: producer[0],
        created: start + 1, updated: start + 1});
      const r = reconcile(saved, data, now);
      assert.ok(r.changes.some((e) => e.reasons.includes("wrongProducerAtWrite")));
      assert.equal(r.stock.find((e) => e.orders.length).difference, 1);
      assert.deepEqual(await read(), initial);
      assert.deepEqual((await db.doc(path).get()).updateTime, original);
    } finally {
      await db.terminate();
    }
  });

test("capture the exact Madrid cutoff once with concurrent creators and historical data",
  {skip: process.env.W53_READ_DEVELOP !== "1"}, async () => {
    assert.ok(!process.env.FIRESTORE_EMULATOR_HOST);
    const db = new Firestore({projectId: project});
    try {
      const fixture = await snapshot(db, undefined, {includeClose: true});
      const {Timestamp} = require("@google-cloud/firestore");
      let stored, writes = 0;
      const fake = {
        projectId: project,
        doc(name) {
          assert.equal(name, "develop/w53Audit2026");
          return {
            get: async () => ({exists: !!stored, data: () => stored}),
            create: async (value) => {
              if (stored) throw Object.assign(new Error("exists"), {code: 6});
              writes++;
              stored = value;
            },
          };
        },
        collection(name) {
          assert.ok(name.startsWith("develop/collections/"));
          return {name: name.split("/").pop(), where(_, op, weeks) {
            assert.equal(op, "in");
            assert.deepEqual(weeks, [53, 1, 2]);
            return this;
          }, select() {return this;}, limit() {return this;}};
        },
        runTransaction(fn, options) {
          assert.equal(options.readOnly, true);
          assert.equal(options.readTime.toDate().toISOString(), "2027-01-03T23:00:00.000Z");
          return fn({get(q) {
            const collection = q.name === "orderLines" ? "lines" : q.name;
            const docs = [...fixture[collection]].map(([id, v]) => ({id, data: () => v,
              createTime: Timestamp.fromMillis(v.created), updateTime: Timestamp.fromMillis(v.updated)}));
            return {size: docs.length, docs, readTime: options.readTime};
          }});
        },
      };
      const both = await Promise.all([1, 2].map(() => closeReference(fake, start + 900000, true)));
      assert.equal(writes, 1);
      assert.deepEqual(both[0], both[1]);
      assert.deepEqual(await closeReference(fake, now, true), stored);
      assert.equal(writes, 1);
    } finally {
      await db.terminate();
    }
  });

test("restored versions alone are silent but persisted header and line fields matter", () => {
  const {data, expected} = sample();
  const order = data.orders.get("empty");
  order.notes = {message: "private text", flags: [1, 2]};
  data.lines.set("one", {...line, price: 4});
  const saved = seal(data, expected);
  assert.doesNotMatch(saved.payload, /private text|privateBuyer|secretApple/);
  const review = () => reconcile(saved, data, now, expected);
  const restored = {created: start + 1, updated: start + 1, version: 123};
  Object.assign(order, restored, {notes: {flags: [1, 2], message: "private text"}});
  const row = data.lines.get("one");
  Object.assign(row, restored);
  assert.deepEqual(review().changes, []);
  assert.deepEqual(review().stock, []);
  order.notes.flags.reverse();
  assert.deepEqual(review().changes.map(c => c.reasons[0]), ["headerUpdated"]);
  order.notes.flags.reverse();
  row.price = 5;
  assert.deepEqual(review().changes.map(c => c.reasons[0]), ["lineUpdated"]);
  assert.deepEqual(review().stock, []);
  row.quantity = 3;
  assert.equal(review().stock[0].netUnits, 2);
  assert.equal(review().stock[0].expected, 8);
});

test("version-only v1 baselines remain conservative, unsupported schemas fail closed", () => {
  const {data, expected} = sample();
  const {digest} = require("./audit.cjs");
  const {ref} = require("./close.cjs");
  data.lines.set("one", {...line});
  const saved = seal(data, expected);
  assert.equal(saved.schema, 2);
  const old = JSON.parse(saved.payload);
  old.orders[ref(53, "empty")] = header.updated * 1000;
  old.lines[ref("line", "one")].v = line.updated * 1000;
  const payload = JSON.stringify(old);
  const legacy = {...saved, schema: 1, payload, sha256: digest(payload)};
  assert.deepEqual(reconcile(legacy, data, now, expected).changes, []);
  data.orders.get("empty").updated++;
  data.lines.get("one").updated++;
  assert.equal(reconcile(legacy, data, now, expected).changes.length, 2);
  assert.deepEqual(reconcile(saved, data, now, expected).changes, []);
  assert.throws(() => reconcile({...saved, schema: 3}, data, now, expected), /Invalid/);
});
