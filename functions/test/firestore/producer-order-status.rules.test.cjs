const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const {after, before, beforeEach, test} = require("node:test");
const {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
} = require("@firebase/rules-unit-testing");

const PROJECT_ID = "demo-reguerta-hu045";
const EMULATOR_HOST = process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8080";
const [host, portText] = EMULATOR_HOST.split(":");
const port = Number(portText || 8080);
const rulesProfile = process.env.REGUERTA_ORDER_STATUS_RULES_PROFILE || "strict";
assert.ok(["strict", "phase1", "develop-coverage", "develop-writer-controls"].includes(rulesProfile));
const rules = fs.readFileSync(
  path.resolve(__dirname, `../../../firestore.${rulesProfile}.rules`),
  "utf8",
);

const envs = rulesProfile.startsWith("develop-") ? ["production"] : ["develop", "production"];
const datasets = ["plus-collections"];

const ACTORS = {
  producerOne: {
    memberId: "member_producer_001",
    uid: "uid_producer_001",
    roles: ["member", "producer"],
  },
  producerTwo: {
    memberId: "member_producer_002",
    uid: "uid_producer_002",
    roles: ["member", "producer"],
  },
  producerThree: {
    memberId: "member_producer_003",
    uid: "uid_producer_003",
    roles: ["member", "producer"],
  },
  producerAdmin: {
    memberId: "member_producer_admin_001",
    uid: "uid_producer_admin_001",
    roles: ["member", "producer", "admin"],
  },
  admin: {
    memberId: "member_admin_001",
    uid: "uid_admin_001",
    roles: ["member", "admin"],
  },
  consumer: {
    memberId: "member_consumer_001",
    uid: "uid_consumer_001",
    roles: ["member"],
  },
};

let testEnv;

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      host,
      port,
      rules,
    },
  });
});

after(async () => {
  await testEnv.cleanup();
});

beforeEach(async () => {
  await testEnv.clearFirestore();
  await seedBaseFixtures();
});

function orderPath(env, dataset, orderId) {
  return `${env}/${dataset}/orders/${orderId}`;
}

function actorPath(env, dataset, actorId) {
  return `${env}/${dataset}/users/${actorId}`;
}

function authLinkPath(env, dataset, uid) {
  return `${env}/${dataset}/authLinks/${uid}`;
}

function producerUpdatePayload(actorId, status) {
  return {
    ...(status === "delivered"
      ? {producerStatusDeliveryUpdatedBy: actorId}
      : {producerStatus: status, producerStatusUpdatedBy: actorId}),
    [`producerStatusesByVendor.${actorId}`]: status,
    updatedAt: new Date(),
  };
}

async function seedProducerStatuses(orderId, statusFields) {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    for (const env of envs) {
      for (const dataset of datasets) {
        await db.doc(orderPath(env, dataset, orderId)).set({
          userId: ACTORS.consumer.memberId,
          consumerStatus: "confirmado",
          weekKey: "2026-W16",
          total: 38.6,
          totalsByVendor: {
            [ACTORS.producerOne.memberId]: 20.5,
            [ACTORS.producerTwo.memberId]: 18.1,
          },
          ...statusFields,
        });
      }
    }
  });
}

async function seedBaseFixtures() {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();

    for (const env of envs) {
      for (const dataset of datasets) {
        for (const actor of Object.values(ACTORS)) {
          await db.doc(actorPath(env, dataset, actor.memberId)).set({
            authUid: actor.uid,
            roles: actor.roles,
            isActive: true,
          });
          await db.doc(authLinkPath(env, dataset, actor.uid)).set({
            memberId: actor.memberId,
          });
        }

        await db.doc(orderPath(env, dataset, "order_shared_001")).set({
          userId: "member_buyer_001",
          weekKey: "2026-W16",
          producerStatus: "unread",
          producerStatusesByVendor: {
            [ACTORS.producerOne.memberId]: "unread",
            [ACTORS.producerTwo.memberId]: "unread",
          },
          totalsByVendor: {
            [ACTORS.producerOne.memberId]: 20.5,
            [ACTORS.producerTwo.memberId]: 18.1,
          },
          updatedAt: new Date(),
        });
      }
    }
  });
}

