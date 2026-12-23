"use strict";
// Disposable W01 emulator only. A raw stock write is a provisional checkout
// projection only when every restock uses a separate, immutable delivery ID.
const {onDocumentWritten} = require("firebase-functions/v2/firestore");
const {Firestore, FieldValue} = require("@google-cloud/firestore");
const {isDeepStrictEqual: same} = require("node:util");
const {setTimeout: wait} = require("node:timers/promises");
const {inspect} = require("./inspection.cjs");
const cycle = "2027-W01";
const root = "develop/collections/";
const {plan} = require("./ledger-plan.cjs");
let db;

async function reconcile() {
  if (process.env.GCLOUD_PROJECT !== "demo-w53-lab" ||
      process.env.FIRESTORE_EMULATOR_HOST !== "127.0.0.1:52936") throw Error("Isolated emulator only");
  db ??= new Firestore({projectId: "demo-w53-lab"});
  await wait(1800);
  // Re-read the current cart and receipts on every retry. A stale event
  // cannot reapply its delta. Journal and visible stock commit together.
  return db.runTransaction(async tx => {
    const snapshot = await inspect(db, tx, {validateOnly: true});
    if (snapshot?.w.key !== cycle || !snapshot.w.enabled || snapshot.w.receiptsOnly !== true) return;
    const {summary, report, rows, states, items} = snapshot;
    // Settle accepted writes at the cut once. Later product changes must
    // never be rolled back by an old W01 invocation.
    if (report.get("closed") === true) return;
    const receipts = await tx.get(db.collection("w01Restocks"));
    const edits = snapshot.w.legacyEdits === true;
    if (edits) {
      const pending = await tx.get(db.collection("w01Proposals").where("status", "==", "pending"));
      for (const d of pending.docs) summary.issues.push("confirm-supply:" + d.id);
    }
    for (const state of states.docs) {
      const item = items.get(state.id);
      if (!item || state.get("cycle") !== cycle || item.status === "invalid") continue;
      const {error, result, fix, entry} = plan(state, item, rows, receipts.docs);
      if (error) {
        summary.issues.push(error + ":" + state.id);
        continue;
      }
      if (entry) tx.create(state.ref.collection("movements").doc(String(entry.version)), entry);
      if (edits && item.doc.get("w01Managed") !== true) {
        // Restoring the marker and recording the absolute value must be atomic.
        // Project only confirmed units, even if an order changed while offline.
        const ref = db.collection("w01Proposals").doc();
        tx.create(ref, {cycle, productId: state.id, producer: item.doc.get("userId"),
          submitted: item.doc.get("stock"), projected: result.settled, status: "pending",
          writtenAt: item.doc.updateTime, capturedAt: FieldValue.serverTimestamp()});
        tx.update(item.doc.ref, {stock: result.settled, w01Managed: true});
        summary.issues.push("confirm-supply:" + ref.id);
      } else if (fix) tx.update(item.doc.ref, {stock: result.settled});
      if (Object.entries(result).some(([k,v]) => !same(state.get(k),v))) tx.update(state.ref, result);
    }
    summary.issues.sort();
    if (!same(summary, report.data())) tx.set(report.ref, summary);
  });
}

// A rejection changes the report without touching lines or stock.
exports.ledgerResults = onDocumentWritten("w01Results/{id}", reconcile);
exports.ledgerLines = onDocumentWritten(root + "orderLines/{id}", reconcile);
exports.ledgerOrders = onDocumentWritten(root + "orders/{id}", reconcile);
exports.ledgerStock = onDocumentWritten(root + "products/{id}", event => {
  const {before, after} = event.data;
  if (before.get("stock") !== after.get("stock") ||
      before.get("w01Managed") !== after.get("w01Managed")) return reconcile();
});
exports.ledgerRestocks = onDocumentWritten("w01Restocks/{id}", reconcile);
exports.ledgerClock = onDocumentWritten("develop/labClock", reconcile);
exports.ledgerProposals = onDocumentWritten("w01Proposals/{id}", event => {
  // Dismissals have no receipt to trigger the review refresh.
  if (event.data.after.get("status") === "dismissed") return reconcile();
});
