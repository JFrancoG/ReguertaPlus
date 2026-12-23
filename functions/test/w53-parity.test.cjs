const test = require("node:test");
const assert = require("node:assert/strict");
const {Firestore} = require("@google-cloud/firestore");
const {plan, audit, rehearse, DEMO, legacy, plus} = require("../scripts/w53-parity.cjs");

const {fixture} = require("./w53-production-users.cjs");

test("only nine pairs, including consumer-only changes for both managers", () => {
  const {changes} = plan(...fixture());
  assert.equal(changes.length, 9);
  assert.deepEqual(changes[0], ["u0", {typeConsumer: "impar"}, {"ecoCommitment.parity": "odd"}]);
  assert.deepEqual(changes[5], ["u5", {typeConsumer: "par"}, {"ecoCommitment.parity": "even"}]);
  assert.deepEqual(changes[7], ["u7", {typeProducer: "impar"}, {producerParity: "odd"}]);
});

test("reject missing pair, wrong producer, invalid commitment and changed activity", () => {
  for (const change of [
    (b) => b.delete("u3"),
    (b) => { b.get("u7").producerParity = "odd"; },
    (b) => { b.get("u2").ecoCommitment.parity = "even"; },
    (b) => { b.get("inactive").isActive = true; },
  ]) {
    const [a, b] = fixture();
    change(b);
    assert.throws(() => plan(a, b));
  }
});

test("no mutation endpoint outside localhost demo", async () => {
  const host = process.env.FIRESTORE_EMULATOR_HOST;
  try {
    delete process.env.FIRESTORE_EMULATOR_HOST;
    await assert.rejects(rehearse("swap", "a".repeat(64)));
  } finally {
    if (host) process.env.FIRESTORE_EMULATOR_HOST = host;
  }
});

test("atomic swap, drift rejection, replay rejection and exact restore", {
  skip: !process.env.FIRESTORE_EMULATOR_HOST,
}, async () => {
  const host = process.env.FIRESTORE_EMULATOR_HOST;
  assert.match(host, /^127\.0\.0\.1:[0-9]+$/);
  const db = new Firestore({projectId: DEMO, host, ssl: false});
  try {
    const batch = db.batch();
    for (const [i, rows] of fixture().entries()) {
      for (const [id, data] of rows) {
        batch.set(db.collection([legacy, plus][i]).doc(id), {...data, untouched: true});
      }
    }
    await batch.commit();
    const snapshot = async () => Promise.all([legacy, plus].map(async (path) =>
      (await db.collection(path).get()).docs.map((d) => [d.id, d.data()])));
    const initial = await snapshot();
    const before = await audit(db);
    await assert.rejects(rehearse("swap", "0".repeat(64)));
    assert.deepEqual(await snapshot(), initial);
    const after = await rehearse("swap", before.digest);
    assert.equal(after.counts.par, 4);
    assert.equal(after.counts.impar, 3);
    const manager = (await db.collection(plus).doc("u5").get()).data();
    assert.equal(manager.isCommonPurchaseManager, true);
    assert.deepEqual(manager.ecoCommitment, {mode: "biweekly", parity: "even"});
    await assert.rejects(rehearse("swap", before.digest));
    await assert.rejects(rehearse("restore", before.digest));
    const restored = await rehearse("restore", after.digest);
    assert.deepEqual(restored, before);
    assert.deepEqual(await snapshot(), initial);
  } finally {
    await db.terminate();
  }
});

