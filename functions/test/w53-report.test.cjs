"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const {Firestore} = require("@google-cloud/firestore");
const {project, start, end, snapshot, evaluate, fingerprint} = require("../w53-develop/audit.cjs");
const {collect, describe, develop, example} = require("../w53-develop/report/report.cjs");
const {render} = require("../w53-develop/report/render.cjs");

function fixture() {
  const purchase = {userId: "member", week: 1, created: start, updated: start};
  const users = new Map([["member", {typeConsumer: "par"}],
    ["vendor", {isProducer: true, typeProducer: "impar"}]]);
  const products = new Map([["wrong", {userId: "vendor", container: "Renuncia"}]]);
  const orders = new Map([["order", purchase]]);
  const lines = new Map([["line", {...purchase, orderId: "order", productId: "wrong", quantity: 2}]]);
  return {users, products, orders, lines};
}
const labels = {orders: new Map([["order", "<script>bad()</script>"]]),
  products: new Map([["wrong", {companyName: "A & B", name: "Renuncia"}]])};

test("a single case can have multiple reasons and the existing audit reference", () => {
  const data = fixture();
  const expected = fingerprint(data.users);
  const selected = collect(data, end, expected);
  const audit = evaluate(data, end, expected, undefined, true);
  assert.deepEqual(selected.summary, audit);
  const report = describe(data, selected, labels, end, true);
  assert.equal(report.entries.length, 1);
  assert.equal(report.entries[0].ref, audit.findings[0].ref);
  assert.deepEqual(report.entries[0].reasons, ["wrongProducer", "reviewMultipleWaivers"]);
  const html = render(report);
  assert.match(html, /A &amp; B/);
  assert.ok(html.includes("&lt;script&gt;bad()&lt;/script&gt;"));
  assert.ok(!html.includes("<script>bad()"));
  assert.match(html, /ENSAYO · PEDIDOS FICTICIOS/);
});

test("in-progress, historical and mixed-cycle orders are not penalties", () => {
  const d = fixture();
  const key = fingerprint(d.users);
  assert.equal(collect(d, start + 599999, key).cases[0].state, "pending");
  assert.equal(collect(d, start + 600000, key).cases[0].state, "check");
  d.orders.get("order").created = 0;
  assert.deepEqual(collect(d, end, key).cases[0].reasons, ["ambiguousCycle"]);
  for (const x of [...d.orders.values(), ...d.lines.values()]) x.created = x.updated = 0;
  const empty = collect(d, end, key);
  assert.equal(empty.cases.length, 0);
  assert.equal(empty.summary.weeks[1].historical, 1);
  assert.match(render(describe(d, empty, labels, end, false)), /Aún no hay pedidos evaluables/);
});

test("live Develop read-back, synthetic review and name lookup in a read-only test double",
  {skip: process.env.W53_READ_DEVELOP !== "1"}, async () => {
    assert.ok(!process.env.FIRESTORE_EMULATOR_HOST);
    const db = new Firestore({projectId: project});
    try {
      const before = await snapshot(db, undefined, {includeClose: true});
      const real = await develop(db);
      assert.equal(real.demo, false);
      assert.deepEqual(real.weeks, evaluate(before, Date.now(), undefined, undefined, true).weeks);
      const demo = example(before);
      assert.equal(demo.entries.filter((e) => e.state === "check").length, 4);
      assert.equal(demo.entries.filter((e) => e.state === "pending").length, 1);
      assert.equal(demo.entries.filter((e) => e.state === "ok").length, 3);
      assert.equal(demo.weeks[2].optionalWaivers, 1);
      const sample = fixture();
      const documents = {...before, orders: sample.orders, lines: sample.lines};
      const refs = [];
      const fake = {
        projectId: project,
        doc(path) {
          assert.equal(path, "develop/w53Audit2026");
          return {baseline: true};
        },
        collection(name) {
          assert.ok(name.startsWith("develop/collections/"));
          return {name: name.split("/").pop(), where() {return this;},
            select() {return this;}, limit() {return this;}, doc(id) {return {id};}};
        },
        runTransaction(fn, options) {
          assert.deepEqual(options, {readOnly: true});
          return fn({
            get(q) {
              if (q.baseline) return {exists: !!fake.saved, data: () => fake.saved};
              const records = q.name === "orderLines" ? documents.lines : documents[q.name];
              const docs = [...records].map(([id, v]) => ({id, data: () => v,
                createTime: {toMillis: () => start}, updateTime: {seconds: start / 1000, nanoseconds: 0, toMillis: () => start}}));
              return {size: docs.length, docs};
            },
            getAll(...args) {
              refs.push(args.pop().fieldMask);
              return args.map(({id}) => ({id, exists: true, data: () => ({name: "Prueba"})}));
            },
          });
        },
      };
      const original = Date.now;
      try {
        Date.now = () => end;
        const copy = await develop(fake);
        assert.equal(copy.entries[0].member, "Prueba");
        assert.deepEqual(refs, [["name", "surname"]]);
        assert.match(render(copy), /Comparación incompleta/);
        fake.saved = {schema: 1};
        assert.match(render(await develop(fake)), /Comparación incompleta/);
        const {seal} = require("../w53-develop/close.cjs");
        fake.saved = seal({...documents, lines: new Map(), orders: new Map()});
        const compared = await develop(fake);
        assert.ok(compared.comparison);
        assert.ok(compared.comparison.stock.some((item) => item.reason === "unresolvedStock"));
      } finally {
        Date.now = original;
      }
      const after = await snapshot(db, undefined, {includeClose: true});
      assert.deepEqual(after.orders, before.orders);
      assert.deepEqual(after.lines, before.lines);
    } finally {
      await db.terminate();
    }
  });

test("late W53 edits link to one order, with a single balance across all weeks", () => {
  const {rehearsal} = require("../w53-develop/report/report.cjs");
  const demo = rehearsal();
  assert.deepEqual(demo.weeks.map((w) => w.week), [53, 1, 2]);
  const {changes, stock} = demo.comparison;
  assert.equal(changes.length, 2);
  assert.equal(changes[0].ref, changes[1].ref);
  assert.equal(changes[1].activeWeek, 1);
  assert.deepEqual(changes[1].reasons, ["lineUpdated", "wrongProducerAtWrite"]);
  assert.equal(stock.length, 1);
  assert.equal(stock[0].difference, 1);
  assert.equal(stock[0].product, changes[1].product);
  assert.ok(stock[0].orders.includes(changes[0].ref));
  const html = render(demo);
  for (const text of ["Pedido modificado", "Guardado en W01", "Línea modificada",
    "Productor fuera de turno al guardar", "Diferencia · +1", "Previsto 18 · Actual 19"]) {
    assert.ok(html.includes(text));
  }
});

test("removed records keep only their references and unknown balances stay unknown", () => {
  const {seal} = require("../w53-develop/close.cjs");
  const d = fixture();
  for (const row of [...d.orders.values(), ...d.lines.values()]) row.week = 53;
  const key = fingerprint(d.users);
  d.products.get("wrong").stock = 3;
  const saved = seal(d, key);
  d.orders.clear();
  d.products.clear();
  d.lines.clear();
  const report = describe(d, collect(d, end, key, saved), labels, end, false);
  assert.equal(report.comparison.changes[0].id, undefined);
  const html = render(report);
  assert.match(html, /Pedido retirado de W53/);
  assert.match(html, /Línea retirada del ámbito revisado/);
  assert.match(html, /Sin calcular/);
  assert.doesNotMatch(html, /bad\(\)|A &amp; B|Sin diferencias/);
});
