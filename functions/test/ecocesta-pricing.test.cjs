const assert = require("node:assert/strict");
const {after, before, beforeEach, test} = require("node:test");
const {deleteApp, initializeApp} = require("firebase-admin/app");
const {getFirestore, Timestamp} = require("firebase-admin/firestore");
const {
  createEcocestaPriceScheduleRepository,
  ecocestaLegacyBaseline,
  ecocestaOrdersOpenAt,
  effectiveEcocestaPrice,
  parseEcocestaPriceScheduleCommand,
} = require("../lib/ecocesta-pricing.js");

const projectId = "demo-reguerta-ecocesta-pricing";
const host = process.env.FIRESTORE_EMULATOR_HOST;
if (!host) throw new Error("FIRESTORE_EMULATOR_HOST is required");

const environment = "develop";
const root = `${environment}/plus-collections`;
const actor = {uid: "account-admin", memberId: "member-admin"};
const schedule = (weekKey, priceCents) => parseEcocestaPriceScheduleCommand({
  environment, action: "schedule", weekKey, priceCents,
});
const context = {environment, action: "context"};
const errorCode = (code) => (error) => error.code === code;

let app;
let database;
let getPolicy;
let now;
let policyRef;

before(() => {
  app = initializeApp({projectId}, "ecocesta-pricing");
  database = getFirestore(app);
  policyRef = database.doc(`${root}/ecocestaPricing/schedule`);
  getPolicy = createEcocestaPriceScheduleRepository(database,
    (config) => config?.deliveryDayOfWeek ?? "WED",
    () => Timestamp.fromMillis(now));
});

after(() => deleteApp(app));

beforeEach(async () => {
  const response = await fetch(
    `http://${host}/emulator/v1/projects/${projectId}/databases/(default)/documents`,
    {method: "DELETE"},
  );
  assert.equal(response.ok, true, await response.text());
  now = Date.parse("2026-12-03T12:00:00+01:00");
  await Promise.all([
    database.doc(`${root}/authLinks/${actor.uid}`).set({memberId: actor.memberId}),
    database.doc(`${root}/users/${actor.memberId}`).set({
      authUid: actor.uid, isActive: true, roles: ["member", "admin"],
    }),
    database.doc(`${root}/products/odd`).set({isEcoBasket: true, price: 12}),
    database.doc(`${root}/products/even`).set({isEcoBasket: true, price: 12}),
    database.doc(`${root}/products/archived`).set({
      isEcoBasket: true, archived: true, price: 9,
    }),
    database.doc(`${root}/products/tomatoes`).set({isEcoBasket: false, price: 4}),
  ]);
});

test("keeps the previous rate and applies both scheduled rates across ISO years", async () => {
  const previousOrder = database.doc(`${root}/orders/old`);
  await previousOrder.set({weekKey: "2026-W48", total: 12});
  const result = await getPolicy(schedule("2026-W50", 1350), actor);
  assert.equal(result.weeks[0].priceCents, 1200);
  assert.equal(result.weeks[1].scheduledPriceCents, 1350);
  await getPolicy(schedule("2027-W01", 1450), actor);
  const policy = (await policyRef.get()).data();
  assert.deepEqual(policy, {
    schemaVersion: 1,
    baselinePriceCents: 1200,
    changes: {"2026-W50": 1350, "2027-W01": 1450},
  });
  assert.equal(effectiveEcocestaPrice(policy, "2026-W49"), 1200);
  assert.equal(effectiveEcocestaPrice(policy, "2026-W53"), 1350);
  assert.equal(effectiveEcocestaPrice(policy, "2027-W01"), 1450);
  assert.equal((await previousOrder.get()).get("total"), 12);
  assert.equal((await database.doc(`${root}/products/odd`).get()).get("price"), 12);
});

