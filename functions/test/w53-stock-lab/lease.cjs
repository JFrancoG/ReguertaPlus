"use strict";
// Single-SKU emulator experiment. A draft is only a proxy for intent.
// The legacy clients send no product reference until they write the line.
const {onDocumentWritten} = require("firebase-functions/v2/firestore");
const {Firestore, Timestamp} = require("@google-cloud/firestore");
const {isDeepStrictEqual} = require("node:util");
const {inspect} = require("./inspection.cjs");
const {plan} = require("./ledger-plan.cjs");
const root = "develop/collections/";
const cycle = "2027-W01";
const product = "newfarmapple";
const ttl = 90000;
let db;

async function refresh() {
  if (process.env.GCLOUD_PROJECT !== "demo-w53-lab" ||
      process.env.FIRESTORE_EMULATOR_HOST !== "127.0.0.1:52936") throw Error("Isolated emulator only");
  db ??= new Firestore({projectId:"demo-w53-lab"});
  await db.runTransaction(async tx => {
    const ref = db.doc("w01Leases/" + product);
    const previous = (await tx.get(ref)).data();
    const snapshot = await inspect(db,tx,{validateOnly:true});
    const save = data => {
      if (!isDeepStrictEqual(previous,data)) tx.set(ref,data);
    };
    if (snapshot?.w.key !== cycle || !snapshot.w.enabled || !snapshot.w.receiptsOnly ||
        snapshot.summary.closed || snapshot.report.get("closed")) return save({cycle,status:"closed"});
    const {now,headers,rows,states,items,summary,w} = snapshot;
    const state = states.docs.find(d=>d.id === product);
    const item = items.get(product);
    const receipts = await tx.get(db.collection("w01Restocks"));
    if (!item || item.status !== "ok" || state?.get("cycle") !== cycle ||
        summary.issues.some(i=>!i.startsWith("pending:"))) return save({cycle,status:"review"});
    const {result,error} = plan(state,item,rows,receipts.docs);
    if (error) return save({cycle,status:"review"});
    // An accepted line has priority over expiry, even before ledger settlement.
    if (result.settled === 0) return save({cycle,status:"consumed",orderId:result.reservations[0]?.id || ""});
    if (result.settled !== 1) return save({cycle,status:"review"});
    const expired = previous?.expired || [];
    const queue = headers.filter(h=>["buyerios","buyerandroid"].includes(h.get("userId")))
      .sort((a,b)=>a.createTime.seconds-b.createTime.seconds ||
        a.createTime.nanoseconds-b.createTime.nanoseconds || a.id.localeCompare(b.id));
    if (previous?.status === "held") {
      if (previous.until.toMillis() > now && queue.some(h=>h.id === previous.orderId)) return;
      if (!expired.includes(previous.orderId)) expired.push(previous.orderId);
    }
    const next = queue.find(h=>!expired.includes(h.id));
    if (!next) return save({cycle,status:"idle",expired});
    save({cycle,status:"held",orderId:next.id,buyer:next.get("userId"),expired,
      until:Timestamp.fromMillis(Math.min(now+ttl,w.end.toMillis()))});
  });
}
module.exports = {...require("./ledger.cjs"),
  leaseOrders:onDocumentWritten(root+"orders/{id}",refresh),
  leaseLines:onDocumentWritten(root+"orderLines/{id}",refresh),
  leaseClock:onDocumentWritten("develop/labClock",refresh),
  leaseRestocks:onDocumentWritten("w01Restocks/{id}",refresh)};
