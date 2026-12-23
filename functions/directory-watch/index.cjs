"use strict";
const {onDocumentWritten} = require("firebase-functions/v2/firestore");
const {Firestore} = require("@google-cloud/firestore");
const {GoogleAuth} = require("google-auth-library");
const logger = require("firebase-functions/logger");
const {setTimeout: wait} = require("node:timers/promises");
const {project, done, verify, eligible} = require("./check.cjs");
const {start} = require("./window.json");
let finished = false;
exports.verifyNextMemberDirectoryProduction = onDocumentWritten({
  document: "production/plus-collections/users/{memberId}",
  region: "europe-west1", maxInstances: 1, concurrency: 1, timeoutSeconds: 180,
}, async event => {
  if (finished || process.env.GCLOUD_PROJECT !== project ||
      !eligible(start, Date.now(), event.time)) return;
  const auth = new GoogleAuth({scopes: ["https://www.googleapis.com/auth/logging.read"]});
  const lookup = () => done(async data => (await auth.request({
    url: "https://logging.googleapis.com/v2/entries:list", method: "POST",
    data, retry: false, timeout: 10000,
  })).data, start);
  let directoryResult = "REVIEW";
  try {
    if (await lookup()) { finished = true; return; }
    const db = new Firestore({projectId: project, databaseId: "(default)"});
    const root = db.doc("production/plus-collections");
    directoryResult = await verify(event, id => db.runTransaction(tx => tx.getAll(
      root.collection("users").doc(id), root.collection("memberDirectory").doc(id)
    ), {readOnly: true}), wait);
  } catch { /* Unknown is never a successful verification. */ }
  finished = true;
  logger.info("Production directory verification", {directoryResult});
});
