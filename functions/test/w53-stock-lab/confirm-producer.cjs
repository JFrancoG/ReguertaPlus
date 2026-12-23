"use strict";
// Trusted test operator only. Units come from a separately checked delivery,
// never from the difference between the submitted and current stock.
const {FieldValue} = require("@google-cloud/firestore");
const cycle = "2027-W01";
async function confirm(db, proposal, delivery, units) {
  if (process.env.GCLOUD_PROJECT !== "demo-w53-lab" || db.projectId !== "demo-w53-lab" ||
      process.env.FIRESTORE_EMULATOR_HOST !== "127.0.0.1:52936") throw Error("Isolated emulator only");
  if (![proposal, delivery].every(id => typeof id === "string" && /^[A-Za-z0-9_-]{1,100}$/.test(id)) ||
      !Number.isSafeInteger(units) || units < 0) throw Error("Invalid confirmation");
  return db.runTransaction(async tx => {
    const [window, clock, edit, receipt] = await tx.getAll(db.doc("develop/orderWindow"),
      db.doc("develop/labClock"), db.doc("w01Proposals/" + proposal), db.doc("w01Restocks/" + delivery));
    const w = window.data();
    const now = clock.get("now").toMillis();
    if (w?.key !== cycle || w.week !== 1 || w.writer !== "collections" || !w.enabled ||
        !w.receiptsOnly || !w.legacyEdits || now < w.start.toMillis() || now >= w.end.toMillis()) {
      throw Error("Outside W01");
    }
    const e = edit.data();
    if (e?.cycle !== cycle || e.status !== "pending" || receipt.exists) throw Error("Already used or missing");
    const [product, balance] = await tx.getAll(db.doc("develop/collections/products/" + e.productId),
      db.doc("balances/" + e.productId));
    if (product.get("userId") !== e.producer || balance.get("cycle") !== cycle ||
        !Number.isSafeInteger(balance.get("opening") + balance.get("replenished") + units) ||
        units > e.submitted) throw Error("Invalid supply");
    const at = FieldValue.serverTimestamp();
    if (units) tx.create(receipt.ref, {cycle, producer: e.producer, productId: e.productId, units, proposal, at});
    tx.update(edit.ref, {status: units ? "confirmed" : "dismissed", units, delivery, at});
  });
}
module.exports = {confirm};
