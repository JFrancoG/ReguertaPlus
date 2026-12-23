"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const {Firestore, Timestamp} = require("@google-cloud/firestore");
const {project, start, snapshot, fingerprint} = require("./audit.cjs");
const {path, seal, reconcile} = require("./close.cjs");

// Run seed and verify in separate emulator processes with export and import.
const phase = process.env.W53_RESTORE_PHASE;
test("W53 restore distinguishes identical, edited and subsequently changed documents",
  {skip: !phase}, async () => {
    const id = "demo-w53-restore";
    assert.equal(process.env.GCLOUD_PROJECT, id);
    assert.match(process.env.FIRESTORE_EMULATOR_HOST, /^127\.0\.0\.1:\d+$/);
    assert.ok(["seed", "verify"].includes(phase));
    const local = new Firestore({projectId: id});
    const db = {projectId: project, collection: p => local.collection(p),
      runTransaction: (...args) => local.runTransaction(...args)};
    const read = () => snapshot(db, undefined, {includeClose: true});
    const key = fingerprint(new Map());
    const base = local.doc(path);
    const order = id => local.doc("develop/collections/orders/" + id);
    const line = id => local.doc("develop/collections/orderLines/" + id);
    const product = local.doc("develop/collections/products/p");
    const versions = local.doc("lab/versions");
    const times = data => [...data.orders.values(), ...data.lines.values()].map(d => d.version);
    try {
      if (phase === "seed") {
        await product.create({stock: 20});
        for (const id of ["same", "edited"]) {
          const header = {week: 53, userId: id};
          await order(id).create({...header, notes: {text: "private", flags: [1, 2]},
            updated: Timestamp.fromMillis(start - 1000)});
          await line(id).create({...header, orderId: id, quantity: 1, productId: "p", price: 4});
        }
        const data = await read();
        assert.equal(data.orders.get("same").notes, undefined);
        const saved = seal(data, key);
        assert.doesNotMatch(saved.payload, /private|edited/);
        await base.create(saved);
        await order("edited").update({"notes.text": "changed"});
        await line("edited").update({price: 5});
        await versions.create({values: times(await read())});
        return;
      }
      const saved = (await base.get()).data();
      const restored = await read();
      const previous = (await versions.get()).get("values");
      assert.equal(previous.length, 4);
      assert.ok(times(restored).every((time, i) => time !== previous[i]));
      const run = data => reconcile(saved, data, Math.max(Date.now(), start) + 3600000, key);
      const review = run(restored);
      const {ref} = require("./close.cjs");
      assert.deepEqual(review.changes.map(c => [c.ref, c.reasons[0]]),
        [[ref(53, "edited"), "headerUpdated"], [ref(53, "edited"), "lineUpdated"]]);
      assert.deepEqual(review.stock, []);
      await order("edited").update({"notes.text": "private"});
      await line("edited").update({price: 4});
      assert.deepEqual(run(await read()).changes, []);
      await order("same").update({updated: Timestamp.fromMillis(start)});
      await line("same").update({quantity: 3});
      const changed = run(await read());
      assert.deepEqual(changed.changes.map(c => [c.ref, c.reasons[0]]),
        [[ref(53, "same"), "headerUpdated"], [ref(53, "same"), "lineUpdated"]]);
      assert.equal(changed.stock[0].expected, 18);
      assert.equal(changed.stock[0].netUnits, 2);
      assert.equal((await product.get()).get("stock"), 20);
      assert.deepEqual((await base.get()).data(), saved);
    } finally {
      await local.terminate();
    }
  });
