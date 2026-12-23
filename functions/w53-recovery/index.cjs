"use strict";
const {onSchedule} = require("firebase-functions/v2/scheduler");
const logger = require("firebase-functions/logger");
const {Firestore, Timestamp} = require("@google-cloud/firestore");
const {project, start, snapshot} = require("../w53-develop/audit.cjs");
const {path, audit} = require("../w53-develop/close.cjs");
const {options} = require("./recovery.cjs");
const {attempt, rehearsal} = require("./runner.cjs");

exports.recoverW53Develop = onSchedule(options, async event => {
  if (process.env.GCLOUD_PROJECT !== project) throw Error("Unexpected project");
  const now = Date.now();
  if (now < start) {
    for (const result of await rehearsal()) {
      logger.info("PRUEBA W53 Develop", {w53Recovery: "TEST_" + result.status, slot: result.slot});
    }
    return;
  }
  if (now >= start + 86400000) return;
  const db = new Firestore({projectId: project, databaseId: "(default)"});
  try {
    const doc = db.doc(path);
    const result = await attempt(event, {
      reference: {get: () => doc.get(), create: value => doc.create(value)},
      readAt: ms => snapshot(db, undefined, {includeClose: true, readTime: Timestamp.fromMillis(ms)}),
      clock: Date.now,
    });
    const details = {...result, w53Recovery: result.status};
    if (result.status === "URGENT") logger.error("W53 Develop sin confirmar", details);
    else if (result.status === "RETRY") logger.warn("W53 Develop pendiente", details);
    else logger.info("W53 Develop referencia comprobada", details);
    if (result.status === "RECOVERED") {
      try {
        const {weeks, findings, changes, stock} = await audit(db, Date.now(), {create: false});
        logger.info("W53 Develop recovery audit", {weeks: weeks.map(w => w.week),
          flagged: findings.length, closeChanges: changes.length, stockReviews: stock.length});
      } catch {
        logger.error("W53 Develop revisar auditoría posterior", {w53Recovery: "REVIEW"});
      }
    }
  } finally {
    await db.terminate();
  }
});
