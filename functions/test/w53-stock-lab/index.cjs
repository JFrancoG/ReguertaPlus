"use strict";
// Emulator-only prototype. This is not an export of the shared Functions app.
const {onDocumentWritten} = require("firebase-functions/v2/firestore");
const {Firestore} = require("@google-cloud/firestore");
const {createHash} = require("node:crypto");
const project = "demo-w53-lab";
const root = "develop/collections/";
let db;

async function reconcile(row) {
  if (process.env.GCLOUD_PROJECT !== project ||
      process.env.FIRESTORE_EMULATOR_HOST !== "127.0.0.1:52936") throw Error("Local lab only");
  if (row.week !== 1) return "excluded";
  const {orderId, productId} = row;
  for (const id of [orderId, productId]) {
    if (typeof id !== "string" || !id || id.includes("/")) throw Error("Invalid key");
  }
  db ??= new Firestore({projectId: project});
  const key = createHash("sha256").update(JSON.stringify([orderId, productId])).digest("hex");
  const receipt = db.doc("stockLab/" + key);
  const product = db.doc(root + "products/" + productId);
  return db.runTransaction(async (tx) => {
    const [gate, parent, item, last] = await tx.getAll(db.doc("develop/w53Gate"),
      db.doc(root + "orders/" + orderId), product, receipt);
    if (gate.get("week") !== 1 || parent.get("week") !== 1) return "excluded";
    // Re-read current state, including on deletion, replay and out-of-order events.
    const all = await tx.get(db.collection(root + "orderLines").where("orderId", "==", orderId));
    const lines = all.docs.filter((d) => d.get("productId") === productId);
    const previous = last.get("applied") ?? 0;
    const available = item.get("stock");
    const units = lines.length ? lines[0].get("quantity") : 0;
    let status = "ok";
    if (lines.length > 1) status = "duplicate-review";
    else if (!Number.isSafeInteger(available) || !Number.isSafeInteger(units) ||
      lines.some((d) => d.get("week") !== 1 || d.get("userId") !== parent.get("userId") ||
        units <= 0)) status = "invalid";
    else if (available + previous < units) status = "insufficient";
    const applied = status === "ok" ? units : previous;
    if (applied !== previous) tx.update(product, {stock: available + previous - applied});
    if (applied !== previous || last.get("status") !== status) {
      tx.set(receipt, {orderId, productId, applied, status});
    }
    return status;
  });
}
exports.stockLab = onDocumentWritten("develop/collections/orderLines/{id}", async (event) => {
  const {before, after} = event.data;
  const row = after.data() || before.data();
  console.log("stockLab result", await reconcile(row));
});
