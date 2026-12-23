"use strict";
const {onSchedule} = require("firebase-functions/v2/scheduler");
const logger = require("firebase-functions/logger");
const {Firestore} = require("@google-cloud/firestore");
const {audit} = require("./close.cjs");
const {project, end} = require("./audit.cjs");

exports.auditW53LegacyDevelop = onSchedule({
  schedule: "15 * 4-18 1 *",
  timeZone: "Europe/Madrid",
  region: "europe-west1",
  maxInstances: 1,
  concurrency: 1,
  timeoutSeconds: 90,
  retryCount: 0,
}, async () => {
  if (process.env.GCLOUD_PROJECT !== project) throw new Error("Unexpected project");
  const now = Date.now();
  if (now >= end + 86400000) return;
  const db = new Firestore({projectId: project, databaseId: "(default)"});
  try {
    const {preview, weeks, swapped, findings, changes, stock} = await audit(db, now, {create: true});
    logger.info("W53 Develop audit", {preview, weeks, swapped, flagged: findings.length,
      closeChanges: changes.length, stockReviews: stock.length});
    for (const [kind, rows] of Object.entries({findings, changes, stock})) {
      for (let i = 0; i < rows.length; i += 100) {
        logger.warn("W53 Develop review", {preview, [kind]: rows.slice(i, i + 100)});
      }
    }
  } catch {
    throw new Error("Develop audit incomplete. Verify close reference, access, limits and rotation.");
  } finally {
    await db.terminate();
  }
});

const {onRequest} = require("firebase-functions/v2/https");
const {initializeApp} = require("firebase-admin/app");
const {getAuth} = require("firebase-admin/auth");
const {handler} = require("./portal.cjs");
let portal;
exports.w53ReportDevelop = onRequest({
  region: "europe-west1",
  invoker: "public",
  maxInstances: 2,
  concurrency: 4,
  timeoutSeconds: 60,
}, async (req, res) => {
  if (process.env.GCLOUD_PROJECT !== project) {
    res.status(503).end();
    return;
  }
  if (!portal) {
    portal = handler({
      db: new Firestore({projectId: project, databaseId: "(default)"}),
      auth: getAuth(initializeApp({projectId: project}, "w53-report")),
      key: process.env.W53_BROWSER_KEY,
      grants: process.env.W53_ADMIN_GRANTS,
    });
  }
  await portal(req, res);
});

const {onDocumentWritten} = require("firebase-functions/v2/firestore");
const notices = require("./notices.cjs");
exports.notifyW53EscalationDevelop = onDocumentWritten({
  document: notices.document, database: "(default)", region: "europe-west1",
  retry: true, maxInstances: 1, concurrency: 1, timeoutSeconds: 30,
}, event => {
  if (process.env.GCLOUD_PROJECT !== project) throw Error("Unexpected project");
  const notice = notices.escalation(event);
  if (notice) logger.warn("Develop review escalation",notice);
});

exports.remindW53ReviewsDevelop = onSchedule({
  schedule: notices.schedule, timeZone: "Europe/Madrid", region: "europe-west1",
  retryCount: 2, minBackoffSeconds: 60, maxBackoffSeconds: 300,
  maxInstances: 1, concurrency: 1, timeoutSeconds: 120,
}, async event => {
  if (process.env.GCLOUD_PROJECT !== project) throw Error("Unexpected project");
  const week = notices.due(event.scheduleTime,Date.now());
  if (!week) return;
  const db = new Firestore({projectId:project,databaseId:"(default)"});
  try {
    const notice = await notices.reminder(db,week);
    if (notice) logger.warn("Develop review reminder",notice);
    else logger.info("Develop review clear",{week});
  } catch {
    throw Error("Develop review unavailable");
  } finally {
    await db.terminate();
  }
});

const {onDocumentCreated}=require("firebase-functions/v2/firestore");
const {queue,processRequest}=require("./reserve.cjs");
exports.reserveW01Develop=onDocumentCreated({
  document:queue+"{requestId}",region:"europe-west1",database:"(default)",
  retry:true,maxInstances:2,concurrency:4,timeoutSeconds:90,
},async event=>{
  if(process.env.GCLOUD_PROJECT!==project) throw Error("Unexpected project");
  const db=new Firestore({projectId:project,databaseId:"(default)"});
  try {await processRequest(db,event);} finally {await db.terminate();}
});

const {checkout,lookup}=require("./checkout.cjs");
let mobile;
const mobileEndpoint=operation=>onRequest({
  region:"europe-west1",invoker:"public",maxInstances:2,concurrency:8,timeoutSeconds:30,
},async(req,res)=>{
  res.set("Cache-Control","no-store");
  if(process.env.GCLOUD_PROJECT!==project)return res.status(503).end();
  if(req.method!=="POST")return res.status(405).end();
  if(!req.is("application/json") || req.rawBody.length>1024)return res.status(400).end();
  try{
    mobile??={db:new Firestore({projectId:project,databaseId:"(default)"}),
      auth:getAuth(initializeApp({projectId:project},"w01-mobile"))};
    const {status,body}=await operation(mobile.db,mobile.auth,req.get("authorization"),req.body);
    return res.status(status).json(body??{});
  }catch{return res.status(503).end();}
});
exports.checkoutW01Develop=mobileEndpoint(checkout);
exports.lookupW01Develop=mobileEndpoint(lookup);