test("producer can update only their own vendor status", async () => {
  for (const env of envs) {
    for (const dataset of datasets) {
      const producerContext = testEnv.authenticatedContext(ACTORS.producerOne.uid);
      const producerOrderRef = producerContext.firestore().doc(orderPath(env, dataset, "order_shared_001"));

      await assertSucceeds(
        producerOrderRef.update(
          producerUpdatePayload(ACTORS.producerOne.memberId, "prepared"),
        ),
      );

      const snapshot = await producerOrderRef.get();
      assert.equal(snapshot.get("producerStatus"), "prepared");
      assert.equal(
        snapshot.get(`producerStatusesByVendor.${ACTORS.producerOne.memberId}`),
        "prepared",
      );
    }
  }
});

test("producer cannot update another producer vendor key", async () => {
  for (const env of envs) {
    for (const dataset of datasets) {
      const producerContext = testEnv.authenticatedContext(ACTORS.producerOne.uid);
      const producerOrderRef = producerContext.firestore().doc(orderPath(env, dataset, "order_shared_001"));

      await assertFails(
        producerOrderRef.update({
          producerStatus: "prepared",
          [`producerStatusesByVendor.${ACTORS.producerTwo.memberId}`]: "prepared",
          producerStatusUpdatedBy: ACTORS.producerOne.memberId,
          updatedAt: new Date(),
        }),
      );
    }
  }
});

test("consumer cannot mutate producer status fields", async () => {
  for (const env of envs) {
    for (const dataset of datasets) {
      const consumerContext = testEnv.authenticatedContext(ACTORS.consumer.uid);
      const consumerOrderRef = consumerContext.firestore().doc(orderPath(env, dataset, "order_shared_001"));

      await assertFails(
        consumerOrderRef.update({
          producerStatus: "prepared",
          [`producerStatusesByVendor.${ACTORS.producerOne.memberId}`]: "prepared",
          producerStatusUpdatedBy: ACTORS.consumer.memberId,
          updatedAt: new Date(),
        }),
      );
    }
  }
});

test("admin can apply top-level producer status correction with explicit actor", async () => {
  for (const env of envs) {
    for (const dataset of datasets) {
      const adminContext = testEnv.authenticatedContext(ACTORS.admin.uid);
      const adminOrderRef = adminContext.firestore().doc(orderPath(env, dataset, "order_shared_001"));

      await assertSucceeds(
        adminOrderRef.update({
          producerStatus: "delivered",
          producerStatusUpdatedBy: ACTORS.admin.memberId,
          updatedAt: new Date(),
        }),
      );

      const snapshot = await adminOrderRef.get();
      assert.equal(snapshot.get("producerStatus"), "delivered");
      assert.equal(
        snapshot.get(`producerStatusesByVendor.${ACTORS.producerOne.memberId}`),
        "unread",
      );
    }
  }
});

test("producer transition delivered to read is denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();

    for (const env of envs) {
      for (const dataset of datasets) {
        await db.doc(orderPath(env, dataset, "order_shared_001")).set({
          userId: "member_buyer_001",
          weekKey: "2026-W16",
          producerStatus: "delivered",
          producerStatusesByVendor: {
            [ACTORS.producerOne.memberId]: "delivered",
            [ACTORS.producerTwo.memberId]: "unread",
          },
          totalsByVendor: {
            [ACTORS.producerOne.memberId]: 20.5,
            [ACTORS.producerTwo.memberId]: 18.1,
          },
          updatedAt: new Date(),
        });
      }
    }
  });

  for (const env of envs) {
    for (const dataset of datasets) {
      const producerContext = testEnv.authenticatedContext(ACTORS.producerOne.uid);
      const producerOrderRef = producerContext.firestore().doc(orderPath(env, dataset, "order_shared_001"));

      await assertFails(
        producerOrderRef.update(
          producerUpdatePayload(ACTORS.producerOne.memberId, "read"),
        ),
      );
    }
  }
});

