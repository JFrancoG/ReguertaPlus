"use strict";
const assert = require("node:assert/strict");
const {setTimeout: wait} = require("node:timers/promises");
const {Firestore} = require("@google-cloud/firestore");
const {initializeApp} = require("firebase/app");
const {getFirestore, connectFirestoreEmulator, doc, setDoc, updateDoc, deleteDoc, setLogLevel,
  disableNetwork, enableNetwork, getDocFromServer, runTransaction} = require("firebase/firestore");
const {activate, jan, ts} = require("./cycle.cjs");
const opening = 9;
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
const producer = getFirestore(initializeApp({projectId}, "producer"));
connectFirestoreEmulator(producer, "127.0.0.1", 52936, {mockUserToken: {sub: "farm"}});
const supply = (id, units, productId = "apple") => setDoc(doc(producer, "w01Restocks", id),
  {producer: "farm", productId, units, cycle: "2027-W01"});
const journal = async id => (await receipt(id).collection("movements").orderBy("version").get()).docs.map(d => d.data());

async function run() {
  const batch = db.batch();
  for (const id of ["apple","basket","other"]) {
    batch.create(db.doc(product(id).path), {stock: 10, userId: id === "other" ? "another" : "farm"});
    batch.create(receipt(id), {cycle: "2027-W01", opening: 10, settled: 10, replenished: 0, corrections: 0});
  }
  await batch.commit();
  await activate(db, opening, true);
  await denied(adjust("apple", 1));
  await denied(supply("early", 1));
  await gate.update({receiptsOnly: true});
  await denied(supply("wrong", 1, "other"));
  await denied(supply("negative", -1));
  await denied(updateDoc(doc(producer, product("apple").path), {stock: 14}));
  await denied(setDoc(doc(client,"balances/apple/movements/1"), {delta: 99}));
  await denied(setDoc(doc(client,"w01Restocks/spoof"), {producer: "farm", productId: "apple", units: 1, cycle: "2027-W01"}));
  await setDoc(header("i"), order());
  await setDoc(line("one"), row("i","apple"));
  await check("apple",[9,1,1,"ok"]);
  // A late legacy transaction after the worker debit must not debit again.
  await adjust("apple",-1);
  await check("apple",[9,1,2,"ok"]);
  await setDoc(line("copy"), row("i","apple"));
  await check("apple",[9,1,2,"duplicate-review"]);
  await issues(["duplicate-review:apple"]);
  await supply("box1", 3);
  await check("apple",[12,1,3,"duplicate-review"]);
  await denied(supply("box1",3));
  await denied(supply("box1",4));
  await denied(deleteDoc(doc(producer,"w01Restocks/box1")));
  await denied(getDocFromServer(doc(client,"balances/apple/movements/1")));
  await deleteDoc(line("one"));
  await check("apple",[12,1,3,"ok"]);
  // The return and a delivery of the same size must be counted separately.
  await Promise.all([adjust("apple",1), supply("box2",1), deleteDoc(line("copy"))]);
  await eventually("return plus delivery", async () => {
    const s = await receipt("apple").get();
    return [s.get("replenished"),s.get("units"),s.get("settled"),(await db.doc(product("apple").path).get()).get("stock")];
  }, [4,0,14,14]);
  await adjust("apple",1);
  await eventually("extra return", async () => (await db.doc(product("apple").path).get()).get("stock"),14);

  // Replay Xiaomi cancellation when duplicate detection preceded any debit.
  await setDoc(line("b1"), row("i","basket"));
  await setDoc(line("b2"), row("i","basket"));
  await adjust("basket",1);
  await deleteDoc(line("b1"));
  await deleteDoc(line("b2"));
  await eventually("cancel before settlement", async () => {
    const s = await receipt("basket").get();
    return [(await db.doc(product("basket").path).get()).get("stock"),s.get("units"),s.get("status")];
  }, [10,0,"ok"]);
  // An isolated late credit after cancellation must be reversed once.
  await adjust("basket",1);
  await eventually("surplus after cancellation", async () =>
    (await db.doc(product("basket").path).get()).get("stock"),10);
  assert.ok((await journal("basket")).some(e => e.observed === 11 && e.after === 10));
  await disableNetwork(client);
  const queued = setDoc(line("offline"),row("i","apple", "buyerios",2));
  await supply("box3", 2);
  await eventually("delivery while offline",async () => (await db.doc(product("apple").path).get()).get("stock"),16);
  assert.equal((await db.doc(line("offline").path).get()).exists,false);
  await enableNetwork(client);
  await queued;
  await eventually("offline order",async () => (await db.doc(product("apple").path).get()).get("stock"),14);
  await setDoc(line("different"),row("i","apple"));
  await issues(["conflicting-quantity:apple","duplicate-review:apple"]);
  assert.equal((await db.doc(product("apple").path).get()).get("stock"),14);
  await deleteDoc(line("different"));
  await issues([]);
  await setDoc(header("a"),order("buyerandroid"));
  await setDoc(line("second"),row("a","apple","buyerandroid",1));
  await eventually("second buyer",async () => (await db.doc(product("apple").path).get()).get("stock"),13);
  await updateDoc(line("second"),{quantity: 2, subtotal: 5});
  await eventually("quantity increase",async () => (await db.doc(product("apple").path).get()).get("stock"),12);
  await updateDoc(line("second"),{quantity: 1, subtotal: 2.5});
  await eventually("quantity decrease",async () => (await db.doc(product("apple").path).get()).get("stock"),13);
  const log = await journal("apple");
  let balance = 10;
  for (const [index, e] of log.entries()) {
    assert.equal(e.version,index+1);
    assert.equal(e.before,balance);
    assert.ok(e.at.toMillis() > 0);
    balance += e.movements.reduce((a,m) => a+m.delta,0);
    assert.equal(e.after,balance);
    assert.equal(e.observed+e.adjustment,balance);
  }
  const moves = log.flatMap(e => e.movements);
  assert.equal(balance,13);
  assert.deepEqual(moves.filter(m => m.kind === "restock").map(m => m.delivery),["box1","box2","box3"]);
  assert.deepEqual(moves.filter(m => m.order === "i").map(m => m.delta),[-1,1,-2]);
  assert.deepEqual(moves.filter(m => m.order === "a").map(m => m.delta),[-1,-1,1]);
  assert.ok(log.some(e => e.observed === 8 && e.after === 9 && e.movements.length === 0));
  await tick(jan(11));
  await denied(supply("late", 3));
  await denied(adjust("apple",-1));
  await denied(deleteDoc(line("offline")));
  await eventually("close", async () => (await review.get()).get("closed"),true);
  // A subsequent cycle owns the catalog once W01 has closed.
  await db.doc(product("other").path).update({stock: 15});
  await tick(jan(11)+5000);
  await wait(4000);
  assert.deepEqual(await journal("apple"),log);
  assert.equal((await db.doc(product("other").path).get()).get("stock"),15);
  console.log("PASS journal replay, immutable restocks and close");
}
run().then(() => process.exit(0), err => {console.error(err); process.exit(1);});
