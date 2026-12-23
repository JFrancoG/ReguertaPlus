"use strict";
const assert = require("node:assert/strict");
const {setTimeout: wait} = require("node:timers/promises");
const {Firestore} = require("@google-cloud/firestore");
const {initializeApp} = require("firebase/app");
const {getFirestore, connectFirestoreEmulator, doc, setDoc, updateDoc, deleteDoc, setLogLevel,
  onSnapshot, disableNetwork, enableNetwork, getDocFromServer, getDocFromCache, runTransaction} = require("firebase/firestore");
const {activate, jan, ts} = require("./cycle.cjs");
const reopening = process.argv[2] === "true";
const opening = reopening && process.env.REYES === "TUE" ? 7 : 9;
const projectId = "demo-w53-lab";
assert.equal(process.env.GCLOUD_PROJECT, projectId);
assert.equal(process.env.FIRESTORE_EMULATOR_HOST, "127.0.0.1:52936");
const db = new Firestore({projectId});
const client = getFirestore(initializeApp({projectId}));
connectFirestoreEmulator(client, "127.0.0.1", 52936);
setLogLevel("silent");
const root = "develop/collections/";
const header = id => doc(client, root + "orders/" + id);
const line = id => doc(client, root + "orderLines/" + id);
const product = id => doc(client, root + "products/" + id);
const order = (userId = "buyerios") => ({userId, week: 1});
const row = (orderId, productId, userId, quantity = 1) =>
  ({...order(userId), orderId, productId, quantity, subtotal: 2.5 * quantity});
const tick = ms => db.doc("develop/labClock").set({now: ts(ms)});
const denied = promise => assert.rejects(promise, {code: "permission-denied"});
const review = db.doc("reviews/2027-W01");
const gate = db.doc("develop/orderWindow");
const receipt = id => db.doc("balances/" + id);

async function eventually(label, read, expected) {
  let value;
  for (let n = 0; n < 180; n++) {
    value = await read();
    if (JSON.stringify(value) === JSON.stringify(expected)) {
      console.log("PASS", label, value);
      return;
    }
    await wait(150);
  }
  assert.deepEqual(value, expected, label);
}
const check = (id, expected) => eventually(id, async () => {
  const [item, result] = await db.getAll(db.doc(product(id).path), receipt(id));
  return [item.get("stock"), result.get("units"), result.get("corrections"), result.get("status")];
}, expected);
const issues = expected => eventually("review", async () => (await review.get()).get("issues"), expected);
const adjust = (id, delta) => runTransaction(client, async tx => {
  const item = await tx.get(product(id));
  tx.update(product(id), {stock: item.get("stock") + delta});
});

async function queued(target, data, at, accepted) {
  await disableNetwork(client);
  let stop, timeout;
  try {
    const local = new Promise((resolve, reject) => {
      timeout = setTimeout(() => reject(Error("no pending mutation")), 8000);
      stop = onSnapshot(target, s => { if (s.metadata.hasPendingWrites) resolve(); }, reject);
    });
    const sending = setDoc(target, data);
    const ack = accepted ? sending : denied(sending);
    await local;
    assert.equal((await db.doc(target.path).get()).exists, false);
    await tick(at);
    await enableNetwork(client);
    await ack;
    assert.equal((await db.doc(target.path).get()).exists, accepted);
  } finally {
    clearTimeout(timeout);
    stop();
    await enableNetwork(client);
  }
}

