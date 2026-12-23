"use strict";
const {isDeepStrictEqual: same} = require("node:util");
const {buildMemberDirectoryDocument: projectMember} = require("./member-directory.js");
const project = "reguerta-9f27f";
const service = "verifynextmemberdirectoryproduction";
const source = "production/plus-collections/users/";
const day = 86400000;

async function done(request, start) {
  const filter = [
    'resource.type="cloud_run_revision"',
    'resource.labels.location="europe-west1"',
    'resource.labels.service_name="' + service + '"',
    'timestamp>="' + new Date(start).toISOString() + '"',
    '(jsonPayload.directoryResult="OK" OR jsonPayload.directoryResult="REVIEW")',
  ].join(" AND ");
  let pageToken;
  for (let i = 0; i < 10; i++) {
    const data = await request({resourceNames: ["projects/" + project], filter, pageToken,
      orderBy: "timestamp desc", pageSize: 5});
    if (data.entries?.length) return true;
    if (!data.nextPageToken) return false;
    pageToken = data.nextPageToken;
  }
  throw Error("Incomplete lookup");
}

async function verify(event, read, wait) {
  const after = event.data?.after;
  const id = event.params.memberId;
  if (!id || id.includes("/") || after?.ref.path !== source + id) return "REVIEW";
  for (const delay of [0, 1500, 3000, 6000, 12000, 20000]) {
    if (delay) await wait(delay);
    try {
      const [user, profile] = await read(id);
      if (user.exists !== after.exists ||
          (user.exists && !user.updateTime.isEqual(after.updateTime))) return "REVIEW";
      const expected = projectMember(id, user.data());
      if (user.data()?.isActive === true && !expected) return "REVIEW";
      if (expected ? same(expected, profile.data()) : !profile.exists) return "OK";
    } catch { /* Retry a transient read failure without exposing the source path. */ }
  }
  return "REVIEW";
}

function eligible(start, now, eventTime) {
  return Number.isFinite(start) && now >= start && now < start + 28 * day &&
    Date.parse(eventTime) >= start;
}
module.exports = {project, done, verify, eligible};