test("delivery only advances the prepared vendor and leaves the other vendor free to prepare", async () => {
  const first = ACTORS.producerOne;
  const second = ACTORS.producerTwo;
  await seedProducerStatuses("order_mixed", {
    producerStatus: "prepared",
    producerStatusUpdatedBy: first.memberId,
    producerStatusesByVendor: {[first.memberId]: "prepared"},
  });

  const firstDb = testEnv.authenticatedContext(first.uid).firestore();
  const secondDb = testEnv.authenticatedContext(second.uid).firestore();
  for (const env of envs) {
    for (const dataset of datasets) {
      const path = orderPath(env, dataset, "order_mixed");
      const firstOrder = firstDb.doc(path);
      const secondOrder = secondDb.doc(path);

      await assertFails(secondOrder.update(producerUpdatePayload(second.memberId, "delivered")));
      await assertFails(firstOrder.update({
        ...producerUpdatePayload(first.memberId, "delivered"),
        producerStatus: "delivered",
      }));
      await assertSucceeds(firstOrder.update(producerUpdatePayload(first.memberId, "delivered")));
      const delivered = await firstOrder.get();
      assert.equal(delivered.get("producerStatus"), "prepared");
      assert.equal(delivered.get("producerStatusUpdatedBy"), first.memberId);
      assert.equal(delivered.get("producerStatusDeliveryUpdatedBy"), first.memberId);
      assert.deepEqual(delivered.get("producerStatusesByVendor"), {[first.memberId]: "delivered"});

      await assertSucceeds(secondOrder.update(producerUpdatePayload(second.memberId, "read")));
      await assertFails(secondOrder.update(producerUpdatePayload(second.memberId, "delivered")));
      await assertSucceeds(secondOrder.update(producerUpdatePayload(second.memberId, "prepared")));
      await assertFails(firstOrder.update(producerUpdatePayload(first.memberId, "read")));
      await assertSucceeds(firstOrder.update(producerUpdatePayload(first.memberId, "delivered")));
      const shared = await secondOrder.get();
      assert.deepEqual(shared.get("producerStatusesByVendor"), {
        [first.memberId]: "delivered",
        [second.memberId]: "prepared",
      });
      assert.equal(shared.get("producerStatusUpdatedBy"), second.memberId);
      assert.equal(shared.get("producerStatusDeliveryUpdatedBy"), first.memberId);
      assert.equal(shared.get("total"), 38.6);
    }
  }
});

test("a vendor can deliver its prepared portion when the order has no legacy status", async () => {
  const producer = ACTORS.producerOne;
  await seedProducerStatuses("order_scoped_only", {
    producerStatusesByVendor: {[producer.memberId]: "prepared"},
  });
  const db = testEnv.authenticatedContext(producer.uid).firestore();
  for (const env of envs) {
    for (const dataset of datasets) {
      const order = db.doc(orderPath(env, dataset, "order_scoped_only"));
      await assertSucceeds(order.update(producerUpdatePayload(producer.memberId, "delivered")));
      const delivered = await order.get();
      assert.equal(delivered.get("producerStatus"), undefined);
      assert.deepEqual(delivered.get("producerStatusesByVendor"), {[producer.memberId]: "delivered"});
    }
  }
});

test("a root-only historical delivery stays terminal and an admin fallback remains available", async () => {
  const first = ACTORS.producerOne;
  const second = ACTORS.producerTwo;
  await seedProducerStatuses("order_imported", {producerStatus: "delivered"});
  await seedProducerStatuses("order_admin_corrected", {
    producerStatus: "prepared",
    producerStatusUpdatedBy: ACTORS.admin.memberId,
    producerStatusesByVendor: {
      [first.memberId]: "read",
      [second.memberId]: null,
      [ACTORS.admin.memberId]: null,
    },
  });
  const db = testEnv.authenticatedContext(second.uid).firestore();
  for (const env of envs) {
    for (const dataset of datasets) {
      const imported = db.doc(orderPath(env, dataset, "order_imported"));
      await assertFails(imported.update(producerUpdatePayload(second.memberId, "read")));
      await assertFails(imported.update(producerUpdatePayload(second.memberId, "prepared")));
      await assertFails(imported.update(producerUpdatePayload(second.memberId, "delivered")));
      const historical = await imported.get();
      assert.equal(historical.get("producerStatus"), "delivered");
      assert.equal(historical.get("producerStatusesByVendor"), undefined);

      const corrected = db.doc(orderPath(env, dataset, "order_admin_corrected"));
      await assertSucceeds(corrected.update(producerUpdatePayload(second.memberId, "delivered")));
      const delivered = await corrected.get();
      assert.equal(delivered.get("producerStatus"), "prepared");
      assert.deepEqual(delivered.get("producerStatusesByVendor"), {
        [first.memberId]: "read",
        [second.memberId]: "delivered",
        [ACTORS.admin.memberId]: null,
      });
    }
  }
});

