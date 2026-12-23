"use strict";
// Deliberately standalone emulator rules. The clock is writable only by the lab.
const assert = require("node:assert/strict");
const {initializeTestEnvironment, assertFails} = require("@firebase/rules-unit-testing");
const {
  doc,
  setDoc,
  getDoc,
  Timestamp,
  setLogLevel,
  disableNetwork,
  enableNetwork,
  onSnapshot,
} = require("firebase/firestore");
const projectId = "demo-w53-calendar";
assert.equal(process.env.FIRESTORE_EMULATOR_HOST, "127.0.0.1:18453");
assert.equal(process.env.GCLOUD_PROJECT, projectId);
const ms = (date) => Date.parse("2027-01-" + date + "+01:00");
const rules = `rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    function accepts(week, opening, end) {
      let clock = get(/databases/$(database)/documents/develop/labClock).data.now;
      return request.resource.data.week == week && clock >= opening && clock < end;
    }
    function inWindow() {
      let exception = get(/databases/$(database)/documents/develop/plus-collections/deliveryCalendar/2027-W01).data;
      return accepts(1, exception.ordersOpenAt, timestamp.value(${ms("11T00:00:00")})) ||
        accepts(2, timestamp.value(${ms("15T00:00:00")}), timestamp.value(${ms("18T00:00:00")}));
    }
    match /develop/{dataset}/{collection}/{item} {
      allow read: if request.auth!=null;
      allow create: if request.auth!=null && inWindow() &&
        ((dataset=='collections' && collection in ['orders','orderLines']) ||
        (dataset=='plus-collections' && collection in ['orders','orderlines']));
    }
  }
}`;

const weekday = process.env.REYES;
assert.ok(["TUE", "THU"].includes(weekday));
const [delivery, reserved, opening] = weekday === "TUE" ? ["05", "06", "07"] : ["07", "08", "09"];

async function run() {
  setLogLevel("silent");
  const env = await initializeTestEnvironment({
    projectId,
    firestore: {host: "127.0.0.1", port: 18453, rules},
  });
  try {
    const db = env.authenticatedContext("demo-member").firestore();
    const tick = (when) =>
      env.withSecurityRulesDisabled((ctx) =>
        setDoc(doc(ctx.firestore(), "develop/labClock"), {now: Timestamp.fromMillis(ms(when))}),
      );
    const roots = [
      "collections/orders",
      "collections/orderLines",
      "plus-collections/orders",
      "plus-collections/orderlines",
    ];
    const ref = (key, id) => doc(db, "develop/" + key + "/" + id);
    let count = 0;
    for (const [when, week, allowed] of [
      [delivery + "T18:00:00", 1, false],
      [reserved + "T23:59:59.999", 1, false],
      [opening + "T00:00:00", 1, true],
      ["10T23:59:59.999", 1, true],
      ["11T00:00:00", 1, false],
      ["14T23:59:59.999", 2, false],
      ["15T00:00:00", 2, true],
      ["17T23:59:59.999", 2, true],
      ["18T00:00:00", 2, false],
    ]) {
      await tick(when);
      for (const root of roots) {
        const target = ref(root, "attempt-" + ++count);
        const write = setDoc(target, {week});
        if (allowed) await write;
        else await assertFails(write);
        assert.equal((await getDoc(target)).exists(), allowed);
      }
    }
    await tick(reserved + "T10:00:00");
    await disableNetwork(db);
    const target = ref(roots[0], "queued");
    const pending = new Promise((resolve, reject) => {
      const off = onSnapshot(
        target,
        (s) => {
          if (s.metadata.hasPendingWrites) {
            off();
            resolve();
          }
        },
        reject,
      );
    });
    const queued = assertFails(setDoc(target, {week: 1}));
    await pending;
    await enableNetwork(db);
    await queued;
    assert.equal((await getDoc(target)).exists(), false);
    console.log(
      "PASS isolated time guard: " + count + " writes checked, offline reconnect on producer day rejected",
    );
  } finally {
    await env.cleanup();
  }
}
run().catch((e) => {
  console.error(e);
  process.exitCode = 1;
});
