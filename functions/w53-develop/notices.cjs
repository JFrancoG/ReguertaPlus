"use strict";
const {project,start,weekMs} = require("./audit.cjs");
const {cases,loadReviews} = require("./report/followup.cjs");
const {develop} = require("./report/report.cjs");
const document = "develop/w53Audit2026/reviews/{reviewId}";
const hour = 10;
const schedule = "0 "+hour+" 4,11,18 1 *";
const weeks = [53,1,2];

// Ignore note-only edits. Changed evidence resets the effective prior status.
function escalation(event,source=document) {
  const id = event.params?.reviewId;
  const after = event.data?.after;
  if (!/^[a-f0-9]{64}$/.test(id) || !after?.exists ||
      after.ref.path !== source.replace("{reviewId}",id)) return;
  const next = after.data();
  const prior = event.data.before?.data();
  if (next.state !== "escalated" || next.version !== (prior?.version ?? 0)+1 ||
      (prior?.state === "escalated" && prior.revision === next.revision)) return;
  return {reviewNotice:"ESCALATED"};
}

// Cloud Scheduler cron has no year. Ignore manual and delayed runs outside
// the three Monday slots, including retries in a later year.
function due(scheduled,now) {
  const time = Date.parse(scheduled);
  const index = (time-start-hour*3600000)/weekMs;
  if (Number.isInteger(index) && index>=0 && index<weeks.length &&
      now>=time && now<time+3600000) return weeks[index];
}
function pending(data,saved,week) {
  if (!weeks.includes(week)) throw Error("Unexpected week");
  const counts = {pending:0,escalated:0};
  for (const {id,revision,item} of cases(data)) {
    if (item.ref && item.week !== week) continue;
    const record = saved.get(id);
    const state = record?.revision === revision ? record.state : "pending";
    if (state !== "clarified") counts[state === "escalated" ? "escalated":"pending"]++;
  }
  if (counts.pending+counts.escalated) return {reviewNotice:"UNRESOLVED",week,...counts};
}
async function reminder(db,week) {
  if (db.projectId !== project) throw Error("Unexpected project");
  const data = await develop(db,true);
  if (data.demo || data.beforeClose) throw Error("Unexpected report");
  const saved = await loadReviews(db,"live",data);
  return pending(data,saved,week);
}
module.exports = {document,schedule,escalation,due,pending,reminder};