test("two prepared vendors can deliver concurrently while preserving both entries", async () => {
  const first = ACTORS.producerOne;
  const second = ACTORS.producerTwo;
  await seedProducerStatuses("order_concurrent", {
    producerStatus: "prepared",
    producerStatusUpdatedBy: second.memberId,
    producerStatusesByVendor: {[first.memberId]: "prepared", [second.memberId]: "prepared"},
  });

  const firstDb = testEnv.authenticatedContext(first.uid).firestore();
  const secondDb = testEnv.authenticatedContext(second.uid).firestore();
  for (const env of envs) {
    for (const dataset of datasets) {
      const ref = orderPath(env, dataset, "order_concurrent");
      const firstOrder = firstDb.doc(ref);
      const secondOrder = secondDb.doc(ref);
      await assertFails(firstOrder.update({
        ...producerUpdatePayload(first.memberId, "delivered"),
        [`producerStatusesByVendor.${second.memberId}`]: "delivered",
      }));
      await assertFails(firstOrder.update({
        ...producerUpdatePayload(first.memberId, "delivered"),
        total: 0,
      }));
      await Promise.all([
        assertSucceeds(firstOrder.update(producerUpdatePayload(first.memberId, "delivered"))),
        assertSucceeds(secondOrder.update(producerUpdatePayload(second.memberId, "delivered"))),
      ]);
      const delivered = await firstOrder.get();
      assert.deepEqual(delivered.get("producerStatusesByVendor"), {
        [first.memberId]: "delivered",
        [second.memberId]: "delivered",
      });
      assert.equal(delivered.get("producerStatus"), "prepared");
      assert.equal(delivered.get("producerStatusUpdatedBy"), second.memberId);
      assert.ok([first.memberId, second.memberId].includes(delivered.get("producerStatusDeliveryUpdatedBy")));
      assert.equal(delivered.get("total"), 38.6);
    }
  }
});

test("a prepared legacy order permits its vendor to deliver without writing the legacy status", async () => {
  const producer = ACTORS.producerOne;
  await seedProducerStatuses("order_legacy_prepared", {
    producerStatus: "prepared",
    totalsByVendor: {[producer.memberId]: 38.6},
  });
  const producerDb = testEnv.authenticatedContext(producer.uid).firestore();
  const unrelated = ACTORS.producerTwo;
  const unrelatedDb = testEnv.authenticatedContext(unrelated.uid).firestore();
  for (const env of envs) {
    for (const dataset of datasets) {
      const ref = orderPath(env, dataset, "order_legacy_prepared");
      const order = producerDb.doc(ref);
      await assertFails(unrelatedDb.doc(ref).update(producerUpdatePayload(unrelated.memberId, "delivered")));
      await assertFails(unrelatedDb.doc(ref).update(producerUpdatePayload(producer.memberId, "delivered")));
      await assertSucceeds(order.update(producerUpdatePayload(producer.memberId, "delivered")));
      const delivered = await order.get();
      assert.equal(delivered.get("producerStatus"), "prepared");
      assert.equal(delivered.get("producerStatusUpdatedBy"), undefined);
      assert.equal(delivered.get("producerStatusDeliveryUpdatedBy"), producer.memberId);
      assert.deepEqual(delivered.get("producerStatusesByVendor"), {[producer.memberId]: "delivered"});
    }
  }
});

