"use strict";
// Small synthetic cohorts only. No imports from the deployed entry point.
const {onDocumentWritten} = require("firebase-functions/v2/firestore");
const {Firestore} = require("@google-cloud/firestore");
const {setTimeout: wait} = require("node:timers/promises");
const {isDeepStrictEqual} = require("node:util");
const {inspect} = require("./inspection.cjs");
const projectId = "demo-w53-lab";
const root = "develop/collections/";
let db;

async function reconcile() {
  if (process.env.GCLOUD_PROJECT !== projectId ||
      process.env.FIRESTORE_EMULATOR_HOST !== "127.0.0.1:52936") throw Error("Isolated emulator only");
  db ??= new Firestore({projectId});
  // Let the independent iOS transaction arrive. A later write triggers another pass.
  await wait(1800);
  return db.runTransaction(async tx => {
    const snapshot = await inspect(db, tx);
    if (!snapshot?.w.enabled) return;
    const {summary, report, updates} = snapshot;
    for (const [ref, fields] of updates) tx.update(ref, fields);
    if (!isDeepStrictEqual(report.data(), summary)) tx.set(report.ref, summary);
  });
}

exports.checkOrders = onDocumentWritten(root + "orders/{id}", reconcile);
exports.checkLines = onDocumentWritten(root + "orderLines/{id}", reconcile);
exports.checkProducts = onDocumentWritten(root + "products/{id}", event => {
  if (event.data.before.get("stock") !== event.data.after.get("stock")) return reconcile();
});
exports.checkClose = onDocumentWritten("develop/labClock", reconcile);
