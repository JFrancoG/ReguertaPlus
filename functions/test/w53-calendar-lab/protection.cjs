"use strict";
const assert = require("node:assert/strict");
const {initializeTestEnvironment} = require("@firebase/rules-unit-testing");
const {doc, getDocFromServer, setDoc, updateDoc, deleteDoc, writeBatch, Timestamp, setLogLevel,
  disableNetwork, enableNetwork, onSnapshot} = require("firebase/firestore");
const {candidate} = require("./candidate.cjs");
const projectId = "demo-w53-calendar";
assert.equal(process.env.FIRESTORE_EMULATOR_HOST, "127.0.0.1:18453");
assert.equal(process.env.GCLOUD_PROJECT, projectId);
assert.ok(["TUE", "THU"].includes(process.env.REYES));
const opening = process.env.REYES === "TUE" ? 7 : 9;
const jan = (d) => Date.parse("2027-01-" + String(d).padStart(2, "0") + "T00:00:00+01:00");
const ts = (ms) => Timestamp.fromMillis(ms);
const ref = (db, key) => doc(db, "develop/" + key);
const denied = (op) => assert.rejects(op, (err) => err.code === "permission-denied");
const start = jan(opening);
const close = jan(11);
setLogLevel("silent");

async function offline(db, target, send, advance, allowed, deleting = false) {
  await disableNetwork(db);
  let stop, timer;
  try {
    let seenExisting = false;
    const pending = new Promise((resolve, reject) => {
      timer = setTimeout(() => reject(Error("Missing local mutation " + target.path)), 8000);
      stop = onSnapshot(target, {includeMetadataChanges: true}, (s) => {
        // Deleted snapshots may carry no pending flag. Require a cached document first.
        if (deleting && seenExisting && !s.exists() && s.metadata.fromCache) resolve();
        if (s.exists()) seenExisting = true;
        if (!deleting && s.metadata.hasPendingWrites) resolve();
      }, reject);
    });
    const ack = send();
    const result = allowed ? ack : denied(ack);
    await pending;
    await advance();
    await enableNetwork(db);
    await result;
  } finally {
    clearTimeout(timer);
    stop();
    await enableNetwork(db);
  }
}

