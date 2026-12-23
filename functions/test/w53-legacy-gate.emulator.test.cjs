"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const {initializeTestEnvironment, assertFails} = require("@firebase/rules-unit-testing");
const {doc, getDoc, setDoc, updateDoc, deleteDoc, setLogLevel, disableNetwork, enableNetwork, onSnapshot} = require("firebase/firestore");

const projectId = "demo-reguerta-w53";
const host = process.env.FIRESTORE_EMULATOR_HOST;
const root = "develop/collections/";
const cut = 1799000000;
const control = "develop/w53Gate";
const line = {userId: "member", orderId: "o", productId: "regular", quantity: 1,
  week: 1, companyName: "Example", subtotal: 1};
const order = {userId: "member", week: 1, name: "Test", surname: "Member"};

const {candidate} = require("./w53-legacy-gate.cjs");

for (const mode of ["phase1", "strict"]) {
  test(mode + " legacy cutover experiment", {skip: !host}, async (t) => {
    assert.equal(process.env.GCLOUD_PROJECT, projectId);
    assert.match(host, /^(127\.0\.0\.1|localhost):\d+$/);
    const rules = candidate(fs.readFileSync(path.join(__dirname, "../../firestore." + mode + ".rules"), "utf8"));
    setLogLevel("silent");
    const env = await initializeTestEnvironment({projectId, firestore: {rules}});
    try {
      await env.clearFirestore();
      const session = (authTime) => env.authenticatedContext("test-member",
        {auth_time: authTime, iat: cut + 100}).firestore();
      const old = session(cut - 1), fresh = session(cut + 1);
      const ref = (db, key) => doc(db, root + key);
      const gate = (open) => env.withSecurityRulesDisabled((ctx) =>
        setDoc(doc(ctx.firestore(), control), {open, cutoff: cut}));
      await t.test("ordinary legacy access without a gate, protected control", async () => {
        await setDoc(ref(old, "orders/o"), order);
        await setDoc(ref(old, "products/regular"), {stock: 10, container: "unit"});
        await assertFails(setDoc(doc(old, control), {open: true, cutoff: 0}));
        await assertFails(setDoc(ref(env.unauthenticatedContext().firestore(), "orders/x"), order));
      });
      await t.test("a pending offline line is rejected on reconnect after cutover", async () => {
        const offline = session(cut - 1);
        const row = ref(offline, "orderLines/offline");
        await disableNetwork(offline);
        let stop;
        const pending = new Promise((resolve, reject) => {
          stop = onSnapshot(row, {includeMetadataChanges: true}, (snapshot) => {
            if (snapshot.metadata.hasPendingWrites) resolve();
          }, reject);
        });
        const write = assertFails(setDoc(row, line));
        try {
          await pending;
          await gate(true);
        } finally {
          stop();
          await enableNetwork(offline);
        }
        await write;
        assert.equal((await getDoc(ref(fresh, "orderLines/offline"))).exists(), false);
      });
      await t.test("freeze also stops stock edits and cancellations, reads still work", async () => {
        await gate(false);
        await assertFails(setDoc(ref(fresh, "orderLines/new"), line));
        await assertFails(deleteDoc(ref(fresh, "orders/o")));
        await assertFails(updateDoc(ref(fresh, "products/regular"), {stock: 11}));
        assert.equal((await getDoc(ref(old, "products/regular"))).data().stock, 10);
      });
      await t.test("a renewed token with old login time remains blocked, including queued lines", async () => {
        await gate(true);
        await assertFails(setDoc(ref(old, "orders/o2"), order));
        await assertFails(setDoc(ref(old, "orderLines/queued"), line));
        await assertFails(setDoc(ref(session(cut), "orderLines/boundary"), line));
        await assertFails(updateDoc(ref(old, "products/regular"), {stock: 9}));
        await assertFails(deleteDoc(ref(old, "orders/o")));
        assert.equal((await getDoc(ref(fresh, "orderLines/queued"))).exists(), false);
      });
      await t.test("fresh session still accepts a non-basket line without proof of a basket", async () => {
        await setDoc(ref(fresh, "orders/o"), order);
        await setDoc(ref(fresh, "orderLines/first"), line);
        await updateDoc(ref(fresh, "products/regular"), {stock: 9});
      });
      await t.test("mid-order freeze leaves a partial cart and stock change", async () => {
        await gate(false);
        await assertFails(setDoc(ref(fresh, "orderLines/second"), {...line, productId: "basket"}));
        assert.equal((await getDoc(ref(fresh, "orderLines/first"))).exists(), true);
        assert.equal((await getDoc(ref(fresh, "products/regular"))).data().stock, 9);
        await env.withSecurityRulesDisabled((ctx) => deleteDoc(doc(ctx.firestore(), control)));
        await setDoc(ref(old, "orders/unlocked"), order);
      });
    } finally {
      await env.cleanup();
    }
  });
}
