"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const {patchFor} = require("./fig-preview.cjs");
const src = {orderId: "order", userId: "buyer", week: 33, productId: "fig", quantity: 2,
  companyName: "Yemaya", subtotal: 8};
const old = {...src, weekKey: "2026-W33", vendorId: "vendor", productId: "kaki", quantity: 1,
  productName: "Kaki persimon", priceAtOrder: 5, pricingModeAtOrder: "weight",
  unitQty: 1, unitName: "kilo", unitPlural: "kilos", unitAbbreviation: "kg"};
const correct = {...old, productId: "fig", quantity: 2, priceAtOrder: 4, productName: "Higos",
  unitName: "kilo aprox.", unitPlural: "kilos aprox.", unitAbbreviation: "kg aprox."};
const patch = (a, b, projected = correct) => patchFor(a, b, projected, "fig", "kaki");

test("preview changes exactly seven fields and never touches money, header or source", () => {
  const change = patch(Object.freeze(src), Object.freeze(old));
  assert.equal(Object.keys(change).length, 7);
  assert.deepEqual({...old, ...change}, correct);
  for (const key of ["subtotal", "orderId", "vendorId", "userId", "weekKey", "week"]) {
    assert.ok(!Object.hasOwn(change, key));
  }
});

test("reject W23, altered references, amount drift, legitimate kaki and a second application", () => {
  for (const change of [{productName: "Spaghetti", weekKey: "2026-W23", week: 23},
    {userId: "other"}, {orderId: "other"}, {vendorId: "other"}, {weekKey: "2025-W33"},
    {productId: "other"}, {quantity: 2}, {unitQty: 2}, {subtotal: 7.99}, {priceAtOrder: 4}, correct]) {
    assert.throws(() => patch(src, {...old, ...change}));
  }
  assert.throws(() => patch({...src, productId: "kaki"}, old));
  assert.throws(() => patch(src, old, {...correct, subtotal: 9}));
  assert.throws(() => patch({...src, week: 23}, {...old, week: 23, weekKey: "2026-W23"}));
});
