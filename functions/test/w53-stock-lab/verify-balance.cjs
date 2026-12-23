"use strict";
const assert = require("node:assert/strict");
const {setTimeout: pause} = require("node:timers/promises");
const {Firestore} = require("@google-cloud/firestore");
const {initializeApp} = require("firebase/app");
const {getFirestore, connectFirestoreEmulator, doc, setDoc, deleteDoc, updateDoc,
  setLogLevel, runTransaction} = require("firebase/firestore");
const {balanceLines} = require("./balance.cjs");
const projectId = "demo-w53-lab";
assert.equal(process.env.GCLOUD_PROJECT, projectId);
assert.equal(process.env.FIRESTORE_EMULATOR_HOST, "127.0.0.1:52936");
const db = new Firestore({projectId});
const client = getFirestore(initializeApp({projectId}));
connectFirestoreEmulator(client, "127.0.0.1", 52936);
setLogLevel("silent");
const root = "develop/collections/";
const header = (id) => doc(client, root + "orders/" + id);
const product = (id) => doc(client, root + "products/" + id);
const line = (id) => doc(client, root + "orderLines/" + id);
const balance = (id) => db.doc("balances/" + id);
const order = (userId) => ({week: 1, userId});
const row = (id, user = "buyerios", quantity = 1) =>
  ({...order(user), orderId: user, productId: id, quantity});
async function seed(id) {
  await balance(id).create({opening: 10, settled: 10, replenished: 0, corrections: 0});
  await db.doc(product(id).path).create({stock: 10});
}
async function check(id, stock, units, corrections, status = "ok") {
  let actual;
  for (let n = 0; n < 120; n++) {
    const [item, receipt] = await db.getAll(db.doc(product(id).path), balance(id));
    actual = [item.get("stock"), receipt.get("units"), receipt.get("corrections"), receipt.get("status")];
    if (JSON.stringify(actual) === JSON.stringify([stock, units, corrections, status])) {
      console.log(id, ...actual);
      return;
    }
    await pause(100);
  }
  assert.deepEqual(actual, [stock, units, corrections, status]);
}
const adjust = (id, delta) => runTransaction(client, async (tx) => {
  const count = (await tx.get(product(id))).get("stock");
  tx.update(product(id), {stock: count + delta});
});
async function run() {
  const gate = db.doc("develop/w53Gate");
  if (!(await gate.get()).exists) await gate.create({open: true, week: 1});
  await assert.rejects(setDoc(header("closed"), {...order("buyerios"), week: 53}),
    {code: "permission-denied"});
  for (const id of ["buyerios", "buyerandroid", "retry"]) {
    await setDoc(header(id), order(id === "retry" ? "buyerios" : id));
  }
  await Promise.all(["mixed", "late", "restock", "short", "manual", "offset", "early"].map(seed));
  await assert.rejects(setDoc(line("closed"), {...row("mixed"), week: 53}),
    {code: "permission-denied"});
  await Promise.all([setDoc(line("one"), row("mixed")),
    setDoc(line("two"), row("mixed", "buyerandroid", 2))]);
  await adjust("mixed", -1);
  await check("mixed", 7, 3, 1);
  const event = {id: "repeat", data: {after: {data: () => row("mixed")}}};
  await Promise.all([balanceLines.run(event), balanceLines.run(event)]);
  await check("mixed", 7, 3, 1);
  await setDoc(line("retry"), {...row("mixed"), orderId: "retry"});
  await check("mixed", 7, 4, 1, "duplicate-review");
  await deleteDoc(line("retry"));
  await check("mixed", 7, 3, 1);
  await adjust("mixed", 1);
  await deleteDoc(line("one"));
  await check("mixed", 8, 2, 1);
  await deleteDoc(line("two"));
  await check("mixed", 10, 0, 2);
  await setDoc(line("late"), row("late"));
  await check("late", 9, 1, 1);
  await adjust("late", -1);
  await check("late", 8, 1, 1, "unexplained");
  const batch = db.batch();
  batch.update(balance("restock"), {replenished: 4});
  batch.update(db.doc(product("restock").path), {stock: 14});
  await batch.commit();
  await check("restock", 14, 0, 0);
  await setDoc(line("restock"), row("restock", "buyerandroid"));
  await check("restock", 13, 1, 1);
  await adjust("manual", 4);
  await check("manual", 14, 0, 0, "unexplained");
  // Same observed 9 as an iOS sale, but here the buyer does not decrement.
  // A separate loss and an Android purchase should have left 8.
  await Promise.all([adjust("offset", -1), setDoc(line("offset"), row("offset", "buyerandroid"))]);
  await check("offset", 9, 1, 0);
  console.log("negative control: unrelated loss masked by a sale");
  // A queued product update has no order/week. The lab permits the write
  // even though the corresponding W53 line is forbidden.
  await adjust("early", -1);
  await check("early", 9, 0, 0, "unexplained");
  await setDoc(line("short"), row("short", "buyerandroid", 11));
  await check("short", 10, 11, 0, "shortage");
}
run().then(() => process.exit(0), (error) => {
  console.error(error);
  process.exit(1);
});
