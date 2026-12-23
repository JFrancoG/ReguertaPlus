"use strict";
const {onSchedule} = require("firebase-functions/v2/scheduler");
const logger = require("firebase-functions/logger");
const {Firestore} = require("@google-cloud/firestore");
const {GoogleAuth} = require("google-auth-library");
const {cutoff, project, validate, auditStatus} = require("./validate.cjs");

async function readAudit(test) {
  const auth = new GoogleAuth({scopes: ["https://www.googleapis.com/auth/cloud-platform"]});
  const from = test ? Date.now() - 86400000 : cutoff + 15 * 60000;
  const filter = [
    'resource.type="cloud_run_revision"',
    'resource.labels.location="europe-west1"',
    'resource.labels.service_name="auditw53legacydevelop"',
    'jsonPayload.message="W53 Develop audit"',
    'timestamp>="' + new Date(from).toISOString() + '"',
    'timestamp<"' + new Date(test ? Date.now() : cutoff + 3600000).toISOString() + '"',
  ].join(" AND ");
  const {data} = await auth.request({
    url: "https://logging.googleapis.com/v2/entries:list", method: "POST",
    timeout: 20000, retry: false,
    data: {resourceNames: ["projects/" + project], filter, orderBy: "timestamp desc", pageSize: 1},
  });
  return auditStatus(data.entries?.[0]?.jsonPayload, test);
}

exports.verifyW53CloseDevelop = onSchedule({
  schedule: "20 0 4 1 *", timeZone: "Europe/Madrid", region: "europe-west1",
  maxInstances: 1, concurrency: 1, retryCount: 0, timeoutSeconds: 90,
}, async event => {
  if (process.env.GCLOUD_PROJECT !== project) throw Error("Unexpected project");
  const now = Date.now();
  // Only a manual commissioning run before the cut and the January 2027 check.
  const test = now < cutoff;
  if (now >= cutoff + 86400000) return;
  if (!test && now < cutoff + 20 * 60000) return;
  const db = new Firestore({projectId: project, databaseId: "(default)"});
  try {
    const [reference, audit] = await Promise.all([
      db.doc("develop/w53Audit2026").get().then(validate).catch(() => "LECTURA_FALLIDA"),
      readAudit(test).catch(() => "REGISTRO_INACCESIBLE"),
    ]);
    const result = {reference, audit, scheduled: event.scheduleTime};
    if (test) {
      logger.warn("PRUEBA W53 Develop", {...result, w53Check: "TEST"});
    } else if (reference !== "OK" || audit !== "OK") {
      logger.error("Revisar cierre W53 Develop antes de las 01:00 Madrid", {...result, w53Check: "ALERT"});
    } else {
      logger.info("Cierre W53 Develop verificado", {...result, w53Check: "OK"});
    }
  } finally {
    await db.terminate();
  }
});
