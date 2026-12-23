"use strict";
const {start} = require("../w53-develop/audit.cjs");
const {seal, unpack} = require("../w53-develop/close.cjs");
const {validate} = require("../w53-watch/validate.cjs");

const minute = 60000;
const slots = [25, 35, 45];
const options = {schedule: slots.join(",") + " 0 4 1 *", timeZone: "Europe/Madrid",
  region: "europe-west1", maxInstances: 1, concurrency: 1, timeoutSeconds: 90, retryCount: 0};

// Scheduler may report a fractional-second offset within the nominal minute.
const scheduledSlot = event => Math.floor((Date.parse(event.scheduleTime) - start) / minute);

function recovery({reference, readAt, clock, parity}) {
  const withinWindow = now => now >= start + slots[0] * minute && now < start + 55 * minute;
  function verify(doc) {
    const status = validate(doc);
    if (status !== "OK") throw Error(status);
    unpack(doc.data());
  }
  return {run: async event => {
    const scheduled = start + scheduledSlot(event) * minute;
    const now = clock();
    if (!slots.includes((scheduled - start) / minute) || !withinWindow(now) ||
        now < scheduled || now >= scheduled + 10 * minute) return "outside-window";
    const original = await reference.get();
    if (original.exists) {
      verify(original);
      return "already-present";
    }
    const candidate = seal(await readAt(start), parity);
    // Check the candidate before the only permitted write. Verify actual
    // immutable timestamps again after commit, including a concurrent winner.
    const time = {toMillis: clock, isEqual: other => time === other};
    if (!withinWindow(clock())) return "expired";
    verify({exists: true, data: () => candidate, createTime: time, updateTime: time});
    if (!withinWindow(clock())) return "expired";
    let outcome = "recovered";
    try {
      await reference.create(candidate);
    } catch (error) {
      // A timeout can mean the write succeeded but the reply was lost.
      if (![4, 6, 14].includes(error.code)) throw error;
      outcome = "confirmed-after-error";
    }
    const stored = await reference.get();
    verify(stored);
    if (stored.data().sha256 !== candidate.sha256) throw Error("Conflicting W53 snapshot");
    return outcome;
  }};
}
module.exports = {recovery, options, scheduledSlot};
