"use strict";
const {onSchedule} = require("firebase-functions/v2/scheduler");
const {onDocumentWritten} = require("firebase-functions/v2/firestore");
const {onRequest} = require("firebase-functions/v2/https");
const log = require("firebase-functions/logger");
const {initializeApp} = require("firebase-admin/app");
const {getAuth} = require("firebase-admin/auth");
const {Firestore} = require("@google-cloud/firestore");
const {GoogleAuth} = require("google-auth-library");
const {project, schedule} = require("../w53-review-backup/backup.cjs");
const {document, service, notify, remind, watch} = require("./service.cjs");
const region = "europe-west1";
const job = {timeZone: "Europe/Madrid", region, maxInstances: 1, concurrency: 1, timeoutSeconds: 120};
function guard() {
  if (process.env.GCLOUD_PROJECT !== project || process.env.FIRESTORE_EMULATOR_HOST) throw Error("PROJECT");
}
const store = () => new Firestore({projectId: project, databaseId: "(default)"});
let portal;
exports.w53ReportProduction = onRequest(
  {region, invoker: "public", maxInstances: 2, concurrency: 4, timeoutSeconds: 120},
  async (req, res) => {
    guard();
    portal ??= service(store()).portal({
      auth: getAuth(initializeApp({projectId: project}, "w53-production-report")),
      key: process.env.W53_PRODUCTION_BROWSER_KEY,
      grants: process.env.W53_PRODUCTION_ADMIN_GRANTS,
      technicalGrant: process.env.W53_PRODUCTION_TECHNICAL_GRANT,
      demoAdminGrant: process.env.W53_PRODUCTION_DEMO_ADMIN_GRANT,
    });
    return portal(req, res);
  },
);
exports.notifyW53EscalationProduction = onDocumentWritten(
  {
    region,
    document,
    database: "(default)",
    retry: true,
    maxInstances: 1,
    concurrency: 1,
  },
  (event) => {
    guard();
    notify(event, log);
  },
);
exports.remindW53ReviewsProduction = onSchedule(
  {...job, schedule: "0 10 4,11,18 1 *", retryCount: 2, minBackoffSeconds: 45, maxBackoffSeconds: 90},
  async (event) => {
    guard();
    await remind(
      event,
      Date.now(),
      async (week) => {
        const db = store();
        try {
          return await service(db).reminder(week);
        } catch {
          throw Error("Production review unavailable");
        } finally {
          await db.terminate();
        }
      },
      log,
    );
  },
);
exports.watchW53ReviewsProduction = onSchedule({...job, schedule, retryCount: 0}, async (event) => {
  guard();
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
          retry: false,
          timeout: 12000,
        })
      ).data,
    log,
  );
});
