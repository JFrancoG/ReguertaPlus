"use strict";
const project = "reguerta-9f27f";
const due = Date.parse("2027-01-04T01:00:00+01:00");
const minute = 60000;

function mode(now) {
  if (now < due - 60 * minute) return "test";
  return now >= due && now < due + 23 * 60 * minute ? "live" : "skip";
}

// Only a terminal verifier event counts. A request or startup log proves too little.
async function lookup(request, now, test) {
  const from = test ? now - 86400000 : due - 5 * minute;
  const to = test ? now : due;
  const values = test ? ["TEST_OK", "TEST_FAILED"] : ["OK", "FAILED"];
  const filter = [
    'resource.type="cloud_run_revision"',
    'resource.labels.location="europe-west1"',
    'resource.labels.service_name="verifyw53rotationdevelop"',
    'timestamp>="' + new Date(from).toISOString() + '"',
    'timestamp<"' + new Date(to).toISOString() + '"',
    '(jsonPayload.rotationCheck="' + values[0] + '" OR jsonPayload.rotationCheck="' + values[1] + '")',
  ].join(" AND ");
  let pageToken;
  for (let page = 0; page < 5; page++) {
    const data = await request({resourceNames: ["projects/" + project], orderBy: "timestamp desc",
      pageSize: 10, filter, pageToken});
    for (const entry of data.entries || []) {
      const t = Date.parse(entry.timestamp);
      if (t >= from && t < to && values.includes(entry.jsonPayload?.rotationCheck)) return "SEEN";
    }
    if (!data.nextPageToken) return "MISSING";
    pageToken = data.nextPageToken;
  }
  throw Error("Incomplete log search");
}

async function check(request, now) {
  const phase = mode(now);
  if (phase === "skip") return "SKIP";
  if (phase === "test") {
    const observed = await lookup(request, now, true);
    if (observed !== "SEEN") throw Error("Missing verifier rehearsal");
    // Run the same decision with a synthetic empty page. Never alter the verifier.
    return "TEST_" + await lookup(async () => ({}), due, false);
  }
  try {
    return await lookup(request, now, false);
  } catch {
    return "UNKNOWN";
  }
}
module.exports = {project, due, check};
