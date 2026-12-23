"use strict";
const {project, start, digest} = require("../w53-develop/audit.cjs");
const {handler} = require("../w53-develop/portal.cjs");
const {labelled} = require("../w53-develop/report/report.cjs");
const {loadReviews} = require("../w53-develop/report/followup.cjs");
const {escalation, pending} = require("../w53-develop/notices.cjs");
const {slots, check} = require("../w53-review-backup/backup.cjs");
const {readSnapshot} = require("../w53-production/preview.cjs");
const {reviewed} = require("../w53-production/pin.cjs");
const {validateWithEvidence} = require("../w53-watch/validate.cjs");
const path = "production/w53Audit2026";
const document = path + "/reviews/{reviewId}";
const memberPath = "production/plus-collections/";

// Separate namespace from membership grants. A mailbox change or recreated
// account requires a fresh review of the identity before access resumes.
function technicalPin(uid, email) {
  return digest(JSON.stringify(["w53ReportProduction:reader", uid, email.trim().toLowerCase()]));
}

function demoAdminPin(uid, email) {
  return digest(JSON.stringify(["w53ReportProduction:demo-admin", uid, email.trim().toLowerCase()]));
}

function matchesGrant(actor, grant, pinFor) {
  return (
    typeof grant === "string" &&
    /^[a-f0-9]{64}$/.test(grant) &&
    actor.disabled === false &&
    actor.emailVerified === true &&
    typeof actor.uid === "string" &&
    !!actor.uid &&
    !actor.uid.includes("/") &&
    typeof actor.email === "string" &&
    !!actor.email.trim() &&
    pinFor(actor.uid, actor.email) === grant
  );
}

function service(store, clock = Date.now, pin = reviewed) {
  const local =
    store.projectId === "demo-reguerta-w53" && process.env.FIRESTORE_EMULATOR_HOST === "127.0.0.1:18453";
  if (
    !local &&
    (store.projectId !== project ||
      store.databaseId !== "(default)" ||
      process.env.FIRESTORE_EMULATOR_HOST ||
      clock !== Date.now ||
      pin !== reviewed)
  )
    throw Error("PROJECT");
  const db = {
    projectId: project,
    memberPath,
    reviewPath: path,
    doc(name) {
      if (!name.startsWith("production/")) throw Error("SCOPE");
      return store.doc(name);
    },
    collection(name) {
      if (!name.startsWith("production/")) throw Error("SCOPE");
      return store.collection(name);
    },
    getAll: (...args) => store.getAll(...args),
    runTransaction: (...args) => store.runTransaction(...args),
  };
  async function report(_, review = false, transaction) {
    async function read(tx) {
      const now = clock();
      if (now < start) throw Error("BEFORE_CLOSE");
      const ref = await tx.get(db.doc(path));
      const saved = ref.data();
      if (saved?.before !== pin || !/^[a-f0-9]{64}$/.test(saved?.parity)) throw Error("BASELINE");
      const scan = await readSnapshot(tx, db, undefined, true);
      // Validate the sealed reference, not a fresh seal of potentially incomplete orders.
      if (
        scan.evidence.size !== 36 ||
        saved.archive !== scan.guard ||
        validateWithEvidence(ref, scan.evidence) !== "OK"
      )
        throw Error("ARCHIVE");
      const data = await labelled(
        db,
        tx,
        scan.data,
        now,
        saved,
        review,
        "production/collections/",
        saved.parity,
      );
      return {...data, production: true};
    }
    return transaction ? read(transaction) : db.runTransaction(read, {readOnly: true});
  }
  return {
    portal: ({auth, key, grants, technicalGrant, demoAdminGrant}) =>
      handler({
        db,
        auth,
        key,
        grants,
        report,
        beforeClose: () => clock() < start,
        technicalReader: (actor) => matchesGrant(actor, technicalGrant, technicalPin),
        demoAdministrator: (actor) => matchesGrant(actor, demoAdminGrant, demoAdminPin),
      }),
    report: (review) => report(db, review),
    reminder: (week) =>
      db.runTransaction(
        async (tx) => {
          const data = await report(db, true, tx);
          if (!data.available || data.demo) throw Error("INCOMPLETE");
          return pending(data, await loadReviews(db, "live", data, tx), week);
        },
        {readOnly: true},
      ),
  };
}

function notify(event, log) {
  const notice = escalation(event, document);
  if (notice) log.warn("Production review escalation", notice);
}
async function remind(event, now, read, log) {
  const time = Math.floor(Date.parse(event.scheduleTime) / 60000) * 60000;
  const slot = slots.find((s) => s.from === time);
  if (!slot || now < time || now >= time + 300000) return;
  const notice = await read(slot.week);
  if (notice) log.warn("Production review reminder", notice);
  else log.info("Production review clear", {week: slot.week});
}
async function watch(event, now, request, log) {
  const result = await check(request, now, event.scheduleTime, true);
  if (!result) return;
  if (result.reviewBackup === "SEEN") log.info("Production reminder confirmed", result);
  else log.error("Production reminder unconfirmed", result);
}
module.exports = {demoAdminPin, technicalPin, document, service, notify, remind, watch};
