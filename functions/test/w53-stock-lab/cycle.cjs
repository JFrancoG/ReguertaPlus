"use strict";
const {Timestamp} = require("@google-cloud/firestore");
const assert = require("node:assert/strict");
const jan = day => Date.parse("2027-01-" + String(day).padStart(2, "0") + "T00:00:00+01:00");
const ts = Timestamp.fromMillis.bind(Timestamp);
async function activate(db, opening, allowStock = true) {
  assert.equal(process.env.FIRESTORE_EMULATOR_HOST, "127.0.0.1:52936");
  assert.equal(process.env.GCLOUD_PROJECT, "demo-w53-lab");
  assert.ok([7,9].includes(opening));
  const batch = db.batch();
  batch.set(db.doc("develop/plus-collections/deliveryCalendar/2027-W01"), {
    deliveryDate: ts(jan(opening-2)), ordersBlockedDate: ts(jan(opening-1)),
    ordersOpenAt: ts(jan(opening)), ordersCloseAt: ts(jan(11)-1000),
  });
  batch.set(db.doc("develop/orderWindow"), {
    writer: "collections", enabled: true, requireNewLogin: false, key: "2027-W01", week: 1,
    start: ts(jan(opening)), end: ts(jan(11)), archivedOrders: ["historic"], archivedLines: ["historic"], allowStock,
  });
  batch.set(db.doc("develop/labClock"), {now: ts(jan(opening))});
  await batch.commit();
}
module.exports = {activate, jan, ts};
