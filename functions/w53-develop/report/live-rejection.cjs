"use strict";
const {Timestamp} = require("@google-cloud/firestore");
const {project,start,weekMs} = require("../audit.cjs");
const {path} = require("../close.cjs");
const until = start + weekMs;
const inCycle = ms => ms >= start && ms < until;

// Private, server-only verdict for the entire checkout, never a client flag.
// Only an unchanged receipt for the exact header can explain an empty draft.
function valid(receipt,header,now) {
  const r = receipt.data();
  if (!r || r.schema !== 1 || r.cycle !== "2027-W01" || r.scope !== "whole-order" ||
      r.outcome !== "sold-out" || r.line !== null || r.orderId !== header.id ||
      r.buyer !== header.get("userId") || !(r.headerVersion instanceof Timestamp) ||
      !header.updateTime.isEqual(r.headerVersion) ||
      !receipt.createTime.isEqual(receipt.updateTime)) return false;
  const time = receipt.createTime.toMillis();
  return inCycle(time) && time >= header.updateTime.toMillis() && time <= now &&
    (header.get("weekKey") ?? r.cycle) === r.cycle;
}

async function liveRejections(db,tx,data,now) {
  if (db.projectId !== project || db.reviewPath) throw Error("Develop only");
  if (now < start) return [];
  const linked = new Set([...data.lines.values()].map(l=>l.orderId));
  const buyers = new Map();
  const candidates = [];
  for (const [id,h] of data.orders) {
    if (h.week !== 1 || !inCycle(h.created) || typeof h.userId !== "string" || !h.userId.trim()) continue;
    buyers.set(h.userId,(buyers.get(h.userId) || 0)+1);
    if (!linked.has(id) && inCycle(h.updated) && data.users.has(h.userId) &&
        [h.year,h.isoYear].every(y=>y==null || y===2027 || y==="2027")) candidates.push(id);
  }
  const rejected = [];
  const refs = candidates.filter(id=>buyers.get(data.orders.get(id).userId)===1)
    .map(id=>db.doc(path+"/checkoutRejections/"+id));
  for (let i=0;i<refs.length;i+=100) {
    for (const receipt of await tx.getAll(...refs.slice(i,i+100))) {
      if (!receipt.exists) continue;
      const header = await tx.get(db.doc("develop/collections/orders/"+receipt.id));
      if (!header.exists || !valid(receipt,header,now)) continue;
      // The weekly snapshot omits malformed lines and lines in other weeks.
      const linkedRows = await tx.get(db.collection("develop/collections/orderLines")
        .where("orderId","==",receipt.id).select().limit(1));
      if (linkedRows.empty) rejected.push(receipt.id);
    }
  }
  return rejected.sort();
}
module.exports = {liveRejections};
