const test = require("node:test");
const assert = require("node:assert/strict");
const {preview} = require("../scripts/w53-develop-preview.cjs");

function fixture() {
  const legacy = new Map(), plus = new Map();
  for (let i = 0; i < 10; i++) {
    const manager = i === 6 || i === 7;
    const producer = i >= 8;
    const parity = i < 3 || i === 8 ? "par" : "impar";
    legacy.set(i, {typeConsumer: producer ? "sin" : parity,
      typeProducer: producer ? parity : manager ? "compras" : "", isProducer: manager || producer});
    plus.set(i, {displayName: "Example", isActive: true, isCommonPurchaseManager: manager,
      roles: manager || producer ? ["member", "producer"] : ["member"],
      ecoCommitment: producer ? {mode: "weekly", parity: ""} : {mode: "biweekly", parity},
      producerParity: producer ? (i === 8 ? "even" : "odd") : null});
  }
  return [legacy, plus, new Map()];
}

test("Develop preserves groups and both input trees across the ISO rollover", () => {
  const input = fixture();
  const before = structuredClone(input);
  const result = preview(...input);
  assert.deepEqual(input, before);
  assert.equal(result.affected, 10);
  assert.equal(result.managers, 2);
  assert.equal(result.affectedWithDirectory, 0);
  assert.deepEqual(result.weeklyCounts.map((w) => w.consumers), [3, 5, 3, 5, 3]);
  assert.ok(result.weeklyCounts.every((w) => w.producers === 1));
});

test("reject mismatched producer, inactive partner, role loss and unexpected encoding", () => {
  for (const change of [
    (b) => { b.get(8).producerParity = "odd"; },
    (b) => { b.get(0).isActive = false; },
    (b) => { b.get(6).isCommonPurchaseManager = false; },
    (b) => { b.get(2).ecoCommitment.parity = "odd"; },
  ]) {
    const input = fixture();
    change(input[1]);
    assert.throws(() => preview(...input));
  }
});
