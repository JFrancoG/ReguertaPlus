"use strict";
const resolve = id => id === "half" ? "kg" : undefined;
function sample() {
  const data = {users: new Map(), products: new Map([["kg", {stock: 8, unity: "kilo", quantityWeight: 1}]]),
    orders: new Map(), lines: new Map()};
  const plus = {products: new Map([["kg", {unitQty: 1, unitAbbreviation: "kg", pricingMode: "weight", vendorId: "v"}],
    ["half", {unitQty: 500, unitAbbreviation: "g", pricingMode: "weight", vendorId: "v"}]]), orders: new Map(), lines: new Map()};
  for (let i = 0; i < 36; i++) {
    const week = i < 3 ? 1 : 2;
    const t = Date.parse(week === 1 ? "2026-01-03T12:00Z" : "2026-01-10T12:00Z");
    const userId = "buyer", orderId = "o" + (i < 20 ? i : i - 17), id = "l" + i;
    const order = {week, userId, created: t, updated: t};
    const target = {week, userId, weekKey: "2026-W0" + week};
    const productId = [0, 3, 4, 5].includes(i) ? "half" : "old" + (i % 12);
    data.orders.set(orderId, order);
    data.lines.set(id, {...order, productId, orderId, quantity: 1});
    plus.orders.set(orderId, target);
    if (!resolve(productId)) plus.products.set(productId, {});
    plus.lines.set(id, {...target, orderId, productId: resolve(productId) || productId,
      quantity: resolve(productId) ? 0.5 : 1});
  }
  return {data, plus};
}
module.exports = {sample};