async function test(profile, simulated) {
  const env = await initializeTestEnvironment({projectId, firestore: {
    host: "127.0.0.1", port: 18453, rules: candidate(profile, simulated),
  }});
  try {
    const db = env.authenticatedContext("buyer", {auth_time: jan(1)/1000}).firestore();
    const seller = env.authenticatedContext("seller").firestore();
    const prefix = profile + (simulated ? "-sim" : "-real");
    const put = (path, data) => env.withSecurityRulesDisabled(ctx => setDoc(ref(ctx.firestore(), path), data));
    const read = async (path) => {
      let result;
      await env.withSecurityRulesDisabled(async ctx => {
        result = (await getDocFromServer(ref(ctx.firestore(), path))).data();
      });
      return result;
    };
    const tick = (ms) => put("labClock", {now: ts(ms)});
    for (const id of ["buyer", "seller"]) {
      await put("plus-collections/authLinks/" + id, {memberId: id});
      await put("plus-collections/users/" + id, {
        authUid: id, roles: id === "seller" ? ["member", "producer"] : ["member"], isActive: true,
      });
    }
    await denied(setDoc(ref(db, "orderWindow"), {enabled: true}));
    await denied(setDoc(ref(db, "labClock"), {now: ts(start)}));
    await denied(updateDoc(ref(db, "plus-collections/deliveryCalendar/2027-W01"), {ordersOpenAt: ts(0)}));
    await denied(updateDoc(ref(db, "plus-collections/config/global"), {deliveryDayOfWeek: "TUE"}));
    await denied(updateDoc(ref(db, "collections/config/global"), {otherConfig: {deliveryDayOfWeek: "TUE"}}));
    for (const writer of ["collections", "plus-collections"]) {
      const plus = writer === "plus-collections";
      const other = plus ? "collections" : "plus-collections";
      const path = (key) => writer + "/" + key;
      const header = (id) => ref(db, path("orders/" + prefix + id));
      const line = (id) => ref(db, path((plus ? "orderlines/" : "orderLines/") + prefix + id));
      const gate = (extra = {}) => put("orderWindow", {writer, requireNewLogin: false, enabled: true, key: "2027-W01", week: 1,
        start: ts(start), end: ts(close), archivedOrders: [header("history").id],
        archivedLines: [line("history").id], producers: {seller: "seller"}, ...extra});
      const data = (when, week = 1) => ({week, userId: "buyer", ...(plus ? {
        weekKey: week === 53 ? "2026-W53" : "2027-W0" + week, createdAt: ts(when), updatedAt: ts(when),
      } : {})});
      const order = (when, week) => ({...data(when, week), ...(plus ? {consumerStatus: "confirmado",
        total: 4, totalsByVendor: {seller: 4}, confirmedAt: ts(when)} : {name: "Demo", surname: "Lab"})});
      const row = (id, when, week) => ({...data(when, week), orderId: header(id).id, productId: "p",
        quantity: 1, subtotal: 4, ...(plus ? {vendorId: "seller"} : {companyName: "Demo"})});
      const send = (id, when, week = 1, lineWeek = week) => {
        const batch = writeBatch(db);
        batch.set(header(id), order(when, week));
        batch.set(line(id), row(id, when, lineWeek));
        return batch.commit();
      };
      const absent = async (id) => {
        assert.equal(await read(header(id).path.slice(8)), undefined);
        assert.equal(await read(line(id).path.slice(8)), undefined);
      };
      await gate();
      await tick(start);
      if (!simulated) {
        // The private test clock must not affect the request.time version.
        // Avoid a date-sensitive assertion when the suite runs during W01 itself.
        if (Date.now() >= start && Date.now() < close) {
          await tick(close);
          await send("inside", start);
        } else {
          await denied(send("outside", start));
        }
        continue;
      }
      const stock = path("products/p");
      await put(stock, {stock: 10, userId: "seller", vendorId: "seller", name: "Demo", price: 4});
      const product = ref(db, stock);
      await put("orderWindow", {});
      await denied(send("missing", start));
      await gate({enabled: false});
      await denied(send("disabled", start));
      await gate({writer: other});
      await denied(send("other", start));
      await gate({start: ts(jan(opening === 7 ? 9 : 7))});
      await tick(jan(9));
      await denied(send("mismatch", jan(9)));
      const w53 = {week: 53, key: "2026-W53", start: ts(jan(1)), end: ts(jan(4))};
      await gate(w53);
      await tick(jan(4)-1);
      await send("old", jan(4)-1, 53);
      await offline(db, header("late53"), () => send("late53", jan(4)-1, 53), () => tick(jan(4)), false);
      await absent("late53");
      await denied(deleteDoc(line("old")));
      await denied(updateDoc(line("old"), {quantity: 2}));
      await denied(deleteDoc(header("old")));
      await gate();
      await tick(start-1);
      await denied(send("early", start));
      await updateDoc(ref(seller, stock), {price: 5});
      await denied(updateDoc(product, {price: 7}));
      assert.equal((await read(stock)).price, 5);
      await denied(setDoc(line("early"), row("early", start)));
      await denied(setDoc(header("early"), order(start)));
      await denied(updateDoc(product, {stock: 9}));
      await offline(db, header("blocked"), () => send("blocked", start-1), () => tick(start-1), false);
      await absent("blocked");
      await offline(db, header("same"), () => send("same", start-1), () => tick(start), !plus);
      if (plus) await absent("same");
      else assert.equal((await read(path("orders/" + header("same").id))).week, 1);
      await gate({requireNewLogin: true});
      await tick(start-1);
      await offline(db, header("expired"), () => send("expired", start-1), () => tick(start), false);
      await absent("expired");
      await denied(send("staleSession", start));
      const renewed = env.authenticatedContext("buyer", {auth_time: start/1000}).firestore();
      await setDoc(doc(renewed, header("renewed").path), order(start));
      // Even a fresh login cannot prove when an unstamped legacy payload was prepared.
      if (!plus) await setDoc(doc(renewed, header("replay").path), order(start-1));
      await gate();
      await send("current", start);
      if (plus) {
        const basket = writeBatch(db);
        basket.set(header("basket"), {...order(start), total: 80, totalsByVendor: {seller: 80}});
        for (let i = 0; i < 20; i++) {
          basket.set(line("item" + i), {...row("basket", start), productId: "item" + i});
        }
        await basket.commit();
        assert.equal((await read(line("item19").path.slice(8))).orderId, header("basket").id);
      }
      await getDocFromServer(header("current"));
      await getDocFromServer(product);
      await offline(db, product, () => updateDoc(product, {stock: 9}), () => tick(start+1), false);
      await denied(send("mixed", start, 1, 53));
      await absent("mixed");
      await updateDoc(header("current"), plus ? {total: 5} : {name: "Updated"});
      await denied(updateDoc(header("current"), {week: 53}));
      if (plus) {
        await denied(updateDoc(header("current"), {weekKey: "2026-W01"}));
        await denied(setDoc(header("future"), order(close)));
        await denied(setDoc(header("backdated"), order(start-1)));
      }
      await denied(setDoc(line("orphan"), row("missing", start)));
      await denied(setDoc(line("wrong"), row("old", start)));
      await denied(updateDoc(header("old"), order(start)));
      await denied(updateDoc(line("old"), row("current", start)));
      await denied(deleteDoc(header("old")));
      await denied(deleteDoc(line("old")));
      await denied(updateDoc(product, {stock: 9}));
      if (!plus) {
        await put(path("orders/" + header("history").id), order(start));
        await denied(deleteDoc(header("history")));
        await denied(setDoc(line("new"), row("history", start)));
        await setDoc(header("split"), order(start));
        await tick(close);
        await denied(setDoc(line("split"), row("split", start)));
        assert.ok(await read(path("orders/" + header("split").id)));
        await tick(start);
      }
      await offline(db, header("ok"), () => send("ok", start), () => tick(start+1), true);
      await updateDoc(line("ok"), {quantity: 2, subtotal: 8});
      await deleteDoc(line("ok"));
      await deleteDoc(header("ok"));
      await send("cancel", start);
      await getDocFromServer(line("cancel"));
      await tick(close-1);
      await offline(db, line("cancel"), () => deleteDoc(line("cancel")), () => tick(close), false, true);
      assert.equal((await read(line("cancel").path.slice(8))).quantity, 1);
      await tick(close-1);
      await send("last", close-1);
      await getDocFromServer(line("last"));
      await offline(db, line("last"), () => updateDoc(line("last"), {quantity: 3}), () => tick(close), false);
      await denied(updateDoc(header("current"), plus ? {total: 9} : {name: "late"}));
      assert.ok((await getDocFromServer(header("current"))).exists());
      await denied(deleteDoc(line("current")));
      await denied(deleteDoc(header("current")));
      assert.equal((await read(line("last").path.slice(8))).quantity, 1);
      if (plus) {
        await updateDoc(ref(seller, path("orders/" + header("current").id)), {
          producerStatus: "read", producerStatusesByVendor: {seller: "read"},
          producerStatusUpdatedBy: "seller", updatedAt: ts(close),
        });
      }
      await gate({key: "2027-W02", week: 2, start: ts(jan(15)), end: ts(jan(18))});
      await tick(jan(15)-1);
      await denied(send("early2", jan(15), 2));
      await offline(db, header("late1"), () => send("late1", close-1), () => tick(jan(15)), false);
      await absent("late1");
      await send("next", jan(15), 2);
      await denied(deleteDoc(line("current")));
      await denied(updateDoc(header("current"), order(jan(15), 2)));
      await denied(updateDoc(line("current"), row("next", jan(15), 2)));
      await tick(jan(18));
      await denied(send("late2", jan(18), 2));
      assert.equal((await read(stock)).stock, 10);
      console.log("PASS", profile, writer, process.env.REYES, "W53/W01/W02 online + offline");
    }
  } finally {
    await env.cleanup();
  }
}

(async () => {
  for (const profile of ["strict", "phase1"]) {
    await test(profile, false);
    await test(profile, true);
  }
})().then(() => process.exit(0), err => {console.error(err); process.exit(1);});
