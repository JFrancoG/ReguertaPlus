"use strict";
const {onSchedule} = require("firebase-functions/v2/scheduler");
const logger = require("firebase-functions/logger");
const {GoogleAuth} = require("google-auth-library");
const {project, check} = require("./backup.cjs");

exports.watchW53RotationDevelop = onSchedule({
  schedule: "0 1 4 1 *", timeZone: "Europe/Madrid", region: "europe-west1",
  retryCount: 0, timeoutSeconds: 90, maxInstances: 1, concurrency: 1,
}, async () => {
  if (process.env.GCLOUD_PROJECT !== project) throw Error("Unexpected project");
  const auth = new GoogleAuth({scopes: ["https://www.googleapis.com/auth/logging.read"]});
  const rotationBackup = await check(async data => {
    const response = await auth.request({
      url: "https://logging.googleapis.com/v2/entries:list", method: "POST",
      timeout: 12000, retry: false, data,
    });
    return response.data;
  }, Date.now());
  if (rotationBackup === "SKIP") return;
  if (rotationBackup === "MISSING" || rotationBackup === "UNKNOWN") {
    logger.error("W53 Develop verification unconfirmed", {rotationBackup});
  } else {
    logger.info("W53 Develop verification backup", {rotationBackup});
  }
});