test("production directory preview preserves the original shifts and refuses unrelated writes", () => {
  const {simulate} = require("../w53-production/directory-preview.cjs");
  const [left, users] = fixture();
  for (const [id, row] of users) {
    row.displayName = "Member " + id;
    row.phoneNumber = "private";
    row.authUid = "private";
  }
  const input = structuredClone([left, users]);
  const {summary, desired} = simulate(left, users, new Map());
  assert.equal(summary.create, 33);
  assert.deepEqual(summary.consumers, {even: 3, odd: 4});
  assert.deepEqual(summary.producers, {even: 1, odd: 1});
  assert.equal(summary.biweeklyManagers, 2);
  assert.equal(summary.managers, 5);
  assert.equal(desired.has("inactive"), false);
  assert.equal(desired.has("extra0"), false);
  assert.equal(desired.get("u5").ecoCommitment.parity, "odd");
  assert.equal(desired.get("u5").producerParity, null);
  assert.equal(desired.get("u7").producerParity, "even");
  assert.equal(desired.get("u8").producerParity, "odd");
  assert.equal(simulate(left, users, desired).summary.create, 0);
  assert.equal(simulate(left, users, new Map([["u0", desired.get("u0")]])).summary.create, 32);
  for (const d of desired.values()) {
    assert.ok(!Object.hasOwn(d, "phoneNumber") && !Object.hasOwn(d, "authUid"));
  }
  assert.deepEqual([left, users], input);
  assert.throws(() => simulate(left, users, new Map([["wrong", {}]])), /ORPHAN/);
  assert.throws(() => simulate(left, users, new Map([["inactive", {}]])), /INACTIVE/);
  assert.throws(() => simulate(left, users, new Map([["u0", {}]])), /DRIFT/);
  users.get("u0").displayName = "";
  assert.throws(() => simulate(left, users, new Map()), /PROFILE/);
});

test("production directory reads only in one bounded snapshot", async () => {
  const {preview} = require("../w53-production/directory-preview.cjs");
  const [a, b] = fixture();
  for (const [id, row] of b) row.name = id;
  const paths = new Map([[legacy, a], [plus, b], ["production/plus-collections/memberDirectory", new Map()]]);
  const fake = {
    projectId: "reguerta-9f27f",
    collection(path) {
      assert.ok(paths.has(path));
      return {select() { return this; }, limit(n) { assert.equal(n, 101); return path; }};
    },
    async runTransaction(fn, options) {
      assert.deepEqual(options, {readOnly: true});
      return fn({async get(path) {
        const docs = [...paths.get(path)].map(([id, value]) => ({id, data: () => value,
          ref: {path: path + "/" + id}, updateTime: {seconds: 1, nanoseconds: 0}}));
        return {size: docs.length, docs};
      }});
    },
  };
  assert.equal((await preview(fake)).create, 33);
  await assert.rejects(preview({...fake, projectId: "wrong"}), /PROJECT/);
});

test("directory creation rejects drift, conflicts and replay atomically", {
  skip: !process.env.FIRESTORE_EMULATOR_HOST,
}, async () => {
  const host = process.env.FIRESTORE_EMULATOR_HOST;
  assert.match(host, /^127\.0\.0\.1:[0-9]+$/);
  const local = new Firestore({projectId: DEMO, host, ssl: false});
  const db = {collection: path => local.collection("test/directory/" + path)};
  const {inspect, directory} = require("../w53-production/directory-preview.cjs");
  const {stageCreates} = require("../w53-production/directory-create.cjs");
  const read = () => local.runTransaction(tx => inspect(tx, db), {readOnly: true});
  const run = fn => local.runTransaction(fn, {maxAttempts: 1});
  try {
    const batch = local.batch();
    for (const [i, rows] of fixture().entries()) {
      for (const [id, row] of rows) batch.create(db.collection([legacy, plus][i]).doc(id), {...row, name: id});
    }
    await batch.commit();
    const {summary, desired} = await read();
    await assert.rejects(run(tx => stageCreates(tx, db, "different")), /DRIFT/);
    const ref = db.collection(directory).doc("u0");
    await assert.rejects(run(async tx => {
      await stageCreates(tx, db, summary.fingerprint);
      tx.create(ref, desired.get("u0"));
    }), /Cannot insert then insert|ALREADY_EXISTS/);
    assert.equal((await read()).summary.existing, 0);
    await run(tx => stageCreates(tx, db, summary.fingerprint));
    const after = (await read()).summary;
    assert.equal(after.existing, 33);
    assert.equal(after.sourceFingerprint, summary.fingerprint);
    await assert.rejects(run(tx => stageCreates(tx, db, after.fingerprint)), /NOT_EMPTY/);
  } finally {
    await local.terminate();
  }
});
