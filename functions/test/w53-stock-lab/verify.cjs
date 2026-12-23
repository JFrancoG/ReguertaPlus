"use strict";
const assert = require("node:assert/strict");
const {setTimeout: pause} = require("node:timers/promises");
const {randomUUID} = require("node:crypto");
const {Firestore} = require("@google-cloud/firestore");
const {initializeApp} = require("firebase/app");
const {getFirestore, connectFirestoreEmulator, doc, setDoc, deleteDoc, updateDoc,
  runTransaction, disableNetwork, enableNetwork, onSnapshot, setLogLevel} = require("firebase/firestore");
const {stockLab} = require("./index.cjs");
const projectId = "demo-w53-lab";
assert.equal(process.env.GCLOUD_PROJECT, projectId);
assert.equal(process.env.FIRESTORE_EMULATOR_HOST, "127.0.0.1:52936");
const db = new Firestore({projectId});
const app = initializeApp({projectId});
const client = getFirestore(app);
connectFirestoreEmulator(client, "127.0.0.1", 52936);
setLogLevel("silent");
const root = "develop/collections/";
const key = randomUUID();
const product = db.doc(root + "products/" + key);
const header = doc(client, root + "orders/" + key);
const line = (suffix) => doc(client, root + "orderLines/" + key + suffix);
const order = {week: 1, userId: "buyerios"};
const row = {...order, orderId: key, productId: key, quantity: 1};
const denied = (p) => assert.rejects(p, {code: "permission-denied"});
const replay = () => stockLab.run({id: "same-event", data: {after: {data: () => row}}});

async function expectStock(stock, applied, status = "ok") {
  for (let i = 0; i < 100; i++) {
    const receipts = await db.collection("stockLab").where("orderId", "==", key).get();
    if (receipts.size === 1 && receipts.docs[0].get("status") === status &&
        receipts.docs[0].get("applied") === applied) {
      assert.equal((await product.get()).get("stock"), stock);
      console.log(status, {stock, applied});
      return;
    }
    await pause(100);
  }
  assert.fail("Missing receipt or incorrect stock");
}

async function run() {
  const gate = db.doc("develop/w53Gate");
  if (!(await gate.get()).exists) await gate.create({open: true, week: 1});
  await product.create({stock: 10});
  await denied(setDoc(header, {...order, week: 53}));
  await setDoc(header, order);
  await denied(setDoc(line("late"), {...row, week: 53}));
  await denied(updateDoc(doc(client, product.path), {stock: 9}));
  await setDoc(line("one"), row);
  await expectStock(9, 1);
  // Legacy iOS makes this separate transaction after line creation.
  const adjust = (delta) => runTransaction(client, async (tx) => {
    const target = doc(client, product.path);
    const count = (await tx.get(target)).data().stock;
    tx.update(target, {stock: count + delta});
  });
  await denied(adjust(-1));
  await denied(adjust(1));
  await Promise.all([replay(), replay(), replay()]);
  await expectStock(9, 1);
  await disableNetwork(client);
  let stop;
  const pending = new Promise((resolve, reject) => {
    stop = onSnapshot(line("retry"), {includeMetadataChanges: true}, (snap) => {
      if (snap.metadata.hasPendingWrites) resolve();
    }, reject);
  });
  const queued = setDoc(line("retry"), row);
  try {
    await pending;
    assert.equal((await db.doc(line("retry").path).get()).exists, false);
    await expectStock(9, 1);
  } finally {
    stop();
    await enableNetwork(client);
  }
  await queued;
  await expectStock(9, 1, "duplicate-review");
  assert.equal((await db.doc(line("retry").path).get()).exists, true);
  await deleteDoc(line("retry"));
  await expectStock(9, 1);
  await updateDoc(line("one"), {quantity: 3});
  await expectStock(7, 3);
  await updateDoc(line("one"), {quantity: 11});
  await expectStock(7, 3, "insufficient");
  assert.equal((await db.doc(line("one").path).get()).get("quantity"), 11);
  await deleteDoc(line("one"));
  await expectStock(10, 0);
  await replay();
  await expectStock(10, 0);

  // A new header loses the original identity. Reproduce the risk, then undo it.
  await setDoc(line("one"), row);
  await expectStock(9, 1);
  const retryId = randomUUID();
  await setDoc(doc(client, root + "orders/" + retryId), order);
  await setDoc(line("otherHeader"), {...row, orderId: retryId});
  for (let i = 0; i < 100 && (await product.get()).get("stock") === 9; i++) await pause(100);
  await expectStock(8, 1);
  console.log("new header: identical purchase counted twice");
  await deleteDoc(line("otherHeader"));
  for (let i = 0; i < 100 && (await product.get()).get("stock") === 8; i++) await pause(100);
  await expectStock(9, 1);

  // Negative control: permit the client's debit on an isolated second SKU.
  const control = db.doc(root + "products/doubleDebitControl");
  await control.create({stock: 10});
  await setDoc(line("control"), {...row, productId: control.id});
  for (let i = 0; i < 100 && (await control.get()).get("stock") === 10; i++) await pause(100);
  assert.equal((await control.get()).get("stock"), 9);
  await runTransaction(client, async (tx) => {
    const target = doc(client, control.path);
    const count = (await tx.get(target)).data().stock;
    tx.update(target, {stock: count - 1});
  });
  assert.equal((await control.get()).get("stock"), 8);
  console.log("negative control: two writers, one unit, stock 10 -> 8");
}

run().then(() => process.exit(0), (error) => {
  console.error(error);
  process.exit(1);
});
