"use strict";
const assert = require("node:assert/strict");
const {setTimeout: wait} = require("node:timers/promises");
assert.equal(process.env.FIRESTORE_EMULATOR_HOST, "127.0.0.1:52938");
assert.equal(process.env.GCLOUD_PROJECT, "demo-reguerta-directory");
const {onMemberDirectorySourceWritten: trigger} = require("../../lib/index.js");
const db = require("firebase-admin/firestore").getFirestore();
const memberId = "fixture";
const ref = (env, col) => db.doc(env + "/plus-collections/" + col + "/" + memberId);
const profile = env => ref(env, "memberDirectory");
const source = env => ref(env, "users");
const initial = {
  displayName: "Example", isActive: true, roles: ["member", "producer"],
  ecoCommitment: {mode: "biweekly", parity: "par"}, producerParity: "impar",
  normalizedEmail: "private@example.test", authUid: "private",
};
const expected = (consumer, producer) => ({
  userId: memberId, displayName: "Example", isActive: true, roles: ["member", "producer"],
  producerCatalogEnabled: true, isCommonPurchaseManager: false, companyName: null,
  ecoCommitment: {mode: consumer ? "biweekly" : "weekly", parity: consumer},
  producerParity: producer,
});

async function observe(env, value, target = profile(env)) {
  const end = Date.now() + 20000;
  for (;;) {
    const snap = await target.get();
    if (Date.now() >= end) assert.deepEqual(snap.data(), value);
    if (require("node:util").isDeepStrictEqual(snap.data(), value)) return snap.updateTime;
    await wait(100);
  }
}

async function run() {
  const env = "production"; // Synthetic namespace inside the demo project only.
  const user = source(env);
  const stale = after => trigger.run({params: {env, memberId}, data: {after}});
  const legacy = db.doc("production/collections/users/fixture");
  const order = ref(env, "orders");
  await legacy.create({typeConsumer: "impar"});
  await order.create({untouched: true});
  const originals = await db.getAll(legacy, order);
  await source("develop").create({...initial, producerParity: "even"});
  const devTime = await observe("develop", expected("even", "even"));
  assert.equal((await profile(env).get()).exists, false);
  await user.create(initial);
  const first = await user.get();
  await observe(env, expected("even", "odd"));
  await user.update({"ecoCommitment.parity": "odd"});
  await observe(env, expected("odd", "odd"));
  await user.update({producerParity: "even"});
  await observe(env, expected("odd", "even"));
  await user.update({"ecoCommitment.parity": "even", producerParity: "odd"});
  await observe(env, expected("even", "odd"));
  await user.update({ecoCommitment: {mode: "weekly"}, producerParity: null});
  await observe(env, expected(null, null));
  console.log("PASS create, private fields, parity changes in both directions and weekly reset");

  await user.update({isActive: false});
  await observe(env, undefined);
  await stale(first);
  assert.equal((await profile(env).get()).exists, false);
  await user.set(initial);
  await observe(env, expected("even", "odd"));
  await user.delete();
  await observe(env, undefined);
  const deleted = await user.get();
  await user.create({...initial, producerParity: "par"});
  const created = await observe(env, expected("even", "even"));
  await stale(deleted);
  await stale(first);
  await stale(await user.get());
  assert.ok(created.isEqual((await profile(env).get()).updateTime));
  console.log("PASS inactive, reactivate, delete, recreate, delayed events and duplicate without rewrite");

  await user.update({isActive: false});
  await user.set(initial);
  await user.update({"ecoCommitment.parity": "impar", producerParity: "par"});
  const last = await user.get();
  await observe(env, expected("odd", "even"));
  await source("unknown").create(initial);
  await stale(deleted);
  await wait(1200);
  assert.deepEqual((await profile(env).get()).data(), expected("odd", "even"));
  assert.equal((await profile("unknown").get()).exists, false);
  assert.ok(devTime.isEqual((await profile("develop").get()).updateTime));
  for (const original of [...originals, last]) {
    assert.ok(original.updateTime.isEqual((await original.ref.get()).updateTime));
  }
  console.log("PASS rapid changes, environment isolation and unchanged sources, legacy and order");
  // The seven consumers include two managers. Two other members rotate as producers.
  for (const swap of [false, true]) {
    const batch = db.batch();
    const checks = [];
    for (let i = 0; i < 9; i++) {
      const id = "turn-" + i;
      const even = (i < 3 || i === 7) !== swap;
      const parity = even ? "even" : "odd";
      const manager = i === 5 || i === 6;
      const roles = i < 5 ? ["member"] : ["member", "producer"];
      const row = {...expected(i < 7 ? parity : null, i >= 7 ? parity : null),
        userId: id, roles, isCommonPurchaseManager: manager};
      const value = {...initial, roles, isCommonPurchaseManager: manager,
        ecoCommitment: row.ecoCommitment, producerParity: row.producerParity};
      batch.set(user.parent.doc(id), value);
      checks.push(() => observe(env, row, profile(env).parent.doc(id)));
    }
    await batch.commit();
    await Promise.all(checks.map(check => check()));
  }
  console.log("PASS nine W53 profiles, 3/4 to 4/3 consumers, both producers exchanged, managers preserved");
}
run().catch(error => { console.error(error); process.exitCode = 1; }).finally(() => db.terminate());