test("uses the override and closes editing at the first instant of the order window", async () => {
  const openAt = Date.parse("2026-12-03T00:00:00+01:00");
  await database.doc(`${root}/deliveryCalendar/2026-W49`).set({
    weekKey: "2026-W49", ordersOpenAt: Timestamp.fromMillis(openAt),
  });
  now = openAt - 1;
  assert.equal((await getPolicy(context, actor)).weeks[0].weekKey, "2026-W49");
  await getPolicy(schedule("2026-W49", 1300), actor);
  now = openAt;
  assert.equal((await getPolicy(context, actor)).weeks[0].weekKey, "2026-W50");
  await assert.rejects(getPolicy(schedule("2026-W49", 1400), actor),
    errorCode("ecocesta_week_open"));
  await getPolicy(schedule("2026-W49", 1300), actor);
  assert.equal((await policyRef.get()).get("changes")["2026-W49"], 1300);
  assert.equal(ecocestaOrdersOpenAt("2026-W13", "WED"),
    Date.parse("2026-03-27T00:00:00+01:00"));
  assert.equal(ecocestaOrdersOpenAt("2026-W14", "WED"),
    Date.parse("2026-04-03T00:00:00+02:00"));
});

test("rejects a change that would affect an existing order and leaves the schedule absent", async () => {
  await database.doc(`${root}/orders/early`).set({weekKey: "2026-W50", total: 12});
  await assert.rejects(getPolicy(schedule("2026-W49", 1300), actor),
    errorCode("ecocesta_week_open"));
  assert.equal((await policyRef.get()).exists, false);
});

test("excludes weeks when a later affected week already opened", async () => {
  await database.doc(`${root}/deliveryCalendar/2026-W50`).set({
    weekKey: "2026-W50",
    ordersOpenAt: Timestamp.fromMillis(now - 1),
  });
  const result = await getPolicy(context, actor);
  assert.equal(result.weeks[0].weekKey, "2026-W51");
  await assert.rejects(getPolicy(schedule("2026-W49", 1300), actor),
    errorCode("ecocesta_week_open"));
  assert.equal((await policyRef.get()).exists, false);
});

test("stops a price change at the next rate even when that week has paid orders", async () => {
  await getPolicy(schedule("2026-W51", 1450), actor);
  await database.doc(`${root}/orders/paid`).set({weekKey: "2026-W51", total: 14.5});
  const result = await getPolicy(schedule("2026-W50", 1300), actor);
  assert.equal(result.weeks.some(({weekKey}) => weekKey === "2026-W50"), true);
  assert.equal(result.weeks.some(({weekKey}) => weekKey === "2026-W51"), false);
  assert.deepEqual((await policyRef.get()).get("changes"),
    {"2026-W50": 1300, "2026-W51": 1450});
});

test("can schedule the first price when there are no active products", async () => {
  await Promise.all(["odd", "even"].map((id) =>
    database.doc(`${root}/products/${id}`).update({archived: true})));
  const result = await getPolicy(schedule("2026-W50", 1350), actor);
  assert.equal(result.weeks[0].priceCents, null);
  const policy = (await policyRef.get()).data();
  assert.equal(policy.baselinePriceCents, undefined);
  assert.equal(effectiveEcocestaPrice(policy, "2026-W51"), 1350);
});

test("unrelated records without a valid ISO week do not change eligibility", async () => {
  await database.doc(`${root}/orders/unknown`).set({weekKey: "unknown", total: 12});
  await database.doc(`${root}/deliveryCalendar/notes`).set({note: "A calendar note"});
  assert.equal((await getPolicy(context, actor)).weeks[0].weekKey, "2026-W49");
  await getPolicy(schedule("2026-W49", 1350), actor);
  assert.equal((await policyRef.get()).get("changes")["2026-W49"], 1350);
});

test("requires an active linked admin in the transaction", async () => {
  await database.doc(`${root}/users/${actor.memberId}`).update({roles: ["member"]});
  await assert.rejects(getPolicy(schedule("2026-W50", 1300), actor),
    errorCode("admin_required"));
  assert.equal((await policyRef.get()).exists, false);
});

test("validates exact cents, true ISO weeks and the initial agreement", async () => {
  assert.throws(() => schedule("2027-W53", 1300), errorCode("invalid_ecocesta_price_schedule"));
  assert.throws(() => schedule("2026-W50", 13.5), errorCode("invalid_ecocesta_price_schedule"));
  assert.equal(ecocestaLegacyBaseline([]), undefined);
  await database.doc(`${root}/products/even`).update({price: 13});
  await assert.rejects(getPolicy(schedule("2026-W50", 1400), actor),
    errorCode("ecocesta_legacy_price_conflict"));
  assert.equal((await policyRef.get()).exists, false);
});
