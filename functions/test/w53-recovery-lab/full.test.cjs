"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const {readFileSync} = require("node:fs");
const {compileFunction} = require("node:vm");
const {createRequire} = require("node:module");
const sdk = require("@google-cloud/firestore");
const {fixture} = require("./fixture.cjs");
const audit = require("../../w53-develop/audit.cjs");
const {start, project} = audit;
const {roots, simulate} = require("../../w53-rotation/plan.cjs");
const {path, seal} = require("../../w53-develop/close.cjs");
const {receipt} = require("../../w53-rotation/rotate.cjs");
const time = m => start + m * 60000 + 1000;
const demo = "demo-w53-rotation";
const host = "127.0.0.1:18453";

// Load the actual scheduled handlers with a private clock and explicit adapters.
// Do not change global time, SDK prototypes, module caches or the real project.
function load(file, adapters, clock) {
  const filename = require.resolve("../../" + file);
  const local = createRequire(filename);
  const loadDependency = name => Object.hasOwn(adapters, name) ? adapters[name] : local(name);
  class Clock extends Date { static now() { return clock(); } }
  const mod = {exports: {}};
  compileFunction(readFileSync(filename, "utf8"),
    ["require", "module", "exports", "Date", "process", "console"], {filename})(
    loadDependency, mod, mod.exports, Clock, {env: {GCLOUD_PROJECT: project}}, {info() {}});
  return mod.exports;
}

