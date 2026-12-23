"use strict";
// Synthetic W01 only. No imports from the shared Functions entry point.
const {onDocumentWritten} = require("firebase-functions/v2/firestore");
const {Firestore} = require("@google-cloud/firestore");
const {setTimeout: pause} = require("node:timers/promises");
const {settlement} = require("./settlement.cjs");
const root = "develop/collections/";
const projectId = "demo-w53-lab";
let db;

async function settle(id) {
  if (process.env.GCLOUD_PROJECT !== projectId ||
      process.env.FIRESTORE_EMULATOR_HOST !== "127.0.0.1:52936") throw Error("USB lab only");
  if (typeof id !== "string" || !id || id.includes("/")) throw Error("Invalid product");
  db ??= new Firestore({projectId});
  // Allow the independent legacy stock transaction to finish. This is not a lock.
  await pause(1800);
  const product = db.doc(root + "products/" + id);
  const receipt = db.doc("balances/" + id);
  return db.runTransaction(async (tx) => {
    const [gate, item, state] = await tx.getAll(db.doc("develop/w53Gate"), product, receipt);
    if (!gate.get("open") || gate.get("week") !== 1 || !item.exists || !state.exists) return;
    const available = item.get("stock");
    const rows = await tx.get(db.collection(root + "orderLines").where("productId", "==", id));
    const buyers = new Set();
    let units = 0;
    let status = "ok";
    for (const doc of rows.docs) {
      const row = doc.data();
      if (row.week !== 1) continue;
      if (!Number.isSafeInteger(row.quantity) || row.quantity <= 0 ||
          typeof row.orderId !== "string" || !row.orderId || row.orderId.includes("/")) {
        status = "invalid";
        break;
      }
      const header = await tx.get(db.doc(root + "orders/" + row.orderId));
      if (header.get("week") !== 1 || header.get("userId") !== row.userId) {
        status = "invalid";
        break;
      }
      if (buyers.has(row.userId)) status = "duplicate-review";
      buyers.add(row.userId);
      units += row.quantity;
    }
    const {fix, result} = settlement(state.data(), available, units, status);
    if (fix) tx.update(product, {stock: result.settled});
    if (Object.entries(result).some(([k, v]) => state.get(k) !== v)) tx.update(receipt, result);
    return result;
  });
}
exports.balanceLines = onDocumentWritten(root + "orderLines/{id}", (event) => {
  const row = event.data.after.data() || event.data.before.data();
  if (row.week === 1) return settle(row.productId);
});
exports.balanceProducts = onDocumentWritten(root + "products/{id}", (event) => {
  const {before, after} = event.data;
  if (before.exists && after.exists && before.get("stock") !== after.get("stock")) {
    return settle(event.params.id);
  }
});
