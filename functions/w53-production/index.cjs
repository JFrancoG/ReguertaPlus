"use strict";
const {onSchedule} = require("firebase-functions/v2/scheduler");
const {Firestore} = require("@google-cloud/firestore");
const logger = require("firebase-functions/logger");
const {project} = require("../w53-develop/audit.cjs");
const {GoogleAuth} = require("google-auth-library");
const {report, watch} = require("./notices.cjs");
const {run, slots} = require("./workflow.cjs");

function schedule(kind) {
  return onSchedule(
    {
      schedule: slots[kind].join(",") + " 0 4 1 *",
      timeZone: "Europe/Madrid",
      region: "europe-west1",
      maxInstances: 1,
      concurrency: 1,
      timeoutSeconds: 120,
      retryCount: 0,
    },
    async (event) => {
      if (process.env.GCLOUD_PROJECT !== project) throw Error("PROJECT");
      const db = new Firestore({projectId: project, databaseId: "(default)"});
      try {
        const status = await run(db, kind, event);
        report(logger, kind, event, status);
      } catch (error) {
        const status = /^[A-Z_]{1,40}$/.test(error.message) ? error.message : "CHECK_INPUTS";
        report(logger, kind, event, "blocked");
        throw Error(status);
      } finally {
        await db.terminate();
      }
    },
  );
}
exports.closeW53Production = schedule("close");
exports.verifyW53CloseProduction = schedule("verify");
exports.recoverW53Production = schedule("recover");
exports.rotateW53Production = schedule("rotate");
exports.verifyW53RotationProduction = schedule("confirm");

exports.watchW53RotationProduction = onSchedule(
  {
    schedule: "0 1 4 1 *",
    timeZone: "Europe/Madrid",
    region: "europe-west1",
    maxInstances: 1,
    concurrency: 1,
    timeoutSeconds: 90,
    retryCount: 0,
  },
  async (event) => {
    if (process.env.GCLOUD_PROJECT !== project) throw Error("PROJECT");
    const auth = new GoogleAuth({scopes: ["https://www.googleapis.com/auth/logging.read"]});
    await watch(
      event,
      Date.now(),
      async (data) =>
        (
          await auth.request({
            url: "https://logging.googleapis.com/v2/entries:list",
            method: "POST",
            data,
            timeout: 10000,
            retry: false,
          })
        ).data,
      logger,
    );
  },
);
