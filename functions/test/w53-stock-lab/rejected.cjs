"use strict";
const {soldOut} = require("./rejection.cjs");

// Only the W01 single-product lab can attest to a rejected checkout.
// Never infer a rejection from zero stock, lack of lines or a client field.
async function rejected(db, tx, w, headers) {
  if (w.key !== "2027-W01" || w.reservationOnly !== true || w.receiptsOnly !== true) return [];
  const {Timestamp} = require("@google-cloud/firestore");
  const rejected = [];
  for (const h of headers) {
    const buyer = h.get("userId");
    if (!["buyerios","buyerandroid"].includes(buyer) ||
        !/^[a-zA-Z0-9_-]{1,100}$/.test(h.id) ||
        headers.some(other=>other.id !== h.id && other.get("userId") === buyer) ||
        (h.get("year") ?? 2027) !== 2027 || (h.get("isoYear") ?? 2027) !== 2027 ||
        (h.get("weekKey") ?? w.key) !== w.key) continue;
    const [request, result] = await tx.getAll(db.doc("w01Requests/"+h.id),db.doc("w01Results/"+h.id));
    const header = {id:h.id,updateTime:h.updateTime,get:key=>
      key === "week" ? w.week ?? 1 : key === "weekKey" ? w.key : h.get(key)};
    if (!soldOut(header,request,result,Timestamp)) continue;
    // Include malformed or cross-week lines that the regular week query misses.
    const linked = await tx.get(db.collection("develop/collections/orderLines")
      .where("orderId","==",h.id).limit(1));
    if (linked.empty) rejected.push(h.id);
  }
  return rejected.sort();
}
module.exports = {rejected};