test("both vendors can deliver genuine legacy and admin-corrected prepared orders", async () => {
  const first = ACTORS.producerOne;
  const second = ACTORS.producerTwo;
  const orders = [
    {id: "order_imported_prepared", legacyActor: undefined},
    {id: "order_admin_prepared", legacyActor: ACTORS.admin.memberId},
  ];
  for (const {id, legacyActor} of orders) {
    await seedProducerStatuses(id, {
      producerStatus: "prepared",
      ...(legacyActor ? {producerStatusUpdatedBy: legacyActor} : {}),
    });
  }
  const firstDb = testEnv.authenticatedContext(first.uid).firestore();
  const secondDb = testEnv.authenticatedContext(second.uid).firestore();
  for (const env of envs) {
    for (const dataset of datasets) {
      for (const {id, legacyActor} of orders) {
        const ref = orderPath(env, dataset, id);
        const firstOrder = firstDb.doc(ref);
        const secondOrder = secondDb.doc(ref);
        await assertSucceeds(firstOrder.update(producerUpdatePayload(first.memberId, "delivered")));
        const firstDelivery = await firstOrder.get();
        assert.equal(firstDelivery.get("producerStatusUpdatedBy"), legacyActor);
        assert.equal(firstDelivery.get("producerStatusDeliveryUpdatedBy"), first.memberId);
        await assertSucceeds(secondOrder.update(producerUpdatePayload(second.memberId, "delivered")));
        const bothDelivered = await secondOrder.get();
        assert.equal(bothDelivered.get("producerStatus"), "prepared");
        assert.equal(bothDelivered.get("producerStatusUpdatedBy"), legacyActor);
        assert.equal(bothDelivered.get("producerStatusDeliveryUpdatedBy"), second.memberId);
        assert.deepEqual(bothDelivered.get("producerStatusesByVendor"), {
          [first.memberId]: "delivered",
          [second.memberId]: "delivered",
        });
      }
    }
  }
});

test("delivery audit actor can only be recorded by the producer delivering their own portion", async () => {
  const producer = ACTORS.producerOne;
  const other = ACTORS.producerTwo;
  const admin = ACTORS.admin;
  const buyer = ACTORS.consumer;
  await seedProducerStatuses("order_audit", {
    producerStatus: "prepared",
    producerStatusUpdatedBy: admin.memberId,
    producerStatusesByVendor: {[producer.memberId]: "prepared", [other.memberId]: "prepared"},
  });
  const producerDb = testEnv.authenticatedContext(producer.uid).firestore();
  const adminDb = testEnv.authenticatedContext(admin.uid).firestore();
  const buyerDb = testEnv.authenticatedContext(buyer.uid).firestore();
  for (const env of envs) {
    for (const dataset of datasets) {
      const ref = orderPath(env, dataset, "order_audit");
      const order = producerDb.doc(ref);
      await assertFails(order.update({producerStatusDeliveryUpdatedBy: producer.memberId}));
      await assertFails(order.update({producerStatusLegacyGlobalActor: producer.memberId}));
      await assertFails(order.update({
        ...producerUpdatePayload(producer.memberId, "delivered"),
        producerStatusLegacyGlobalActor: producer.memberId,
      }));
      await assertFails(order.update({
        ...producerUpdatePayload(producer.memberId, "delivered"),
        producerStatusUpdatedBy: producer.memberId,
      }));
      await assertFails(order.update({
        ...producerUpdatePayload(producer.memberId, "delivered"),
        producerStatusDeliveryUpdatedBy: other.memberId,
      }));
      await assertFails(order.update({
        producerStatusUpdatedBy: producer.memberId,
        [`producerStatusesByVendor.${producer.memberId}`]: "delivered",
      }));
      await assertFails(order.update({
        ...producerUpdatePayload(producer.memberId, "read"),
        producerStatusDeliveryUpdatedBy: producer.memberId,
      }));
      await assertFails(adminDb.doc(ref).update({
        producerStatus: "prepared",
        producerStatusUpdatedBy: admin.memberId,
        producerStatusDeliveryUpdatedBy: admin.memberId,
      }));
      await assertFails(adminDb.doc(ref).update({
        producerStatus: "read",
        producerStatusUpdatedBy: admin.memberId,
        producerStatusLegacyGlobalActor: admin.memberId,
      }));
      await assertFails(buyerDb.doc(ref).update({producerStatusDeliveryUpdatedBy: buyer.memberId}));
      await assertSucceeds(order.update(producerUpdatePayload(producer.memberId, "delivered")));
      await assertSucceeds(adminDb.doc(ref).update({
        producerStatus: "read",
        producerStatusUpdatedBy: admin.memberId,
      }));
      const corrected = await order.get();
      assert.equal(corrected.get("producerStatusDeliveryUpdatedBy"), producer.memberId);
      assert.equal(corrected.get("producerStatusUpdatedBy"), admin.memberId);
    }
  }
});

