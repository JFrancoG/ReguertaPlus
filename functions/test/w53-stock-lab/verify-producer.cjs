"use strict";
const assert = require("node:assert/strict");
const {setTimeout: wait} = require("node:timers/promises");
const {Firestore} = require("@google-cloud/firestore");
const {initializeApp} = require("firebase/app");
const {getFirestore, connectFirestoreEmulator, doc, setDoc, updateDoc, setLogLevel,
  disableNetwork, enableNetwork} = require("firebase/firestore");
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
const issues = expected => eventually("review", async () => (await review.get()).get("issues"), expected);
const journal = async id => (await receipt(id).collection("movements").orderBy("version").get()).docs.map(d => d.data());
const {confirm} = require("./confirm-producer.cjs");
const metadata = {name: "apple", price: 2.5, userId: "farm"};
const apple = product("apple");
function signedIn(sub) {
  const instance = getFirestore(initializeApp({projectId}, sub));
  connectFirestoreEmulator(instance, "127.0.0.1", 52936, {mockUserToken: {sub}});
  return instance;
}
const owner = signedIn("farmer");
const edit = (stock, actor = owner, extra = {}) =>
  setDoc(doc(actor, apple.path), {...metadata, stock, ...extra});
const settled = stock => eventually("catalog and ledger", async () => {
  const [p, b] = await db.getAll(db.doc(apple.path), receipt("apple"));
  return [p.get("stock"), p.get("w01Managed"), b.get("settled")];
}, [stock, true, stock]);
async function pending(submitted, projected) {
  let id;
  await eventually("one pending edit", async () => {
    const q = await db.collection("w01Proposals").where("status","==","pending").get();
    id = q.docs[0]?.id;
    return q.docs.map(d => [d.get("submitted"), d.get("projected")]);
  }, [[submitted, projected]]);
  await issues(["confirm-supply:" + id]);
  await settled(projected);
  return id;
}
async function run() {
  await db.doc(apple.path).create({...metadata, stock: 10, w01Managed: true});
  await receipt("apple").create({cycle: "2027-W01", opening: 10, settled: 10, replenished: 0, corrections: 0});
  await activate(db, opening);
  await gate.update({receiptsOnly: true, legacyEdits: true, producers: {farmer: "farm", outsider: "other"}});
  await denied(edit(13, client));
  await denied(edit(13, signedIn("outsider")));
  await denied(edit(13, owner, {price: 5}));
  await denied(updateDoc(doc(owner, apple.path), {stock: 13}));
  await denied(setDoc(doc(owner,"w01Restocks/fake"), {producer: "farm", productId: "apple", units: 3, cycle: "2027-W01"}));
  await edit(13);
  const first = await pending(13, 10);
  await denied(updateDoc(doc(owner,"w01Proposals",first), {status: "confirmed"}));
  await assert.rejects(confirm(db, first, "A", -1), /Invalid confirmation/);
  await confirm(db, first, "A", 3);
  await assert.rejects(confirm(db, first, "B", 3), /Already used/);
  await settled(13);
  await issues([]);

  await disableNetwork(owner);
  const queued = edit(16);
  await setDoc(header("i"), order());
  await setDoc(line("one"), row("i","apple"));
  await settled(12);
  await enableNetwork(owner);
  await queued;
  const second = await pending(16, 12);
  await assert.rejects(confirm(db, second, "A", 3), /Already used/);
  await confirm(db, second, "B", 3);
  await settled(15);
  await edit(15);
  await confirm(db, await pending(15, 15), "C", 1);
  await settled(16);
  await edit(16);
  await confirm(db, await pending(16, 16), "noop", 0);
  await issues([]);
  await settled(16);
  assert.deepEqual((await journal("apple")).flatMap(m => m.movements.map(x => x.delta)), [3,-1,3,1]);
  await edit(18);
  const last = await pending(18, 16);
  await tick(jan(11));
  await denied(edit(20));
  await assert.rejects(confirm(db, last, "late", 2), /Outside W01/);
  await eventually("closed", async () => (await review.get()).get("closed"), true);
  await issues(["confirm-supply:" + last]);
  await settled(16);
  assert.equal((await db.collection("w01Restocks").get()).size, 3);
  console.log("PASS producer permissions, offline, retry, equal value, dismissal, closure");
}
run().then(() => process.exit(0), err => {console.error(err); process.exit(1);});
