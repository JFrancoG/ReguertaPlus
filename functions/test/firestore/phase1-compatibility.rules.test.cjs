const fs = require("node:fs");
const path = require("node:path");
const {after, before, beforeEach, test} = require("node:test");
const {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
} = require("@firebase/rules-unit-testing");

const PROJECT_ID = "demo-reguerta-phase1-compatibility";
const EMULATOR_HOST = process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8080";
const [host, portText] = EMULATOR_HOST.split(":");
const port = Number(portText || 8080);
const rules = fs.readFileSync(
  path.resolve(__dirname, "../../../firestore.phase1.rules"),
  "utf8",
);
const envs = ["develop", "production"];
const legacyCollections = [
  "config",
  "containers",
  "measures",
  "news",
  "orderLines",
  "orders",
  "products",
  "users",
];
const privateShiftPlanningCollections = [
  "shiftPlanningRequests",
  "shiftPlanningState",
  "shiftRotations",
  "shiftRotationMappings",
  "shiftPlanningBundles",
  "shiftPlanningCandidates",
  "shiftPlanningSyncCommands",
  "shiftPlanningNotificationIntents",
  "shiftPlanningNotificationFences",
  "shiftPlanningNotificationIncidentFences",
  "shiftPlanningOperations",
  "shiftPlanningPublicEventLedgers",
  "deliveryCalendarMutationReceipts",
];

let testEnv;

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {host, port, rules},
  });
});

after(async () => {
  await testEnv.cleanup();
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

test("phase 1 preserves every known authenticated legacy collection", async () => {
  const authenticatedDb = testEnv.authenticatedContext("legacy-user").firestore();
  const unauthenticatedDb = testEnv.unauthenticatedContext().firestore();

  for (const env of envs) {
    for (const collection of legacyCollections) {
      const path = `${env}/collections/${collection}/compat-smoke`;
      await assertSucceeds(authenticatedDb.doc(path).set({value: collection}));
      await assertSucceeds(authenticatedDb.doc(path).get());
      await assertFails(unauthenticatedDb.doc(path).get());
    }
    await assertFails(
      authenticatedDb.doc(`${env}/collections/authLinks/forged`).set({
        memberId: "admin",
      }),
    );
    await assertFails(
      authenticatedDb.doc(`${env}/collections/unknown/forged`).set({
        value: true,
      }),
    );
  }
});

test("phase 1 leaves the previously deployed plus contract unchanged", async () => {
  const db = testEnv.authenticatedContext("plus-user").firestore();
  const unauthenticatedDb = testEnv.unauthenticatedContext().firestore();

  for (const env of envs) {
    const product = `${env}/plus-collections/products/product`;
    const validOrder = `${env}/plus-collections/orders/valid-order`;
    const invalidOrder = `${env}/plus-collections/orders/invalid-order`;

    await assertSucceeds(db.doc(product).set({name: "Compatible"}));
    await assertSucceeds(db.doc(product).get());
    await assertFails(unauthenticatedDb.doc(product).get());
    await assertSucceeds(db.doc(validOrder).set({userId: "plus-user"}));
    await assertFails(db.doc(invalidOrder).set({
      userId: "plus-user",
      producerStatus: "prepared",
    }));
  }
});

test("phase 1 preserves profile writes and keeps eligibility history with the admin upsert", async () => {
  const db = testEnv.authenticatedContext("profile-client").firestore();
  for (const env of envs) {
    const path = `${env}/plus-collections/users/person`;
    const member = db.doc(path);
    const eligible = {roles: ["member"], isActive: true, isCommonPurchaseManager: false};
    const sourcePath = `${env}/plus-collections/shiftMembershipState/person/source/eligibility`;
    const source = db.doc(sourcePath);
    const date = new Date(1_700_000_000_000);
    await assertFails(member.set(eligible));
    await assertFails(source.set({eligible: true}));
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await context.firestore().doc(path).set({...eligible, authUid: "profile-client"});
      await context.firestore().doc(`${env}/plus-collections/authLinks/profile-client`).set({memberId: "person"});
      await context.firestore().doc(sourcePath).set({eligible: true});
    });
    await assertSucceeds(member.update({displayName: "Renamed"}));
    await assertSucceeds(member.collection("devices").doc("local").set({lastSeen: date}));
    await assertFails(member.update({isActive: false}));
    await assertFails(member.update({roles: ["member", "producer"]}));
    await assertFails(member.update({authUid: "different-account"}));
    await assertFails(member.update({isCommonPurchaseManager: true}));
    await assertFails(member.set({displayName: "Dropped eligibility"}));
    await assertFails(source.get());
    await assertFails(source.update({eligible: false}));
    await assertFails(source.delete());
    await assertFails(member.delete());
  }
});

test("phase 1 exposes only the authoritative Ecocesta price document to clients", async () => {
  const db = testEnv.authenticatedContext("price-client").firestore();
  const anonymousDb = testEnv.unauthenticatedContext().firestore();
  for (const env of envs) {
    const root = `${env}/plus-collections`;
    const path = `${root}/ecocestaPricing/schedule`;
    const linkPath = `${root}/authLinks/price-client`;
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await context.firestore().doc(path).set({schemaVersion: 1, changes: {}});
      await context.firestore().doc(linkPath).set({memberId: "member"});
    });
    await assertSucceeds(db.doc(path).get());
    await assertFails(anonymousDb.doc(path).get());
    await assertFails(db.doc(path).update({baselinePriceCents: 100}));
    await assertFails(db.doc(path).delete());
    await assertFails(db.collection(`${root}/ecocestaPricing`).get());
    await assertFails(db.doc(`${root}/ecocestaPricing/other`).set({price: 1}));
    await assertSucceeds(db.doc(linkPath).get());
    await assertFails(db.doc(linkPath).update({memberId: "admin"}));
  }
});

