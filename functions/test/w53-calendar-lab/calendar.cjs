"use strict";
const assert = require("node:assert/strict");
const {Firestore, Timestamp} = require("@google-cloud/firestore");
const {
  createFirestoreDeliveryCalendarCommandRepository,
} = require("../../lib/delivery-calendar-firestore-command.js");
const host = "127.0.0.1:18453",
  projectId = "demo-w53-calendar";
assert.equal(process.env.FIRESTORE_EMULATOR_HOST, host);
assert.equal(process.env.GCLOUD_PROJECT, projectId);
const db = new Firestore({projectId, host, ssl: false});
const root = "develop/plus-collections/";
const actor = {uid: "local-admin", memberId: "demo-admin"};
const authority = {
  schemaVersion: 1,
  stateRevision: 7,
  writeEpoch: 3,
  activeRevision: "bundle-2026-27-r1",
  activeDigest: "shift-planning:v1:sha256:" + "a".repeat(64),
};
const weekday = process.env.REYES;
assert.ok(["TUE", "THU"].includes(weekday));
const [delivery, reserved, opening] = weekday === "TUE" ? ["05", "06", "07"] : ["07", "08", "09"];

async function run() {
  const legacy = db.doc("develop/collections/config/global");
  const plus = db.doc(root + "config/global");
  const batch = db.batch();
  batch.create(legacy, {otherConfig: {deliveryDayOfWeek: "WED", control: 1}});
  batch.create(plus, {deliveryDayOfWeek: "WED"});
  batch.create(db.doc(root + "shiftPlanningState/current"), {
    ...authority,
    maintenanceStatus: "open",
    intakeBarrier: null,
    lastTransitionId: "activate-2026-27-r1",
  });
  batch.create(db.doc(root + "authLinks/" + actor.uid), {memberId: actor.memberId});
  batch.create(db.doc(root + "users/" + actor.memberId), {
    authUid: actor.uid,
    isActive: true,
    roles: ["member", "admin"],
  });
  await batch.commit();
  const initial = (await legacy.get()).data();
  const repo = createFirestoreDeliveryCalendarCommandRepository(db, () =>
    Timestamp.fromMillis(Date.parse("2026-12-28T12:00Z")),
  );
  const command = {
    schemaVersion: 1,
    environment: "develop",
    operationId: "calendar-2027-W01-" + weekday.toLowerCase(),
    action: "upsert",
    weekKey: "2027-W01",
    expectedPlanningAuthority: authority,
    expectedOverrideDigest: null,
    deliveryWeekday: weekday,
  };
  await repo.transition(command, actor);
  assert.equal((await repo.transition(command, actor)).replayed, true);
  const override = await db.doc(root + "deliveryCalendar/2027-W01").get();
  const ms = ["deliveryDate", "ordersBlockedDate", "ordersOpenAt", "ordersCloseAt"].map((k) =>
    override.get(k).toMillis(),
  );
  assert.deepEqual(
    ms,
    [delivery + "T00:00:00", reserved + "T00:00:00", opening + "T00:00:00", "10T23:59:59"].map((s) =>
      Date.parse("2027-01-" + s + "+01:00"),
    ),
  );
  const days = [];
  for (const targetDay of ["WED", weekday, "WED"]) {
    const current = await legacy.get();
    if (current.get("otherConfig.deliveryDayOfWeek") !== targetDay)
      await legacy.update({"otherConfig.deliveryDayOfWeek": targetDay}, {lastUpdateTime: current.updateTime});
    days.push((await legacy.get()).get("otherConfig.deliveryDayOfWeek"));
  }
  assert.deepEqual((await legacy.get()).data(), initial);
  assert.deepEqual(days, ["WED", weekday, "WED"]);
  assert.equal((await plus.get()).get("deliveryDayOfWeek"), "WED");
  for (const week of ["2026-W53", "2027-W02"])
    assert.equal((await db.doc(root + "deliveryCalendar/" + week).get()).exists, false);
  require("node:fs").writeFileSync(process.env.LAB + "/calendar.txt", [...ms, ...days].join(" "));
  console.log(`PASS emulator: W01 ${weekday}, W02 WED, legacy WED → ${weekday} → WED`);
}
run()
  .catch((e) => {
    console.error(e);
    process.exitCode = 1;
  })
  .finally(() => db.terminate());
