"use strict";
const {project, start, snapshot} = require("../w53-develop/audit.cjs");
const {path, seal, reconcile} = require("../w53-develop/close.cjs");
const {validate} = require("../w53-watch/validate.cjs");
const {plan, simulate, check, inventory} = require("../w53-rotation/plan.cjs");
const {receipt, prepare} = require("../w53-rotation/rotate.cjs");
const minute = m => start + m * 60000;
// Digests of the approved parity fields in all three Develop collections.
const approved = {
  before: "24d318cfbf6b1c02eb4d2ffb4678d46e60695fc43f92f33d89849eef204d8d74",
  after: "b93633a54550cbea3b095df49b4dcfe26e64b2b1515915895400fed3c66bae35",
};

function verify({close, receipts, maps, data}, now, pins = approved) {
  const status = validate(close);
  check(status === "OK", status);
  check(receipts.length === 1 && receipts[0].ref.path === receipt, "RECEIPT_COUNT");
  const [doc] = receipts;
  const r = doc.data(), saved = close.data();
  const at = doc.createTime.toMillis();
  // The server timestamp is the request time, which can precede the commit.
  const requested = r.committedAt?.toMillis?.();
  check(doc.createTime.isEqual(doc.updateTime) && requested >= minute(22) &&
    Math.abs(at - requested) <= 5000 &&
    at >= Math.max(minute(22), close.createTime.toMillis()) && at <= now && at < minute(60), "RECEIPT_TIME");
  check(r.baseline === saved.sha256 && r.before === pins.before && r.after === pins.after &&
    r.consumers === 8 && r.producers === 2, "RECEIPT_CONTENT");
  const current = plan(maps, pins.expected);
  check(current.swapped && current.before === r.after, "PARITY");
  const audit = reconcile(saved, data, now, pins.expected);
  check(audit.swapped && !audit.changes.length && !audit.stock.length &&
    !audit.findings.some(f => f.week === 53) &&
    audit.weeks.some(w => w.week === 53 && w.pending === 0), "RECONCILIATION");
  return {consumers: current.consumers, producers: current.producers, active: current.active};
}

function rehearsal({close, receipts, maps, data}, pins = approved) {
  check(!close.exists && !receipts.length, "ALREADY_CLOSED");
  const stamp = m => ({toMillis: () => minute(m), isEqual(other) { return this === other; }});
  const t = stamp(15), commit = stamp(22);
  const saved = seal(data, pins.expected);
  const baseline = {exists: true, createTime: t, updateTime: t, data: () => saved};
  const {record} = prepare(baseline, data, maps, undefined, minute(22), pins.expected);
  const {next} = simulate(maps, pins.expected);
  const doc = {ref: {path: receipt}, createTime: commit, updateTime: commit,
    data: () => ({...record, committedAt: commit})};
  const sample = {close: baseline, receipts: [doc], maps: next, data: {...data, users: next[0]}};
  const result = verify(sample, minute(55), pins);
  try {
    verify({...sample, receipts: []}, minute(55), pins);
  } catch (e) {
    if (e.message === "RECEIPT_COUNT") return result;
    throw e;
  }
  throw Error("MISSED_FAILURE");
}

async function read(db) {
  check(db.projectId === project, "PROJECT");
  return db.runTransaction(async tx => {
    const close = await tx.get(db.doc(path));
    const receipts = (await tx.get(db.collection(path + "/rotations").limit(2))).docs;
    const maps = await inventory(tx, db);
    const data = await snapshot(db, undefined, {transaction: tx, includeClose: true});
    return {close, receipts, maps, data};
  }, {readOnly: true});
}
module.exports = {read, verify, rehearsal, minute};