test("phase 1 reserves the production order-window settings to the backend", async () => {
  const path = "production/plus-collections/config/global";
  const db = testEnv.authenticatedContext("price-client").firestore();
  const config = db.doc(path);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().doc(path).set({deliveryDayOfWeek: "WED"});
  });
  await assertSucceeds(config.update({cacheExpirationMinutes: 10}));
  await assertFails(config.update({deliveryDayOfWeek: "THU"}));
  await assertFails(config.update({deliveryDateOfWeek: "THU"}));
  await assertFails(config.update({"otherConfig.deliveryDayOfWeek": "THU"}));
  await assertFails(config.update({"otherConfig.deliveryDateOfWeek": "THU"}));
  await assertFails(config.delete());
});

test("phase 1 keeps delivery calendar readable but rejects every direct write", async () => {
  const db = testEnv.authenticatedContext("plus-user").firestore();
  const unauthenticatedDb = testEnv.unauthenticatedContext().firestore();

  for (const env of envs) {
    const existing = `${env}/plus-collections/deliveryCalendar/2026-W36`;
    const created = `${env}/plus-collections/deliveryCalendar/2026-W37`;
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await context.firestore().doc(existing).set({
        weekKey: "2026-W36",
        updatedBy: "backend",
      });
    });

    await assertSucceeds(db.doc(existing).get());
    await assertFails(unauthenticatedDb.doc(existing).get());
    await assertFails(db.doc(created).set({
      weekKey: "2026-W37",
      updatedBy: "legacy-client",
    }));
    await assertFails(db.doc(existing).update({updatedBy: "offline-queue"}));
    await assertFails(db.doc(existing).delete());
  }
});

test("phase 1 keeps shifts readable but rejects every direct write", async () => {
  const db = testEnv.authenticatedContext("plus-user").firestore();
  const unauthenticatedDb = testEnv.unauthenticatedContext().firestore();

  for (const env of envs) {
    const existing = `${env}/plus-collections/shifts/shift-existing`;
    const created = `${env}/plus-collections/shifts/shift-created`;
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await context.firestore().doc(existing).set({
        type: "delivery",
        source: "app",
      });
    });

    await assertSucceeds(db.doc(existing).get());
    await assertFails(unauthenticatedDb.doc(existing).get());
    await assertFails(db.doc(created).set({type: "delivery", source: "app"}));
    await assertFails(db.doc(existing).update({status: "confirmed"}));
    await assertFails(db.doc(existing).delete());
  }
});

test("phase 1 keeps shift swaps readable but rejects direct writes", async () => {
  const db = testEnv.authenticatedContext("plus-user").firestore();
  const unauthenticatedDb = testEnv.unauthenticatedContext().firestore();

  for (const env of envs) {
    const existing = `${env}/plus-collections/shiftSwapRequests/swap-existing`;
    const created = `${env}/plus-collections/shiftSwapRequests/swap-created`;
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await context.firestore().doc(existing).set({status: "open"});
    });

    await assertSucceeds(db.doc(existing).get());
    await assertFails(unauthenticatedDb.doc(existing).get());
    await assertFails(db.doc(created).set({status: "open"}));
    await assertFails(db.doc(existing).update({status: "cancelled"}));
    await assertFails(db.doc(existing).delete());
  }
});

test("phase 1 exposes only public startup config without authentication", async () => {
  const unauthenticatedDb = testEnv.unauthenticatedContext().firestore();

  for (const env of envs) {
    await assertSucceeds(
      unauthenticatedDb.doc(`${env}/plus-collections/config/public`).get(),
    );
    await assertFails(
      unauthenticatedDb.doc(`${env}/plus-collections/config/global`).get(),
    );
    await assertFails(
      unauthenticatedDb.doc(`${env}/plus-collections/products/product`).get(),
    );
  }
  await assertFails(
    unauthenticatedDb.doc("preview/plus-collections/config/public").get(),
  );
});

test("phase 1 rejects unsupported environments and unrelated roots", async () => {
  const db = testEnv.authenticatedContext("tester").firestore();
  await assertFails(
    db.doc("preview/collections/users/user").set({value: true}),
  );
  await assertFails(db.doc("unrelated/root/document/value").set({value: true}));
});

test("phase 1 closes every private shift-planning partition", async () => {
  const db = testEnv.authenticatedContext("legacy-admin").firestore();

  for (const env of envs) {
    for (const collection of privateShiftPlanningCollections) {
      const path = `${env}/plus-collections/${collection}/private-document`;
      const nestedPath = collection === "shiftPlanningSyncCommands" ?
        `${path}/externalSubmissions/sheets` :
        collection === "shiftPlanningOperations" ?
          `${path}/sheetsImport/submission` : `${path}/nested/value`;
      await testEnv.withSecurityRulesDisabled(async (context) => {
        await context.firestore().doc(path).set({schemaVersion: 1});
        await context.firestore().doc(nestedPath).set({schemaVersion: 1});
      });
      await assertFails(db.doc(path).get());
      await assertFails(db.doc(nestedPath).get());
      await assertFails(db.doc(path).set({schemaVersion: 1}));
      await assertFails(db.doc(nestedPath).set({schemaVersion: 1}));
      await assertFails(db.doc(path).update({schemaVersion: 2}));
      await assertFails(db.doc(path).delete());
    }
  }
});
