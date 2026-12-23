"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const {due, check} = require("./backup.cjs");
const from = due - 300000;
const row = (rotationCheck, t = from) => ({timestamp: new Date(t).toISOString(), jsonPayload: {rotationCheck}});
const run = (...entries) => check(async () => ({entries}), due);

test("00:55 Madrid results suppress the backup even when the verifier reported failure", async () => {
  assert.equal(await run(row("OK")), "SEEN");
  assert.equal(await run(row("FAILED", due - 1)), "SEEN");
});
test("absence, unrelated logs, rehearsals and wrong dates cannot confirm execution", async () => {
  assert.equal(await run(), "MISSING");
  assert.equal(await run(row("OK", from - 1), row("FAILED", due), row("TEST_OK"), row("TEST_FAILED"),
    row(undefined)), "MISSING");
});
test("reads only the verifier in the five-minute interval and follows pagination", async () => {
  let calls = 0;
  const result = await check(async q => {
    calls++;
    assert.deepEqual(q.resourceNames, ["projects/reguerta-9f27f"]);
    assert.ok(q.filter.includes('resource.labels.service_name="verifyw53rotationdevelop"'));
    assert.ok(q.filter.includes('timestamp>="2027-01-03T23:55:00.000Z"'));
    assert.ok(q.filter.includes('timestamp<"2027-01-04T00:00:00.000Z"'));
    assert.ok(!q.filter.includes("TEST_"));
    return q.pageToken ? {entries: [row("OK")]} : {nextPageToken: "more"};
  }, due + 12000);
  assert.equal(result, "SEEN");
  assert.equal(calls, 2);
});
test("unavailable and incomplete logs raise an indeterminate alert", async () => {
  assert.equal(await check(async () => { throw Error("unavailable"); }, due), "UNKNOWN");
  assert.equal(await check(async () => ({nextPageToken: "more"}), due), "UNKNOWN");
});
test("no early January or future annual execution", async () => {
  for (const t of [from, due - 1, due + 23 * 3600000, due + 365 * 86400000]) {
    assert.equal(await check(async () => assert.fail(), t), "SKIP");
  }
});
test("commissioning needs a visible verifier test before simulating absence", async () => {
  const now = due - 86400000;
  assert.equal(await check(async () => ({entries: [row("TEST_OK", now - 1)]}), now), "TEST_MISSING");
  await assert.rejects(check(async () => ({}), now), /Missing verifier/);
});
