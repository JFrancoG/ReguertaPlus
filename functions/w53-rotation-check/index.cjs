"use strict";
const {onSchedule} = require("firebase-functions/v2/scheduler");
const logger = require("firebase-functions/logger");
const {Firestore} = require("@google-cloud/firestore");
const {project, start} = require("../w53-develop/audit.cjs");
const {read, verify, rehearsal, minute} = require("./verify.cjs");

exports.verifyW53RotationDevelop = onSchedule({
  schedule: "55 0 4 1 *", timeZone: "Europe/Madrid", region: "europe-west1",
  retryCount: 0, timeoutSeconds: 90, concurrency: 1, maxInstances: 1,
}, async event => {
  if (process.env.GCLOUD_PROJECT !== project) throw Error("PROJECT");
  const now = Date.now();
  if (now >= start + 86400000) return;
  const db = new Firestore({projectId: project, databaseId: "(default)"});
  try {
    if (now < start) {
      const result = rehearsal(await read(db));
      logger.info("PRUEBA W53 Develop", {rotationCheck: "TEST_OK", ...result});
      logger.info("PRUEBA W53 Develop", {rotationCheck: "TEST_FAILED", reason: "RECEIPT_COUNT"});
      return;
    }
    const slot = Date.parse(event.scheduleTime);
    if (now < minute(55)) return;
    if (!(slot >= minute(55) && slot < minute(56))) throw Error("SCHEDULE");
    const result = verify(await read(db), Date.now());
    logger.info("W53 Develop", {rotationCheck: "OK", ...result});
  } catch (e) {
    const reason = /^[A-Z_]{1,48}$/.test(e.message) ? e.message : "READ_OR_VALIDATION";
    logger.error("W53 Develop", {rotationCheck: now < start ? "TEST_ERROR" : "FAILED", reason});
    throw Error("W53 verification failed");
  } finally {
    await db.terminate();
  }
});