async function scenario(local, id, capture, skip) {
  const base = local.doc("scenarios/" + id);
  const doc = p => local.doc(base.path + "/" + p);
  const collection = p => local.collection(base.path + "/" + p);
  const {maps, expected} = fixture();
  const {next, result} = simulate(maps, expected);
  const seed = local.batch();
  for (const [i, root] of roots.entries()) {
    for (const [key, value] of maps[i]) seed.create(collection(root).doc(key), value);
  }
  const root = "develop/collections/";
  for (const [i, container] of ["Compromiso", "Renuncia"].entries()) {
    const header = {userId: "u" + (3 + i), week: 53, year: 2026};
    seed.create(doc(root + "products/p" + i), {container, userId: "u9", stock: 20});
    seed.create(doc(root + "orders/o" + i), header);
    seed.create(doc(root + "orderLines/l" + i), {...header, productId: "p" + i, orderId: "o" + i, quantity: 1});
  }
  const archive = {userId: "u2", week: 2, year: 2025};
  seed.create(doc(root + "orders/old"), archive);
  for (let i = 0; i < 6; i++) seed.create(doc(root + "orderLines/old" + i),
    {...archive, productId: "gone" + i, orderId: "old", quantity: 1});
  await seed.commit();
  const controls = () => Promise.all(["orders", "orderLines", "products"].map(async name =>
    (await collection(root + name).get()).docs.map(d => [d.id, d.data(), d.updateTime])));
  const before = await controls();
  let slot = 0, closedAt, rotatedAt;
  const clock = () => time(slot);
  const stamp = m => sdk.Timestamp.fromMillis(time(m));
  function dated(d, m) {
    if (!d.exists) return d;
    assert.ok(d.createTime.isEqual(d.updateTime));
    return {exists: true, createTime: stamp(m), updateTime: stamp(m), data: () => d.data()};
  }
  const reference = {
    get: async () => dated(await doc(path).get(), closedAt),
    async create(value) { await doc(path).create(value); closedAt = slot; },
  };
  const db = {projectId: project, collection, doc: p => p === path ? reference : doc(p),
    runTransaction: (...args) => local.runTransaction(...args), terminate: async () => {}};
  // The emulator cannot serve a future historical read. Freeze the midnight copy,
  // assigning fixture metadata without rewriting any order or line.
  async function current(options) {
    const data = await audit.snapshot(db, undefined, options);
    for (const table of [data.orders, data.lines]) for (const row of table.values()) {
      row.created = row.updated = row.week === 53 ? start - 3600000 : Date.parse("2025-03-26T12:00:00Z");
    }
    return data;
  }
  const midnight = await current({includeClose: true});
  const historical = [];
  const adapted = {...audit,
    evaluate: (data, now, pin, ...rest) => audit.evaluate(data, now, pin ?? expected, ...rest),
    async snapshot(store, report, options) {
      assert.equal(store.collection, collection);
      if (!options.readTime) return current(options);
      historical.push([slot, options.readTime.toMillis()]);
      if (slot < capture) throw Error("Injected historical outage");
      return structuredClone(midnight);
    }};
  const close = load("w53-develop/close.cjs", {"./audit.cjs": adapted}, clock);
  const events = [];
  const log = (message, fields) => events.push({timestamp: new Date(clock()).toISOString(),
    jsonPayload: {message, ...fields}});
  const adapters = {
    "@google-cloud/firestore": {...sdk, Firestore: class { constructor() { return db; } }},
    "firebase-functions/v2/scheduler": {onSchedule: (options, run) => ({options, run})},
    "firebase-functions/logger": {info: log, warn: log, error: log},
    "google-auth-library": {GoogleAuth: class {
      async request({data}) {
        const isAudit = slot === 20;
        assert.ok(isAudit || slot === 60);
        assert.ok(data.filter.includes(isAudit ? "auditw53legacydevelop" : "verifyw53rotationdevelop"));
        if (!isAudit && skip === "logs") throw Error("Logging unavailable");
        const entries = events.filter(e => isAudit ? e.jsonPayload.message === "W53 Develop audit" :
          e.jsonPayload.rotationCheck).reverse();
        return {data: {entries}};
      }
    }},
    "./close.cjs": close, "../w53-develop/close.cjs": close, "../w53-develop/audit.cjs": adapted,
    "./portal.cjs": {}, "firebase-admin/app": {}, "firebase-admin/auth": {},
    "firebase-functions/v2/https": {onRequest: () => null},
  };
  const handler = file => load(file, adapters, clock);
  const {auditW53LegacyDevelop: captureJob} = handler("w53-develop/index.cjs");
  const {verifyW53CloseDevelop: checkClose} = handler("w53-watch/index.cjs");
  const {attempt} = require("../../w53-recovery/runner.cjs");
  adapters["./runner.cjs"] = {attempt: (event, deps) => attempt(event, {...deps, parity: expected})};
  const {recoverW53Develop: recover} = handler("w53-recovery/index.cjs");
  // Rotation and verification use real emulator transactions. Translate server
  // timestamps and the scenario prefix only at their metadata boundaries.
  const realRotation = handler("w53-rotation/rotate.cjs");
  const verification = handler("w53-rotation-check/verify.cjs");
  adapters["./verify.cjs"] = {
    ...verification,
    async read(store) {
      const state = await verification.read({...store, doc});
      state.close = dated(state.close, closedAt);
      state.receipts = state.receipts.map(d => {
        assert.equal(d.ref.path, doc(receipt).path);
        assert.ok(Math.abs(d.get("committedAt").toMillis() - d.createTime.toMillis()) < 5000);
        return {...dated(d, rotatedAt), ref: {path: receipt},
          data: () => ({...d.data(), committedAt: stamp(rotatedAt)})};
      });
      return state;
    },
    verify: (state, now) => verification.verify(state, now, {...result, expected}),
  };
  const {verifyW53RotationDevelop: verify} = handler("w53-rotation-check/index.cjs");
  const {watchW53RotationDevelop: backup} = handler("w53-rotation-backup/index.cjs");
  const event = () => ({scheduleTime: new Date(clock()).toISOString()});
  const run = async (m, job) => {
    slot = m;
    assert.equal(job.options.timeZone, "Europe/Madrid");
    assert.ok(job.options.schedule.split(" ")[0].split(",").includes(String(m % 60)));
    return job.run(event());
  };
  const statuses = key => events.map(e => e.jsonPayload[key]).filter(Boolean);
  if (capture === 15) {
    await run(15, captureJob);
    const summary = events.find(e => e.jsonPayload.message === "W53 Develop audit").jsonPayload;
    assert.equal(summary.weeks[0].baskets, 1);
    assert.equal(summary.weeks[0].waivers, 1);
  } else await assert.rejects(run(15, captureJob), /audit incomplete/);
  await run(20, checkClose);
  assert.deepEqual(statuses("w53Check"), [capture === 15 ? "OK" : "ALERT"]);
  const rotations = [];
  for (const m of [22, 25, 30, 35, 40, 45, 50]) {
    if ([25, 35, 45].includes(m)) {
      await run(m, recover);
      continue;
    }
    if (skip === "rotation") continue;
    slot = m;
    const state = await realRotation.rotate({...db, doc}, event(), clock, expected, d => dated(d, closedAt));
    if (state === "applied") rotatedAt = slot;
    rotations.push(state);
  }
  const success = Number.isFinite(capture);
  const applied = success && skip !== "rotation";
  assert.deepEqual(statuses("w53Recovery"), [25, 35, 45].map(m =>
    m < capture ? m === 45 ? "URGENT" : "RETRY" : m === capture ? "RECOVERED" : "PRESENT"));
  assert.deepEqual(historical, [15, 25, 35, 45].filter(m => m <= capture).map(m => [m, start]));
  assert.equal(closedAt, success ? capture : undefined);
  const ref = await reference.get();
  assert.equal(ref.exists, success);
  if (success) assert.deepEqual(ref.data(), seal(midnight, expected));
  const first = applied ? ({15: 22, 25: 30, 35: 40, 45: 50})[capture] : undefined;
  assert.equal(rotatedAt, first);
  if (skip !== "rotation") assert.deepEqual(rotations, [22, 30, 40, 50].map(m =>
    m < capture ? "waiting-for-close" : m === first ? "applied" : "already-applied"));
  if (skip !== "verifier") {
    if (applied) await run(55, verify);
    else await assert.rejects(run(55, verify), /verification failed/);
  }
  assert.deepEqual(statuses("rotationCheck"), skip === "verifier" ? [] : [applied ? "OK" : "FAILED"]);
  if (!applied) assert.equal(events.at(-1).jsonPayload.reason, success ? "RECEIPT_COUNT" : "FALTA_REFERENCIA");
  await run(60, backup);
  assert.deepEqual(statuses("rotationBackup"), [skip === "verifier" ? "MISSING" : skip === "logs" ? "UNKNOWN" : "SEEN"]);
  assert.equal((await collection(path + "/rotations").get()).size, Number(applied));
  for (const [i, name] of roots.entries()) {
    const rows = (await collection(name).get()).docs;
    const actual = new Map(rows.map(d => [d.id, d.data()]));
    assert.deepEqual(actual, (applied ? next : maps)[i]);
    if (applied) {
      for (const [legacy, plus, buyers, producer] of [
        ["impar", "odd", ["u0", "u1", "u2"], "u8"],
        ["par", "even", ["u3", "u4", "u5", "u6", "u7"], "u9"],
      ]) {
        const ids = match => [...actual].filter(([, u]) => match(u)).map(([key]) => key).sort();
        assert.deepEqual(ids(u => i ? u.isActive !== false && u.ecoCommitment?.parity === plus :
          u.typeConsumer === legacy), buyers);
        assert.deepEqual(ids(u => i ? u.producerParity === plus : u.typeProducer === legacy), [producer]);
      }
    }
  }
  assert.deepEqual(await controls(), before);
  console.log(id, {closedAt, rotatedAt, verification: statuses("rotationCheck"), backup: statuses("rotationBackup")});
}

test("W53 from midnight through 01:00 Madrid", {timeout: 150000}, async t => {
  assert.equal(process.env.GCLOUD_PROJECT, demo);
  assert.equal(process.env.FIRESTORE_EMULATOR_HOST, host);
  const local = new sdk.Firestore({projectId: demo, host, ssl: false});
  try {
    for (const [id, capture, skip] of [
      ["normal", 15], ["first", 25], ["second", 35], ["last", 45], ["outage", Infinity],
      ["no-swap", 15, "rotation"], ["no-verifier", 15, "verifier"], ["no-logs", 15, "logs"],
    ]) await t.test(id, () => scenario(local, id, capture, skip));
  } finally { await local.terminate(); }
});
