"use strict";
const {Firestore} = require("@google-cloud/firestore");
const {snapshot, project, start} = require("../w53-develop/audit.cjs");
const {seal, path, unpack} = require("../w53-develop/close.cjs");
const {inventory, simulate, check} = require("./plan.cjs");
const {prepare, receipt} = require("./rotate.cjs");

async function preview(db) {
  check(db.projectId === project && !process.env.FIRESTORE_EMULATOR_HOST, "PROJECT");
  return db.runTransaction(async tx => {
    const close = await tx.get(db.doc(path));
    check(!close.exists && !(await tx.get(db.doc(receipt))).exists, "ALREADY_CLOSED");
    const maps = await inventory(tx, db);
    const data = await snapshot(db, undefined, {transaction: tx, includeClose: true});
    const baseline = seal(data);
    const time = {toMillis: () => start + 900000, isEqual: other => time === other};
    const doc = {exists: true, data: () => baseline, createTime: time, updateTime: time};
    const {patches, record} = prepare(doc, data, maps, undefined, start + 22 * 60000);
    const {result, next} = simulate(maps);
    check(prepare(doc, {...data, users: next[0]}, next, record, start + 1800000).state ===
      "already-applied", "REPLAY");
    const counts = [];
    for (const [week, group, label] of [[53, maps, "impar"], [1, next, "impar"], [2, next, "par"]]) {
      const users = [...group[0].values()];
      counts.push({week, consumers: users.filter(u => u.typeConsumer === label).length,
        producers: users.filter(u => u.typeProducer === label).length});
    }
    return {simulated: true, documents: patches.length, active: result.active,
      managers: result.managers, counts, replay: "already-applied",
      archiveLines: Object.values(unpack(baseline).lines).filter(l => l.archiveYear === 2025).length};
  }, {readOnly: true});
}
if (require.main === module) {
  check(process.argv[2] === "--read-develop" && process.argv.length === 3, "READ_ONLY");
  const db = new Firestore({projectId: project});
  preview(db).then(console.log).catch(e => {
    console.error("W53 preview failed", /^[A-Z_]+$/.test(e.message) ? e.message : "CHECK_INPUTS");
    process.exitCode = 1;
  }).finally(() => db.terminate());
}
module.exports = {preview};
