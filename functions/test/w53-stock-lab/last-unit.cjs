"use strict";
const {inspect} = require("./inspection.cjs");
const {plan} = require("./ledger-plan.cjs");
const {jan} = require("./cycle.cjs");

// Emulator-only single-line checkout. The caller supplies a trusted fixture
// identity. Never expose this helper as a client endpoint.
function checkLab(db, orderId) {
  if (process.env.GCLOUD_PROJECT !== "demo-w53-lab" || db.projectId !== "demo-w53-lab" ||
      process.env.FIRESTORE_EMULATOR_HOST !== "127.0.0.1:52936") throw Error("Isolated emulator only");
  if (typeof orderId !== "string" ||
      !/^[a-zA-Z0-9_-]{1,100}$/.test(orderId)) throw Error("Invalid fixture");
}

async function reserve(db, buyer, orderId) {
  checkLab(db, orderId);
  if (!["buyerios","buyerandroid"].includes(buyer)) throw Error("Invalid fixture");
  return db.runTransaction(tx=>decide(db,tx,buyer,orderId));
}

async function decide(db,tx,buyer,orderId) {
  const cycle = "2027-W01";
  const productId = "newfarmapple";
  const root = "develop/collections/";
  const snapshot = await inspect(db, tx, {validateOnly:true});
  const w = snapshot?.w;
  const calendar = await tx.get(db.doc("develop/plus-collections/deliveryCalendar/" + cycle));
  if (w?.key !== cycle || w.enabled !== true || w.reservationOnly !== true ||
      w.receiptsOnly !== true || !w.separateSupply || w.legacyEdits ||
      w.start.toMillis() !== jan(9) || w.end.toMillis() !== jan(11) ||
      snapshot.summary.closed || snapshot.report.get("closed") === true ||
      calendar.get("ordersOpenAt").toMillis() !== jan(9) ||
      calendar.get("ordersCloseAt").toMillis() !== jan(11)-1000 ||
      calendar.get("deliveryDate").toMillis() !== jan(7) ||
      calendar.get("ordersBlockedDate").toMillis() !== jan(8)) return "closed";
  const {items,rows,states,headers,summary} = snapshot;
  const header = headers.find(d=>d.id === orderId);
  const item = items.get(productId);
  const state = states.docs.find(d=>d.id === productId);
  if (!header || header.get("userId") !== buyer || item?.status !== "ok" ||
      state?.get("cycle") !== cycle || item.doc.get("price") !== 2.5 ||
      item.doc.get("available") !== true || summary.issues.some(i=>!i.startsWith("pending:"))) return "review";
  if ((header.get("weekKey") ?? cycle) !== cycle ||
      ![header.get("year"),header.get("isoYear")].every(y=>y==null || y===2027 || y==="2027")) return "review";
  const ref = db.doc(root + "orderLines/reserved-" + orderId);
  const existing = await tx.get(ref);
  if (existing.exists) {
    return existing.get("userId") === buyer && existing.get("productId") === productId &&
      existing.get("quantity") === 1 && existing.get("orderId") === orderId &&
      existing.get("weekKey") === cycle ? "replay" : "review";
  }
  if (rows.some(d=>d.get("orderId") === orderId) || w.archivedLines.includes(ref.id)) return "review";
  const linked = await tx.get(db.collection(root + "orderLines").where("orderId","==",orderId).limit(1));
  if (!linked.empty) return "review";
  const line = {companyName:"newfarm", userId:buyer, orderId, productId, week:1, weekKey:cycle, quantity:1, subtotal:2.5};
  const receipts = await tx.get(db.collection("w01Restocks"));
  // Recompute capacity from actual obligations and immutable receipts,
  // including lines not processed by the asynchronous worker yet.
  const candidate = {get:key=>line[key], data:()=>line};
  const {result,entry,error} = plan(state,item,[...rows,candidate],receipts.docs);
  if (error === "shortage") return "sold-out";
  if (error || !entry) return "review";
  tx.create(ref,line);
  tx.update(item.doc.ref,{stock:result.settled});
  tx.update(state.ref,result);
  tx.create(state.ref.collection("movements").doc(String(entry.version)),entry);
  return "accepted";
}

// One immutable command and receipt per W01 header. Only synthetic buyers.
async function fulfill(db, orderId) {
  checkLab(db,orderId);
  return processCommand(db,orderId);
}

// The second entry point is restricted to private, per-run trial documents.
// It never routes a shared project to the legacy orders or stock collections.
async function fulfillTrial(store,run,orderId) {
  if (!/^trial-[a-f0-9]{32}$/.test(run) || !["ios","android"].includes(orderId) ||
      !(store.projectId==="reguerta-9f27f" ||
        (store.projectId==="demo-w53-review" && process.env.FIRESTORE_EMULATOR_HOST==="127.0.0.1:53276"))) {
    throw Error("Invalid trial scope");
  }
  const trial=store.doc("develop/w53Audit2026/checkoutTrials/"+run);
  const scope={doc:key=>store.doc(trial.path+"/"+key),collection:key=>store.collection(trial.path+"/"+key),
    runTransaction:fn=>store.runTransaction(async tx=>{
      if ((await tx.get(trial)).get("run")!==run) throw Error("Inactive trial");
      return fn(tx);
    })};
  return processCommand(scope,orderId);
}
async function processCommand(db,orderId) {
  return db.runTransaction(async tx=>{
    const command = await tx.get(db.doc("w01Requests/"+orderId));
    const receipt = await tx.get(db.doc("w01Results/"+orderId));
    if (receipt.exists || !command.exists) return;
    const {buyer,product,units} = command.data();
    if (!["buyerios","buyerandroid"].includes(buyer) || product !== "newfarmapple" ||
        units !== 1 || Object.keys(command.data()).length !== 3) throw Error("Invalid request");
    const header = await tx.get(db.doc("develop/collections/orders/"+orderId));
    const rejection=db.doc("develop/w53Audit2026/checkoutRejections/"+orderId);
    if ((await tx.get(rejection)).exists) throw Error("Unpaired W01 verdict");
    const decision = await decide(db,tx,buyer,orderId);
    if (decision==="sold-out") {
      require("./checkout-rejection.cjs").recordShortage(tx,rejection,header,buyer);
    }
    const outcome = decision === "replay" ? "accepted" : decision;
    tx.create(receipt.ref,{buyer,outcome,orderId,cycle:"2027-W01",
      headerVersion:header.updateTime ?? null,commandCreated:command.createTime,line:outcome === "accepted" ? "reserved-"+orderId : null,
      at:require("@google-cloud/firestore").FieldValue.serverTimestamp()});
  });
}
module.exports = {reserve,fulfill,fulfillTrial};