async function run() {
  const ids = ["ios","android","duplicate","short","partial","closed","orphan","lost"];
  const seed = db.batch();
  for (const id of ids) {
    seed.create(db.doc(product(id).path), {stock: 10});
    seed.create(receipt(id), {cycle: "2027-W01", opening: 10, settled: 10, replenished: 0, corrections: 0});
  }
  seed.create(db.doc(header("historic").path), order());
  seed.create(db.doc(line("historic").path), row("historic","ios","buyerios",6));
  await seed.commit();
  await activate(db, opening, !reopening);
  if (reopening) {
    const approval = db.doc("develop/reopenApproval");
    await denied(setDoc(header("not-approved"), order()));
    await denied(setDoc(doc(client, approval.path), {ready: true}));
    await approval.set({ready: true});
    await gate.update({allowStock: true});
    await denied(setDoc(header("two-writers"), order()));
    await denied(adjust("ios", -1));
    await gate.update({allowStock: false});
  }
  await tick(jan(opening)-1);
  await denied(setDoc(header("early"), order()));
  await denied(adjust("ios",-1));
  await denied(setDoc(doc(client,"develop/orderWindow"), {enabled: true}));
  await denied(setDoc(doc(client,review.path), {issues: []}));
  await denied(setDoc(doc(client,receipt("ios").path), {opening: 300}));
  if (reopening) {
    // A cart already labelled W01 has no trustworthy creation time. Demonstrate the residual risk.
    await queued(header("undated"), order(), jan(opening), true);
    await deleteDoc(header("undated"));
    console.log("LIMIT queued W01 header from producer day accepted on arrival");
    await tick(jan(opening)-1);
    // Replay a W53 cart and an independent stock write when the W01 gate opens.
    await getDocFromServer(product("ios"));
    await disableNetwork(client);
    try {
      const queuedWrites = [
        denied(setDoc(header("old"), {...order(), week: 53})),
        denied(setDoc(line("old"), {...row("old","ios"), week: 53})),
        denied(updateDoc(product("ios"), {stock: 9})),
      ];
      assert.equal((await getDocFromCache(product("ios"))).metadata.hasPendingWrites, true);
      assert.equal((await db.doc(product("ios").path).get()).get("stock"), 10);
      await tick(jan(opening));
      await enableNetwork(client);
      await Promise.all(queuedWrites);
      assert.equal((await getDocFromServer(header("old"))).exists(), false);
      assert.equal((await getDocFromServer(line("old"))).exists(), false);
      assert.equal((await getDocFromServer(product("ios"))).get("stock"), 10);
      console.log("PASS stale checkout and independent stock replay blocked");
    } finally {
      await enableNetwork(client);
    }
  } else await tick(jan(opening));
  await denied(setDoc(header("stale"), {...order(), week: 53}));
  await setDoc(header("i"), order());
  await issues(["pending:i"]);
  await setDoc(line("i"), row("i","ios"));
  if (reopening) await denied(adjust("ios",-1));
  else await adjust("ios",-1);
  await check("ios",[9,1,reopening ? 1 : 0,"ok"]);
  await issues([]);
  await setDoc(header("a"), order("buyerandroid"));
  await queued(line("a"), row("a","android","buyerandroid",2), jan(opening)+1000,true);
  await check("android",[8,2,1,"ok"]);
  if (!reopening) {
    // A client debit arriving after the worker settled the same two units
    // must stop for review. Only the test fixture undoes the extra debit.
    await adjust("android", -2);
    await check("android", [6, 2, 1, "unexplained"]);
    await issues(["unexplained:android"]);
    await adjust("android", 2);
    await check("android", [8, 2, 1, "ok"]);
    await issues([]);
  }
  await updateDoc(line("a"), {quantity: 1, subtotal: 2.5});
  await check("android",[9,1,2,"ok"]);
  await deleteDoc(line("a"));
  await check("android",[10,0,3,"ok"]);
  if (reopening) await denied(adjust("ios",1));
  else await adjust("ios",1);
  await deleteDoc(line("i"));
  await check("ios",[10,0,reopening ? 2 : 0,"ok"]);
  await setDoc(line("d1"), row("i","duplicate"));
  await setDoc(line("d2"), row("i","duplicate"));
  await check("duplicate",[10,2,0,"duplicate-review"]);
  if (!reopening) {
    // Xiaomi returns a unit on cancellation even if duplicate review froze the debit.
    await adjust("duplicate", 1);
    await deleteDoc(line("d1"));
    await deleteDoc(line("d2"));
    await check("duplicate", [11, 0, 0, "unexplained"]);
    await issues(["pending:a", "pending:i", "unexplained:duplicate"]);
    // Restore the duplicate fixture for the close assertions below.
    await adjust("duplicate", -1);
    await setDoc(line("d1"), row("i","duplicate"));
    await setDoc(line("d2"), row("i","duplicate"));
    await check("duplicate", [10, 2, 0, "duplicate-review"]);
  }
  await setDoc(line("s"), row("i","short","buyerios",11));
  await check("short",[10,11,0,"shortage"]);
  if (reopening) await db.doc(product("lost").path).update({stock: 9});
  else await adjust("lost",-1);
  await check("lost",[9,0,0,"unexplained"]);
  await denied(setDoc(line("no-parent"), row("absent","orphan")));
  await db.doc(line("orphan").path).create(row("absent","orphan"));
  await check("orphan",[10,0,0,"invalid"]);
  await setDoc(line("p"), row("i","partial"));
  await tick(jan(11)-1);
  await queued(line("late"), row("a","closed","buyerandroid"),jan(11),false);
  await denied(adjust("partial",-1));
  await denied(updateDoc(product("closed"), {stock: 9}));
  await denied(setDoc(line("p2"), row("i","closed")));
  await denied(deleteDoc(line("p")));
  await denied(updateDoc(header("i"), {name: "late"}));
  await check("partial",[9,1,1,"ok"]);
  await check("closed",[10,0,0,"ok"]);
  await issues(["duplicate-review:duplicate","empty-at-close:a","invalid-line:orphan",
    "invalid:orphan","shortage:short","unexplained:lost"]);
  const finalReport = await review.get();
  assert.equal(finalReport.get("closed"),true);
  assert.deepEqual(finalReport.get("unverified"), [{id:"i", validLines:4}]);
  assert.equal((await getDocFromServer(line("historic"))).get("quantity"),6);
  // Fire a second close scan and require the same adjustment count.
  const version = (await receipt("partial").get()).updateTime;
  await tick(jan(11)+1000);
  await wait(4000);
  assert.ok(version.isEqual((await receipt("partial").get()).updateTime));
  assert.equal((await getDocFromServer(product("partial"))).get("stock"),9);
  await gate.update({enabled:false});
  console.log("PASS isolated legacy reconciliation and close replay");
}
run().then(() => process.exit(0), err => {console.error(err); process.exit(1);});
