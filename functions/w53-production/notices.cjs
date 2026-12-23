"use strict";
const {start, project} = require("../w53-develop/audit.cjs");

const minute = 60000;
const at = (m) => new Date(start + m * minute).toISOString();
const cycle = "2026-W53/2027-W01";
const services = {
  verify: "verifyw53closeproduction",
  recover: "recoverw53production",
  confirm: "verifyw53rotationproduction",
  watch: "watchw53rotationproduction",
};

// Only announce a verified result. An attempted capture or batch commit is not a confirmation.
function outcome(kind, slot, status) {
  if (status === "outside-window") return;
  if (kind === "verify" && slot === 20) {
    return status === "verified" ? "CLOSE_OK" : "CLOSE_REVIEW";
  }
  if (kind === "recover" && [25, 35, 45].includes(slot)) {
    if (status === "recovered") return "RECOVERED";
    if (slot === 45 && !["verified", "already-applied"].includes(status)) return "RECOVERY_FAILED";
  }
  if (kind === "confirm" && slot === 55) {
    return status === "already-applied" ? "ROTATION_OK" : "ROTATION_FAILED";
  }
}

function report(logger, kind, event, status) {
  const slot = Math.floor((Date.parse(event.scheduleTime) - start) / minute);
  if (status === "outside-window" || !(slot >= 0 && slot < 60)) return;
  const notice = outcome(kind, slot, status);
  const fields = {cycle, kind, slot, status, ...(notice ? {w53Notice: notice} : {})};
  if (["missing", "missing-rotation", "blocked"].includes(status)) logger.error("W53 production", fields);
  else logger.info("W53 production", fields);
}

const scope = (kind, from, until) => [
  'resource.type="cloud_run_revision"',
  'resource.labels.location="europe-west1"',
  'resource.labels.service_name="' + services[kind] + '"',
  'timestamp>="' + at(from) + '"',
  'timestamp<"' + at(until) + '"',
  'jsonPayload.cycle="' + cycle + '"',
  'jsonPayload.kind="' + kind + '"',
];

function watchDue(event, now) {
  const due = start + 60 * minute;
  const scheduled = Date.parse(event.scheduleTime);
  return scheduled >= due && scheduled < due + minute && now >= due && now < due + 15 * minute;
}

async function backup(request) {
  const filter = [
    ...scope("confirm", 55, 60),
    "jsonPayload.slot=55",
    '(jsonPayload.w53Notice="ROTATION_OK" OR jsonPayload.w53Notice="ROTATION_FAILED")',
  ].join(" AND ");
  const results = new Set();
  let pageToken;
  try {
    for (let page = 0; page < 5; page++) {
      const data = await request({
        resourceNames: ["projects/" + project],
        filter,
        orderBy: "timestamp desc",
        pageSize: 20,
        pageToken,
      });
      for (const entry of data.entries || []) {
        const t = Date.parse(entry.timestamp),
          p = entry.jsonPayload,
          r = entry.resource;
        if (
          !(t >= start + 55 * minute && t < start + 60 * minute) ||
          r?.type !== "cloud_run_revision" ||
          r.labels?.service_name !== services.confirm ||
          r.labels?.location !== "europe-west1" ||
          p?.cycle !== cycle ||
          p.kind !== "confirm" ||
          p.slot !== 55
        )
          continue;
        if (p.w53Notice === "ROTATION_OK" && p.status === "already-applied") results.add("OK");
        else if (
          p.w53Notice === "ROTATION_FAILED" &&
          ["missing", "missing-rotation", "blocked"].includes(p.status)
        )
          results.add("FAILED");
        else return "UNKNOWN";
      }
      if (!data.nextPageToken)
        return results.size === 0 ? "MISSING" : results.size === 1 ? "SEEN" : "UNKNOWN";
      pageToken = data.nextPageToken;
    }
  } catch {
    /* Do not leak log contents or credentials in an incident. */
  }
  return "UNKNOWN";
}

async function watch(event, now, request, logger) {
  if (!watchDue(event, now)) return;
  const status = await backup(request);
  const fields = {cycle, kind: "watch", slot: 60, status};
  if (status === "SEEN") logger.info("W53 result found", fields);
  else logger.error("W53 result unconfirmed", {...fields, w53Notice: "BACKUP_FAILED"});
}

module.exports = {cycle, services, scope, report, watch};
