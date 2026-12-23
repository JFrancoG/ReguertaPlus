"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const {initializeTestEnvironment} = require("@firebase/rules-unit-testing");
const {doc, getDocFromServer, setDoc, updateDoc, deleteDoc, setLogLevel,
  disableNetwork, enableNetwork, onSnapshot, runTransaction} = require("firebase/firestore");

const projectId = "demo-reguerta-w53";
const host = process.env.FIRESTORE_EMULATOR_HOST;
const root = "develop/collections/";
const gate = "develop/w53Gate";
const cutoff = Date.parse("2027-01-04T00:00:00+01:00") / 1000;
const order = {week: 53, userId: "member", name: "Test", surname: "Member"};
const line = {week: 53, orderId: "old", userId: "member", productId: "apple",
  quantity: 1, subtotal: 2.5, companyName: "farm"};

// Lab only. Replace the overlapping grant, never append a second allow.
// The separate stock switch deliberately demonstrates the reopening tradeoff.
function experiment(mode) {
  const source = fs.readFileSync(path.join(__dirname, "../../firestore." + mode + ".rules"), "utf8");
  const block = /match \/\{env\}\/collections\/\{collectionId\}\/\{document=\*\*\} \{\s+allow read, write: if ([^;]+);\s+\}/g;
  assert.equal([...source.matchAll(block)].length, 1);
  return source.replace(block, (_, original) => `
    function allowedWeek(row, week) {
      return row.week == week;
    }
    function allowedLine(row, week) {
      let parent = get(/databases/$(database)/documents/develop/collections/orders/$(row.orderId)).data;
      return allowedWeek(row, week) && allowedWeek(parent, week) && row.userId == parent.userId;
    }
    function allowedDocument(col, row, week) {
      return col == 'orders' ? allowedWeek(row, week) : allowedLine(row, week);
    }
    function canWrite(col) {
      let state = get(/databases/$(database)/documents/develop/w53Gate).data;
      return state.open == true && state.week in [53, 1, 2] &&
        request.auth.token.auth_time > state.cutoff &&
        (col == 'products' ?
          (state.stock == true && request.method == 'update' &&
           request.resource.data.diff(resource.data).affectedKeys().hasOnly(['stock'])) :
          ((request.method == 'create' || allowedDocument(col, resource.data, state.week)) &&
           (request.method == 'delete' || allowedDocument(col, request.resource.data, state.week))));
    }
    match /{env}/collections/{collectionId}/{document=**} {
      allow read: if ${original};
      allow write: if (${original}) && env == 'develop' &&
        collectionId in ['orders','orderLines','products'] && canWrite(collectionId);
    }`);
}
const denied = (write) => assert.rejects(write, {code: "permission-denied"});
const ref = (db, key) => doc(db, root + key);
const stock = (db, delta) => runTransaction(db, async (tx) => {
  const product = ref(db, "products/apple");
  const current = (await tx.get(product)).data().stock;
  tx.update(product, {stock: current + delta});
});