test("a producer who corrected the legacy status can deliver and keep it available to the other vendors", async () => {
  const admin = ACTORS.producerAdmin;
  const first = ACTORS.producerOne;
  const second = ACTORS.producerTwo;
  const third = ACTORS.producerThree;
  const priorLegacyGlobalActor = "member_imported_producer";
  await seedProducerStatuses("order_admin_producer", {
    producerStatus: "read",
    producerStatusUpdatedBy: priorLegacyGlobalActor,
    producerStatusLegacyGlobalActor: priorLegacyGlobalActor,
    producerStatusesByVendor: {[priorLegacyGlobalActor]: "delivered"},
    totalsByVendor: {[admin.memberId]: 10, [first.memberId]: 10, [second.memberId]: 10, [third.memberId]: 8.6},
  });

  const dbByVendor = [admin, first, second, third].map((actor) => testEnv.authenticatedContext(actor.uid).firestore());
  for (const env of envs) {
    for (const dataset of datasets) {
      const ref = orderPath(env, dataset, "order_admin_producer");
      const [adminOrder, firstOrder, secondOrder, thirdOrder] = dbByVendor.map((db) => db.doc(ref));
      await assertSucceeds(adminOrder.update({
        producerStatus: "prepared",
        producerStatusUpdatedBy: admin.memberId,
      }));
      const deliverAdmin = producerUpdatePayload(admin.memberId, "delivered");
      await assertFails(adminOrder.update(deliverAdmin));
      await assertFails(adminOrder.update({...deliverAdmin, producerStatusLegacyGlobalActor: first.memberId}));
      await assertSucceeds(adminOrder.update({...deliverAdmin, producerStatusLegacyGlobalActor: admin.memberId}));
      await assertSucceeds(firstOrder.update(producerUpdatePayload(first.memberId, "delivered")));
      const delivered = await firstOrder.get();
      assert.equal(delivered.get("producerStatus"), "prepared");
      assert.equal(delivered.get("producerStatusUpdatedBy"), admin.memberId);
      assert.equal(delivered.get("producerStatusLegacyGlobalActor"), admin.memberId);
      assert.equal(delivered.get("producerStatusDeliveryUpdatedBy"), first.memberId);
      assert.deepEqual(delivered.get("producerStatusesByVendor"), {
        [priorLegacyGlobalActor]: "delivered",
        [admin.memberId]: "delivered",
        [first.memberId]: "delivered",
      });

      await assertFails(secondOrder.update({
        ...producerUpdatePayload(second.memberId, "prepared"),
        producerStatusLegacyGlobalActor: second.memberId,
      }));
      await assertSucceeds(secondOrder.update(producerUpdatePayload(second.memberId, "prepared")));
      const mirrored = await secondOrder.get();
      assert.equal(mirrored.get("producerStatusUpdatedBy"), second.memberId);
      assert.equal(mirrored.get("producerStatusLegacyGlobalActor"), admin.memberId);
      await assertFails(thirdOrder.update(producerUpdatePayload(third.memberId, "delivered")));
      await assertSucceeds(thirdOrder.update(producerUpdatePayload(third.memberId, "read")));
    }
  }
});

test("order creation cannot include delivery audit metadata", async () => {
  const buyer = ACTORS.consumer;
  const db = testEnv.authenticatedContext(buyer.uid).firestore();
  for (const env of envs) {
    for (const dataset of datasets) {
      const data = {
        userId: buyer.memberId,
        weekKey: "2026-W16",
        consumerStatus: "confirmado",
        total: 0,
        totalsByVendor: {},
        producerStatus: "unread",
      };
      for (const auditField of ["producerStatusDeliveryUpdatedBy", "producerStatusLegacyGlobalActor"]) {
        await assertFails(db.doc(orderPath(env, dataset, "forged_delivery_actor")).set({
          ...data,
          [auditField]: buyer.memberId,
        }));
      }
      await assertSucceeds(db.doc(orderPath(env, dataset, "valid_new_order")).set(data));
    }
  }
});

test("order creation with non-unread producerStatus is denied", async () => {
  for (const env of envs) {
    for (const dataset of datasets) {
      const consumerContext = testEnv.authenticatedContext(ACTORS.consumer.uid);
      const createRef = consumerContext.firestore().doc(orderPath(env, dataset, "order_new_002"));

      await assertFails(
        createRef.set({
          userId: ACTORS.consumer.memberId,
          weekKey: "2026-W17",
          producerStatus: "prepared",
          totalsByVendor: {
            [ACTORS.producerOne.memberId]: 11.0,
          },
          updatedAt: new Date(),
        }),
      );
    }
  }
});
