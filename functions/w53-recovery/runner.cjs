"use strict";
const {start, fingerprint} = require("../w53-develop/audit.cjs");
const {recovery, scheduledSlot} = require("./recovery.cjs");

async function attempt(event, dependencies) {
  const slot = scheduledSlot(event);
  const failure = () => slot < 45 && dependencies.clock() < start + 45 * 60000 ?
    "RETRY" : "URGENT";
  let outcome;
  try {
    outcome = await recovery(dependencies).run(event);
    if (outcome === "already-present") return {status: "PRESENT", slot};
    if (outcome === "expired" || outcome === "outside-window") {
      return {status: failure(), slot, reason: "WINDOW"};
    }
  } catch {
    return {status: failure(), slot, reason: "UNVERIFIED"};
  }
  // Delivery of the confirmation must not depend on the follow-up audit.
  return {status: "RECOVERED", slot, outcome};
}

// Commissioning before midnight has no Firestore client or live clock adapter.
async function rehearsal() {
  let now, stored;
  const inputs = {orders: new Map(), lines: new Map(), users: new Map(),
    products: new Map([["fictional", {stock: 20}]])};
  const reference = {
    async get() { return stored || {exists: false}; },
    async create(value) {
      const stamp = {toMillis: () => now, isEqual: other => stamp === other};
      stored = {exists: true, data: () => value, createTime: stamp, updateTime: stamp};
    },
  };
  const slot = m => {
    now = start + m * 60000;
    return {scheduleTime: new Date(now).toISOString()};
  };
  const dependencies = {clock: () => now, reference, parity: fingerprint(inputs.users),
    readAt: async () => { throw Error("synthetic outage"); }};
  const results = [];
  for (const m of [25, 35, 45]) results.push(await attempt(slot(m), dependencies));
  const ok = await attempt(slot(25), {...dependencies, readAt: async () => inputs});
  const replay = await attempt(slot(35), dependencies);
  if (results.map(r => r.status).join() !== "RETRY,RETRY,URGENT" ||
      ok.status !== "RECOVERED" || replay.status !== "PRESENT") throw Error("Rehearsal failed");
  return [ok, results[2]];
}
module.exports = {attempt, rehearsal};
