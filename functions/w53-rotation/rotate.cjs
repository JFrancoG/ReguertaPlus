"use strict";
const {onSchedule} = require("firebase-functions/v2/scheduler");
const {Firestore, FieldValue} = require("@google-cloud/firestore");
const {validate} = require("../w53-watch/validate.cjs");
const {snapshot, project, start} = require("../w53-develop/audit.cjs");
const {path, reconcile} = require("../w53-develop/close.cjs");
const {inventory, plan, simulate, roots, check} = require("./plan.cjs");

const receipt = path + "/rotations/2027-W01";
const slots = [22, 30, 40, 50];
const options = {schedule: slots.join(",") + " 0 4 1 *", timeZone: "Europe/Madrid",
  maxInstances: 1, concurrency: 1, region: "europe-west1", retryCount: 0, timeoutSeconds: 90};
function inWindow(event, now) {
  const slot = Math.floor((Date.parse(event.scheduleTime) - start) / 60000);
  const elapsed = (now - start) / 60000;
  return slots.includes(slot) && elapsed >= slot && elapsed < slot + 8;
}

function prepare(doc, data, maps, prior, now, expected) {
  const status = validate(doc);
  check(status === "OK", status);
  const saved = doc.data();
  const current = plan(maps, expected);
  if (prior) {
    check(current.swapped && prior.baseline === saved.sha256 && current.before === prior.after,
      "RECEIPT_DRIFT");
    return {state: "already-applied"};
  }
  check(!current.swapped, "SWAPPED_WITHOUT_RECEIPT");
  const report = reconcile(saved, data, now, expected);
  check(!report.swapped && !report.changes.length && !report.stock.length &&
    !report.findings.some(f => f.week === 53) &&
    report.weeks.some(w => w.week === 53 && w.pending === 0), "REVIEW_CLOSE");
  const {result} = simulate(maps, expected);
  const {patches, before, after, consumers, producers} = result;
  return {state: "ready", patches,
    record: {baseline: saved.sha256, before, after, consumers, producers}};
}

async function rotate(db, event, clock = Date.now, expected, readClose = d => d) {
  check(db.projectId === project, "PROJECT");
  if (!inWindow(event, clock())) return "outside-window";
  return db.runTransaction(async tx => {
    const doc = readClose(await tx.get(db.doc(path)));
    if (!doc.exists) return "waiting-for-close";
    const prior = (await tx.get(db.doc(receipt))).data();
    const maps = await inventory(tx, db);
    const data = await snapshot(db, undefined, {transaction: tx, includeClose: true});
    const result = prepare(doc, data, maps, prior, clock(), expected);
    if (result.state !== "ready") return result.state;
    check(inWindow(event, clock()), "EXPIRED");
    for (const {i, id, key, to} of result.patches) {
      tx.update(db.collection(roots[i]).doc(id), key, to);
    }
    tx.create(db.doc(receipt), {...result.record, committedAt: FieldValue.serverTimestamp()});
    return "applied";
  });
}

// No manual date override or live rehearsal endpoint.
exports.rotateW53Develop = onSchedule(options, async event => {
  check(process.env.GCLOUD_PROJECT === project, "PROJECT");
  const now = Date.now();
  if (now >= start && !inWindow(event, now)) return;
  const db = new Firestore({projectId: project, databaseId: "(default)"});
  try {
    // A pre-close Scheduler test can only read Develop and simulate in memory.
    if (now < start) {
      const report = await require("./preview.cjs").preview(db);
      require("firebase-functions/logger").info("W53 Develop rotation rehearsal", report);
      return;
    }
    const state = await rotate(db, event);
    if (state === "waiting-for-close") throw Error("W53 reference missing");
    console.info("W53 Develop rotation", state);
  } finally {
    await db.terminate();
  }
});
Object.assign(exports, {rotate, prepare, receipt, inWindow});
