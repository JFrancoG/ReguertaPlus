"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const {spawnSync} = require("node:child_process");
const {join} = require("node:path");
const {mailbox} = require("./w53-production-notices.cjs");

test("announcements require verified results, no intermediate retry spam", async () => {
  const b = mailbox();
  for (const [kind, m, status] of [
    ["close", 15, "captured"],
    ["verify", 20, "verified"],
    ["rotate", 22, "applied"],
    ["recover", 25, "already-applied"],
    ["recover", 35, "verified"],
    ["recover", 45, "already-applied"],
    ["confirm", 55, "already-applied"],
  ])
    b.send(kind, m, status);
  await b.backup();
  assert.deepEqual(b.codes(), ["CLOSE_OK", "ROTATION_OK"]);
  const fail = mailbox();
  fail.send("verify", 20, "blocked");
  for (const m of [25, 35, 45]) fail.send("recover", m, "blocked");
  fail.send("confirm", 55, "blocked");
  await fail.backup();
  assert.deepEqual(fail.codes(), ["CLOSE_REVIEW", "RECOVERY_FAILED", "ROTATION_FAILED"]);
  for (const m of [25, 35, 45]) {
    const recovered = mailbox();
    recovered.send("recover", m, "recovered");
    recovered.send("recover", m, "verified");
    assert.deepEqual(recovered.codes(), ["RECOVERED"]);
  }
});
test("backup ignores Develop, other years, attempts, malformed events and late logs", async () => {
  const src = mailbox();
  src.send("confirm", 55, "already-applied");
  const invalid = [];
  for (const change of [
    (e) => (e.resource.labels.service_name = "verifyw53rotationdevelop"),
    (e) => (e.resource.labels.location = "us-central1"),
    (e) => (e.timestamp = "2027-01-03T23:54:59Z"),
    (e) => (e.timestamp = "2027-01-04T00:00:00Z"),
    (e) => (e.jsonPayload.cycle = "another"),
    (e) => delete e.jsonPayload.w53Notice,
    (e) => (e.jsonPayload.kind = "rotate"),
  ]) {
    const e = structuredClone(src.logs[0]);
    change(e);
    invalid.push(e);
  }
  const b = mailbox();
  invalid.forEach(b.deliver);
  assert.deepEqual(b.codes(), []);
  await b.backup(async () => ({entries: invalid}));
  assert.deepEqual(b.codes(), ["BACKUP_FAILED"]);
  assert.equal(b.logs.at(-1).jsonPayload.status, "UNKNOWN");
  const idle = mailbox();
  for (const m of [59, 75, 60 + 365 * 1440]) await idle.backup(() => assert.fail("unexpected read"), m);
  assert.equal(idle.logs.length, 0);
});
test("bounded log search, missing results, outages, pagination, duplicates and conflicts", async () => {
  for (const fn of [
    async () => ({}),
    async () => {
      throw Error("denied");
    },
    async () => ({nextPageToken: "loop"}),
  ]) {
    const b = mailbox();
    await b.backup(fn);
    assert.deepEqual(b.codes(), ["BACKUP_FAILED"]);
  }
  const src = mailbox();
  src.send("confirm", 55, "already-applied");
  const b = mailbox();
  await b.backup(async (q) => {
    assert.match(q.filter, /verifyw53rotationproduction/);
    assert.match(q.filter, /2027-01-03T23:55:00.000Z/);
    assert.match(q.filter, /2027-01-04T00:00:00.000Z/);
    return q.pageToken ? {entries: [...src.logs, ...src.logs]} : {nextPageToken: "page2"};
  });
  assert.deepEqual(b.codes(), []);
  src.send("confirm", 55, "missing-rotation");
  await b.backup(async () => ({entries: src.logs}));
  assert.deepEqual(b.codes(), ["BACKUP_FAILED"]);
});
test("all seven distinct policy messages reach only a loopback SMTP inbox", async () => {
  const b = mailbox();
  b.send("verify", 20, "verified");
  b.send("verify", 20, "missing");
  b.send("recover", 35, "recovered");
  b.send("recover", 45, "blocked");
  b.send("confirm", 55, "already-applied");
  b.send("confirm", 55, "missing-rotation");
  await b.backup(async () => ({}));
  assert.deepEqual(b.codes(), [
    "CLOSE_OK",
    "CLOSE_REVIEW",
    "RECOVERED",
    "RECOVERY_FAILED",
    "ROTATION_OK",
    "ROTATION_FAILED",
    "BACKUP_FAILED",
  ]);
  const result = spawnSync("python3", [join(__dirname, "w53-mailbox.py")], {
    encoding: "utf8",
    input: JSON.stringify(b.messages),
    timeout: 15000,
  });
  assert.equal(result.status, 0, result.stderr);
  assert.equal(result.stdout.trim(), "7 received");
});
