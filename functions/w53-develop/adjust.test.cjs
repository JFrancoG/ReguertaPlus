"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const {Firestore} = require("@google-cloud/firestore");
const {project, start, end, digest, snapshot, fingerprint} = require("./audit.cjs");
const {seal, path} = require("./close.cjs");
const {rehearsal, collect, proposal} = require("./report/report.cjs");
const {ledger, apply, simulate, valid, history} = require("./report/adjust.cjs");
const {fragment, recordHtml, render} = require("./report/render.cjs");
const {authorized} = require("./portal.cjs");

const demo = rehearsal();
const item = demo.comparison.stock[0];
const request = {mode: "demo", confirm: true, reason: "count",
  product: item.product, target: item.expected, revision: item.revision};
test("only explicit single-product approvals, isolated demo and escaped history", () => {
  assert.equal(valid(request, "demo"), true);
  assert.equal(valid(request, "live"), false);
  for (const change of [{target: -1}, {confirm: false}, {reason: "anything"},
    {target: "18"}, {stock: 1}, {product: "../production"}]) {
    assert.equal(valid({...request, ...change}, "demo"), false);
  }
  assert.equal(simulate({...request, target: 17}), undefined);
  const record = simulate(request);
  assert.equal(record.before, 19);
  assert.equal(record.after, 18);
  assert.match(recordHtml({...record, name: "<script>"}), /&lt;script&gt;/);
  assert.match(fragment(demo, []), /Simular autorización/);
  assert.doesNotMatch(render(demo), /Simular autorización/);
});

test("recent, negative, unknown and duplicate balances cannot be confirmed", () => {
  const product = {version: 1};
  const data = {products: new Map([["p", product]]), lines: new Map(), orders: new Map()};
  const review = {products: new Map([[item.product, "p"]]), revision: "v", summary: {changes: []}};
  assert.ok(proposal(data, review, item, end));
  for (const change of [{reason: "pendingStock"}, {reason: "negativeStock"},
    {reason: "unresolvedStock"}, {expected: -1}]) {
    assert.equal(proposal(data, review, {...item, ...change}, end), undefined);
  }
  assert.equal(proposal(data, review, item, start - 1), undefined);
  assert.equal(proposal(data, review, item, end + 86400000), undefined);
  const line = {userId: "u", orderId: "o", productId: "p", week: 1, quantity: 1};
  data.lines.set("a", line);
  assert.equal(proposal(data, review, item, end), undefined);
  data.orders.set("o", line);
  data.lines.set("b", line);
  assert.equal(proposal(data, review, item, end), undefined);
});

test("atomic stock-only write, role loss, stale inputs, rollback and concurrent replay",
  {skip: !process.env.FIRESTORE_EMULATOR_HOST, timeout: 45000}, async () => {
    assert.equal(process.env.GCLOUD_PROJECT, "demo-w53-adjust");
    assert.match(process.env.FIRESTORE_EMULATOR_HOST, /^127\.0\.0\.1:\d+$/);
    const local = new Firestore({projectId: "demo-w53-adjust"});
    // Only the project check sees the portal ID. Every reference uses the demo connection.
    const db = {projectId: project, collection: (p) => local.collection(p),
      doc: (p) => local.doc(p), runTransaction: (...args) => local.runTransaction(...args)};
    const actor = {uid: "operator", email: "admin@example.invalid", disabled: false, emailVerified: true};
    const allowed = new Set([digest(JSON.stringify([actor.uid, "m", actor.email]))]);
    const role = (tx) => authorized(db, actor, allowed, tx);
    const user = db.doc("develop/plus-collections/users/m");
    const doc = (p) => db.doc("develop/collections/" + p);
    const product = doc("products/basket"), line = doc("orderLines/l");
    const order = {week: 1, userId: "m"};
    const key = fingerprint(new Map());
    const read = () => snapshot(db, undefined, {includeClose: true});
    const clock = () => end - 3600000;
    try {
      await db.doc("develop/plus-collections/authLinks/operator").create({memberId: "m"});
      await user.create({authUid: actor.uid, normalizedEmail: actor.email, isActive: true,
        roles: ["member", "admin"]});
      await product.create({name: "Cesta", stock: 20, price: 4});
      const saved = seal(await read(), key);
      await db.doc(path).create(saved);
      await doc("orders/o").create(order);
      await line.create({...order, productId: "basket", orderId: "o", quantity: 2});
      await product.update({stock: 19});
      const prepare = async () => {
        const input = await read();
        const selected = collect(input, clock(), key, saved);
        const row = selected.summary.stock[0];
        const revision = proposal(input, selected, row, clock());
        assert.ok(revision);
        return {...request, mode: "live", product: row.product, target: row.expected, revision};
      };
      const submit = (body) => apply(db, actor, role, body, key, clock);
      const old = await prepare();
      await product.update({stock: 17});
      assert.equal((await submit(old)).code, 409);
      await product.update({stock: 19});
      const revised = await prepare();
      await line.update({quantity: 3});
      assert.equal((await submit(revised)).code, 409);
      await line.update({quantity: 2});
      const body = await prepare();
      const before = await read();
      await user.update({isActive: false});
      assert.equal((await submit(body)).code, 403);
      await user.update({isActive: true});
      assert.equal((await submit({...body, target: 99})).code, 409);
      await db.doc(path).update({sha256: "corrupt"});
      assert.equal((await submit(body)).code, 409);
      await db.doc(path).set(saved);
      const fail = {...db, runTransaction: (fn) => local.runTransaction(async (tx) => {
        tx.create = () => { throw Error("log failure"); };
        return fn(tx);
      })};
      await assert.rejects(apply(fail, actor, role, body, key, clock), /log failure/);
      assert.equal((await product.get()).get("stock"), 19);
      assert.equal((await history(db)).length, 0);
      const results = await Promise.all([submit(body), submit(body)]);
      assert.deepEqual(results.map((r) => r.code), [200, 200]);
      assert.equal(results.filter((r) => r.repeated).length, 1);
      const after = await read();
      assert.deepEqual(after.orders, before.orders);
      assert.deepEqual(after.lines, before.lines);
      assert.deepEqual((await product.get()).data(), {name: "Cesta", stock: 18, price: 4});
      const rows = await history(db);
      assert.equal(rows.length, 1);
      assert.equal(rows[0].uid, actor.uid);
      assert.equal(rows[0].before, 19);
      assert.equal(rows[0].after, 18);
      assert.equal(rows[0].revision, body.revision);
      assert.equal((await db.collection(ledger).get()).size, 1);
      assert.equal(collect(after, clock(), key, saved).summary.stock.length, 0);
    } finally {
      await local.terminate();
    }
  });