for (const mode of ["phase1", "strict"]) {
  test(mode + " server-side legacy closure", {skip: !host, timeout: 60000}, async (t) => {
    assert.equal(process.env.GCLOUD_PROJECT, projectId);
    assert.match(host, /^127\.0\.0\.1:\d+$/);
    setLogLevel("silent");
    const env = await initializeTestEnvironment({projectId, firestore: {rules: experiment(mode)}});
    const control = (state) => env.withSecurityRulesDisabled((ctx) =>
      setDoc(doc(ctx.firestore(), gate), {cutoff, week: 1, open: false, stock: false, ...state}));
    const client = (offset) => env.authenticatedContext("buyer",
      {auth_time: cutoff + offset, iat: cutoff + 100}).firestore();
    const old = client(-1), fresh = client(1);
    const read = async (key) => (await getDocFromServer(ref(fresh, key))).data();
    const unchanged = async () => {
      assert.deepEqual(await read("orders/old"), order);
      assert.deepEqual(await read("orderLines/original"), line);
      assert.equal(await read("orderLines/late"), undefined);
      assert.equal(await read("orders/late"), undefined);
      assert.equal((await read("products/apple")).stock, 10);
    };
    try {
      await env.clearFirestore();
      await env.withSecurityRulesDisabled((ctx) =>
        setDoc(ref(ctx.firestore(), "products/apple"), {stock: 11}));
      await t.test("missing control fails closed, then a W53 checkout succeeds", async () => {
        await denied(setDoc(ref(old, "orders/old"), order));
        await denied(setDoc(doc(old, gate), {open: true}));
        await control({open: true, week: 53, cutoff: 0, stock: true});
        await setDoc(ref(old, "orders/old"), order);
        await setDoc(ref(old, "orderLines/original"), line);
        await stock(old, -1);
        await unchanged();
      });
      await t.test("queued independent writes are rejected on reconnect to W01", async () => {
        await disableNetwork(old);
        const row = ref(old, "orderLines/late");
        let stop;
        const pending = new Promise((resolve, reject) => {
          stop = onSnapshot(row, {includeMetadataChanges: true}, (s) => {
            if (s.metadata.hasPendingWrites) resolve();
          }, reject);
        });
        const writes = [
          denied(setDoc(ref(old, "orders/late"), order)),
          denied(setDoc(row, line)),
          denied(updateDoc(ref(old, "products/apple"), {stock: 9})),
          denied(deleteDoc(ref(old, "orderLines/original"))),
        ];
        try {
          await pending;
          await unchanged();
          await control({});
          await control({open: true, stock: true});
        } finally {
          stop();
          await enableNetwork(old);
        }
        await Promise.all(writes);
        await unchanged();
      });
      await t.test("temporary freeze alone cannot discard an offline queue", async () => {
        await control({});
        const product = ref(old, "products/apple");
        assert.equal((await getDocFromServer(product)).data().stock, 10);
        await disableNetwork(old);
        let stop;
        const pending = new Promise((resolve, reject) => {
          stop = onSnapshot(product, {includeMetadataChanges: true}, (s) => {
            if (s.metadata.hasPendingWrites) resolve();
          }, reject);
        });
        const queued = updateDoc(product, {stock: 9});
        try {
          await pending;
          await unchanged();
          // Counterexample: restore product writes without requiring a new session.
          await control({open: true, cutoff: 0, stock: true});
        } finally {
          stop();
          await enableNetwork(old);
        }
        await queued;
        assert.equal((await read("products/apple")).stock, 9);
        await stock(fresh, 1);
        await unchanged();
      });
      await t.test("freeze blocks even a new login and cancellation in stock-first order", async () => {
        await control({});
        await denied(setDoc(ref(fresh, "orders/new"), {...order, week: 1}));
        await denied(stock(fresh, 1));
        await denied(stock(fresh, -1));
        await denied(deleteDoc(ref(fresh, "orders/old")));
        await denied(deleteDoc(ref(fresh, "orderLines/original")));
        await unchanged();
      });
      await t.test("relogin cannot reopen W53 or reassign a closed header or line", async () => {
        await control({open: true});
        const next = {...order, week: 1};
        await denied(setDoc(ref(old, "orders/new"), next));
        await denied(setDoc(ref(client(0), "orders/new"), next));
        await denied(setDoc(ref(fresh, "orders/late"), order));
        await denied(setDoc(ref(fresh, "orderLines/late"), line));
        await denied(updateDoc(ref(fresh, "orders/old"), {week: 1}));
        await denied(deleteDoc(ref(fresh, "orders/old")));
        await denied(deleteDoc(ref(fresh, "orderLines/original")));
        await denied(setDoc(ref(fresh, "orderLines/late"), {...line, week: 1}));
        await setDoc(ref(fresh, "orders/new"), next);
        const nextLine = {...line, week: 1, orderId: "new"};
        await denied(setDoc(ref(fresh, "orderLines/original"), nextLine));
        await setDoc(ref(fresh, "orderLines/new"), nextLine);
        // iOS saves the line before decrementing. The line survives rejection.
        await denied(stock(fresh, -1));
        assert.deepEqual(await read("orderLines/new"), nextLine);
        await unchanged();
      });
      await t.test("reopening stock also admits an unrelated W53 cancellation increment", async () => {
        await control({open: true, stock: true});
        await stock(fresh, -1);
        assert.equal((await read("products/apple")).stock, 9);
        await stock(fresh, 1);
        await denied(deleteDoc(ref(fresh, "orderLines/original")));
        assert.equal((await read("products/apple")).stock, 10);
        assert.deepEqual(await read("orderLines/original"), line);
        assert.equal((await read("orderLines/new")).quantity, 1);
      });
      await t.test("W02 rejects W01 edits and accepts a new W02 checkout", async () => {
        await control({week: 2, open: true, stock: true});
        await denied(updateDoc(ref(fresh, "orderLines/new"), {quantity: 2}));
        await denied(deleteDoc(ref(fresh, "orders/new")));
        await setDoc(ref(fresh, "orders/second"), {...order, week: 2});
        const item = {...line, week: 2, orderId: "second"};
        await setDoc(ref(fresh, "orderLines/second"), item);
        await stock(fresh, -1);
        assert.deepEqual(await read("orderLines/second"), item);
        assert.equal((await read("products/apple")).stock, 9);
      });
    } finally {
      await env.cleanup();
    }
  });
}
