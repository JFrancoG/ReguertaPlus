"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const {start} = require("../w53-develop/audit.cjs");
const {attempt, rehearsal} = require("./runner.cjs");

test("commissioning emits exactly one confirmation and one urgent event", async () => {
  const events = await rehearsal();
  assert.deepEqual(events.map(x => [x.slot, x.status]), [[25, "RECOVERED"], [45, "URGENT"]]);
});

test("inaccessible reference retries twice and escalates the final failure", async () => {
  const reference = {get: async () => { throw Error("permission denied"); }};
  for (const slot of [25, 35, 45]) {
    const now = start + slot * 60000;
    const event = {scheduleTime: new Date(now).toISOString()};
    const result = await attempt(event, {clock: () => now, reference});
    assert.equal(result.status, slot === 45 ? "URGENT" : "RETRY");
    assert.equal(result.reason, "UNVERIFIED");
  }
});

test("a delayed final delivery cannot start a historical query", async () => {
  const result = await attempt({scheduleTime: new Date(start + 45 * 60000).toISOString()},
    {clock: () => start + 3600000, readAt: assert.fail});
  assert.deepEqual(result, {slot: 45, status: "URGENT", reason: "WINDOW"});
});

test("late first delivery does not issue the final alert before remaining retries", async () => {
  const result = await attempt({scheduleTime: new Date(start + 25 * 60000).toISOString()},
    {clock: () => start + 36 * 60000, readAt: assert.fail});
  assert.deepEqual(result, {slot: 25, status: "RETRY", reason: "WINDOW"});
});

test("Scheduler offsets within the scheduled minute preserve the correct attempt", async () => {
  for (const slot of [25, 35, 45]) {
    const now = start + slot * 60000 + 4798;
    let reads = 0;
    const result = await attempt({scheduleTime: new Date(now).toISOString()}, {
      clock: () => now,
      reference: {get: async () => { reads++; throw Error("unavailable"); }},
    });
    assert.equal(reads, 1);
    assert.equal(result.slot, slot);
    assert.equal(result.status, slot === 45 ? "URGENT" : "RETRY");
  }
});
