"use strict";
const assert = require("node:assert/strict");
const {initializeTestEnvironment} = require("@firebase/rules-unit-testing");
const {doc, getDocFromServer, setDoc, updateDoc, deleteDoc, writeBatch, Timestamp, setLogLevel,
  disableNetwork, enableNetwork, getDocFromCache, runTransaction, increment} = require("firebase/firestore");
const {candidate, cutoff} = require("./freeze.cjs");
const projectId = "demo-w53-freeze";
assert.equal(process.env.GCLOUD_PROJECT, projectId);
assert.equal(process.env.FIRESTORE_EMULATOR_HOST, "127.0.0.1:18453");
assert.equal(new Date(cutoff).toISOString(), "2027-01-03T23:00:00.000Z");
const denied = promise => assert.rejects(promise, {code: "permission-denied"});
const data = async ref => (await getDocFromServer(ref)).data();
setLogLevel("silent");

async function exercise(profile, simulated) {
  const rules = candidate(profile, simulated);
  assert.equal(rules.includes("production/labClock"), simulated);
  const env = await initializeTestEnvironment({projectId, firestore: {host: "127.0.0.1", port: 18453, rules}});
  try {
    await env.clearFirestore();
    const clock = "production/labClock";
    const tick = ms => env.withSecurityRulesDisabled(ctx =>
      setDoc(doc(ctx.firestore(), clock), {now: Timestamp.fromMillis(ms)}));
    const db = env.authenticatedContext("buyer").firestore();
    const root = "production/collections/";
    const ref = key => doc(db, root + key);
    const order = ref("orders/a"), line = ref("orderLines/b"), product = ref("products/c");
    const header = {userId: "buyer", week: 53};
    const row = {...header, productId: "c", orderId: "a", quantity: 1};
    const decrement = () => runTransaction(db, async tx => {
      const current = await tx.get(product);
      tx.update(product, {stock: current.get("stock") - 1});
    });
    const check = async () => {
      assert.deepEqual(await data(order), header);
      assert.deepEqual(await data(line), row);
      assert.deepEqual(await data(product), {stock: 9});
    };
    await tick(cutoff - 1);
    await denied(setDoc(doc(db, clock), {now: Timestamp.fromMillis(0)}));
    await denied(setDoc(doc(env.unauthenticatedContext().firestore(), order.path), header));
    if (!simulated && Date.now() >= cutoff) {
      await denied(setDoc(product, {stock: 10}));
      await denied(setDoc(order, header));
      return;
    }
    await setDoc(product, {stock: 10});
    await setDoc(order, header);
    await setDoc(line, row);
    await decrement();
    await check();
    if (!simulated) {
      // Prove the private test clock is absent from the actual server-time variant.
      await tick(cutoff);
      if (Date.now() < cutoff) await updateDoc(product, {stock: 10});
      else await denied(updateDoc(product, {stock: 10}));
      return;
    }
    // A disconnected checkout that reaches the server before midnight must still succeed.
    const queued = ref("orders/in-time");
    await disableNetwork(db);
    const sent = setDoc(queued, header);
    assert.ok((await getDocFromCache(queued)).metadata.hasPendingWrites);
    await enableNetwork(db);
    await sent;
    assert.deepEqual(await data(queued), header);
    await deleteDoc(queued);
    const split = ref("orders/split");
    await setDoc(split, header);
    await tick(cutoff);
    await denied(setDoc(ref("orderLines/split"), {...row, orderId: "split"}));
    assert.deepEqual(await data(split), header);
    assert.equal(await data(ref("orderLines/split")), undefined);
    // If a line wins the race against midnight, the delayed stock transaction is still refused.
    await denied(decrement());
    await tick(cutoff - 1);
    const last = ref("orderLines/last");
    await setDoc(last, {...row, productId: "last"});
    await setDoc(ref("products/last"), {stock: 10});
    await tick(cutoff);
    await denied(updateDoc(ref("products/last"), {stock: increment(-1)}));
    assert.deepEqual(await data(last), {...row, productId: "last"});
    assert.equal((await data(ref("products/last"))).stock, 10);
    await denied(setDoc(product, {price: 5}));
    await denied(updateDoc(product, {price: 5, stock: 7}));
    await updateDoc(product, {price: 3});
    assert.deepEqual(await data(product), {stock: 9, price: 3});
    await setDoc(product, {stock: 9});
    const admin = env.authenticatedContext("administrator", {admin: true}).firestore();
    await denied(updateDoc(doc(admin, product.path), {stock: 11}));
    await denied(deleteDoc(doc(admin, order.path)));
    await denied(updateDoc(product, {stock: increment(1)}));
    await denied(deleteDoc(line));
    await denied(setDoc(ref("orders/a/nested/x"), header));
    const batch = writeBatch(db);
    batch.update(product, {stock: 8});
    batch.set(ref("news/batch"), {value: 1});
    await denied(batch.commit());
    assert.equal(await data(ref("news/batch")), undefined);
    await setDoc(ref("news/ordinary"), {value: 1});
    await updateDoc(ref("news/ordinary"), {value: 2});
    await setDoc(doc(db, "develop/collections/orders/dev"), header);
    await denied(setDoc(doc(db, "production/w53Audit2026"), {open: true}));
    for (const [target, value] of [[order, header], [line, row], [product, {stock: 9}]]) {
      await denied(setDoc(doc(db, target.path + "2"), value));
      await denied(deleteDoc(target));
      await denied(setDoc(target, target === product ? {stock: 8} : value));
    }
    await denied(updateDoc(order, {week: 1}));
    await denied(updateDoc(line, {week: 1, quantity: 3}));
    await check();

    // Independent SDK mutations. Verify a local queue, then inspect the server before reconnect.
    for (const arrival of [cutoff, cutoff + 22 * 60000, cutoff + 5 * 86400000]) {
      await tick(cutoff - 1);
      const pendingHeader = ref("orders/queued"), pendingLine = ref("orderLines/queued");
      const observer = env.authenticatedContext("observer").firestore();
      await disableNetwork(db);
      try {
        const acks = [
          setDoc(pendingHeader, header), setDoc(pendingLine, {...row, orderId: "queued"}),
          updateDoc(order, {week: 1}), deleteDoc(line), updateDoc(product, {stock: 8}),
        ].map(denied);
        const local = await getDocFromCache(product);
        assert.equal(local.metadata.hasPendingWrites, true);
        assert.equal(local.get("stock"), 8);
        assert.equal((await getDocFromCache(pendingLine)).metadata.hasPendingWrites, true);
        for (const [key, expected] of [[order, header], [line, row], [product, {stock: 9}],
          [pendingHeader, undefined], [pendingLine, undefined]]) {
          assert.deepEqual(await data(doc(observer, key.path)), expected);
        }
        await tick(arrival);
        await enableNetwork(db);
        await Promise.all(acks);
      } finally {
        await enableNetwork(db);
      }
      await check();
      assert.equal((await getDocFromCache(product)).metadata.hasPendingWrites, false);
      assert.equal(await data(pendingHeader), undefined);
      assert.equal(await data(pendingLine), undefined);
    }
    const renewed = env.authenticatedContext("buyer", {auth_time: cutoff / 1000 + 60}).firestore();
    await denied(setDoc(doc(renewed, root + "orders/fresh"), {...header, week: 1}));
    await denied(updateDoc(doc(renewed, product.path), {stock: increment(-1)}));
    await denied(setDoc(ref("orders/fresh"), {...header, week: 1}));
    await denied(updateDoc(product, {stock: increment(-1)}));
    await check();
  } finally {
    await env.cleanup();
  }
}

(async () => {
  for (const profile of ["phase1", "strict"]) {
    for (const simulated of [false, true]) {
      await exercise(profile, simulated);
      console.log("PASS", profile, simulated ? "boundary, partial and offline" : "request.time");
    }
  }
})().catch(error => { console.error(error); process.exitCode = 1; });
