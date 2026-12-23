"use strict";
const assert = require("node:assert/strict");
const {Firestore} = require("@google-cloud/firestore");

// Replay a week against the pre-swap assignments. Unversioned history cannot
// establish which orders were actually made in a given ISO year.
function review(week, users, products, orders, lines) {
  assert.ok([53, 1, 2].includes(week));
  const due = week === 1 ? "par" : "impar";
  const result = {week, headers: orders.size, lines: lines.size, orphanLines: 0,
    unresolved: 0, empty: 0, missingChoice: 0, bothChoices: 0, wrongProducer: 0};
  const grouped = new Map();
  for (const line of lines.values()) {
    if (!orders.has(line.orderId)) result.orphanLines++;
    else {
      if (!grouped.has(line.orderId)) grouped.set(line.orderId, []);
      grouped.get(line.orderId).push(line);
    }
  }
  for (const [id, order] of orders) {
    const rows = grouped.get(id) || [];
    if (!rows.length) {
      result.empty++;
      continue;
    }
    const consumer = users.get(order.userId)?.typeConsumer;
    const items = rows.map((r) => products.get(r.productId));
    if (!["par", "impar", "normal", "sin"].includes(consumer) ||
        rows.some((r) => r.userId !== order.userId || !Number.isInteger(r.quantity) || r.quantity <= 0) ||
        items.some((p) => !p?.container || !users.has(p.userId))) {
      result.unresolved++;
      continue;
    }
    const basket = items.some((p) => p.container === "Compromiso");
    const waiver = items.some((p) => p.container === "Renuncia");
    if (basket && waiver) result.bothChoices++;
    if ((consumer === due || consumer === "normal") && !basket && !waiver) result.missingChoice++;
    if (items.some((p) => users.get(p.userId).typeProducer ===
      (due === "par" ? "impar" : "par"))) result.wrongProducer++;
  }
  return result;
}

async function main() {
  assert.deepEqual(process.argv.slice(2), ["--read-develop"]);
  assert.ok(!process.env.FIRESTORE_EMULATOR_HOST);
  const db = new Firestore({projectId: "reguerta-9f27f"});
  try {
    const result = await db.runTransaction(async (tx) => {
      async function scan(collection, fields, week) {
        let q = db.collection("develop/collections/" + collection);
        if (week) q = q.where("week", "==", week);
        const snapshot = await tx.get(q.select(...fields).limit(2001));
        assert.ok(snapshot.size <= 2000);
        return new Map(snapshot.docs.map((d) => [d.id, d.data()]));
      }
      const users = await scan("users", ["typeConsumer", "typeProducer"]);
      const products = await scan("products", ["container", "userId"]);
      const weeks = [];
      for (const week of [53, 1, 2]) {
        const orders = await scan("orders", ["userId", "year", "isoYear"], week);
        const lines = await scan("orderLines", ["userId", "productId", "quantity", "orderId"], week);
        weeks.push({...review(week, users, products, orders, lines),
          headersWithoutYear: [...orders.values()].filter((o) => !o.year && !o.isoYear).length});
      }
      return weeks;
    }, {readOnly: true});
    console.log(JSON.stringify({simulationOnly: true, weeks: result}));
  } finally {
    await db.terminate();
  }
}
if (require.main === module) main().catch(() => {
  console.error("Develop review stopped. Check input limits, permissions and environment.");
  process.exitCode = 1;
});
module.exports = {review};
