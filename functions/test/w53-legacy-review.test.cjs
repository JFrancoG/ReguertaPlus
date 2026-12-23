"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const {review} = require("../scripts/w53-legacy-review.cjs");

function replay(week, typeConsumer, choices, typeProducer = "") {
  const users = new Map([["member", {typeConsumer}], ["vendor", {typeProducer}]]);
  const products = new Map(choices.map((container, i) => [i, {container, userId: "vendor"}]));
  const orders = new Map([["o", {userId: "member"}]]);
  const lines = new Map(choices.map((_, i) => [i, {orderId: "o", userId: "member", productId: i, quantity: 1}]));
  return review(week, users, products, orders, lines);
}

for (const week of [53, 1, 2]) {
  test("legacy W" + week + " applies the original cohorts exactly once", () => {
    for (const consumer of ["par", "impar", "normal", "sin"]) {
      const expected = consumer === "normal" || consumer === (week === 1 ? "par" : "impar");
      assert.equal(replay(week, consumer, ["kg"]).missingChoice, Number(expected));
      for (const choice of ["Compromiso", "Renuncia"]) {
        const r = replay(week, consumer, [choice]);
        assert.equal(r.missingChoice + r.bothChoices + r.unresolved, 0);
      }
      assert.equal(replay(week, consumer, ["Compromiso", "Renuncia"]).bothChoices, 1);
    }
    assert.equal(replay(week, "sin", ["kg"], "par").wrongProducer, Number(week !== 1));
    assert.equal(replay(week, "sin", ["kg"], "impar").wrongProducer, Number(week === 1));
  });
}
test("incomplete records stay separate from missing commitments", () => {
  const orders = new Map([["empty", {}], ["unknown", {}]]);
  const lines = new Map([[1, {orderId: "unknown"}], [2, {orderId: "absent"}]]);
  const r = review(1, new Map(), new Map(), orders, lines);
  assert.deepEqual([r.empty, r.orphanLines, r.unresolved, r.missingChoice], [1, 1, 1, 0]);
  assert.throws(() => replay(3, "normal", ["kg"]));
});
