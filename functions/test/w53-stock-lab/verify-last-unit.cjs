"use strict";
const assert = require("node:assert/strict");
const {setTimeout: wait} = require("node:timers/promises");
const {Firestore} = require("@google-cloud/firestore");
const {initializeApp} = require("firebase/app");
const {connectFirestoreEmulator,getFirestore,doc,setDoc,deleteDoc,updateDoc,
  disableNetwork,enableNetwork,setLogLevel} = require("firebase/firestore");
const {activate,jan,ts} = require("./cycle.cjs");
const {reserve} = require("./last-unit.cjs");
const projectId = "demo-w53-lab";
assert.equal(process.env.GCLOUD_PROJECT,projectId);
assert.equal(process.env.FIRESTORE_EMULATOR_HOST,"127.0.0.1:52936");
const db = new Firestore({projectId});
const root = "develop/collections/";
const id = "newfarmapple";
const gate = db.doc("develop/orderWindow");
const product = db.doc(root+"products/"+id);
const balance = db.doc("balances/"+id);
const lines = db.collection(root+"orderLines");
const report = db.doc("reviews/2027-W01");
const buyers = ["buyerios","buyerandroid"];
setLogLevel("silent");
const clients = buyers.map(name=>{
  const c = getFirestore(initializeApp({projectId},name));
  connectFirestoreEmulator(c,"127.0.0.1",52936);
  return c;
});
const order = n=>"cart"+n;
const send = n=>reserve(db,buyers[n],order(n));
const denied = p=>assert.rejects(p,{code:"permission-denied"});
async function until(label,cond) {
  for (let i=0;i<180;i++) {
    if (await cond()) return;
    await wait(150);
  }
  throw Error(label);
}
async function race(offline,guarded) {
  if (offline) await Promise.all(clients.map(c=>disableNetwork(c)));
  const writes = clients.map((c,n)=>{
    const line = {userId:buyers[n],week:1,productId:id,orderId:order(n),quantity:1,subtotal:2.5};
    const write = setDoc(doc(c,lines.path+"/legacy"+n),line);
    return guarded ? denied(write) : write;
  });
  const result = Promise.all(writes);
  if (offline) {
    await wait(250);
    assert.equal((await lines.get()).size,0);
    await Promise.all(clients.map(c=>enableNetwork(c)));
  }
  await result;
  assert.equal((await lines.get()).size,guarded ? 0 : 2);
  if (!guarded) {
    await until("missing shortage",async()=> (await report.get()).get("issues")?.includes("shortage:"+id));
    const batch = db.batch();
    for (const d of (await lines.get()).docs) batch.delete(d.ref);
    await batch.commit();
    await until("fixture not reset",async()=> (await report.get()).get("lines")===0);
  }
  console.log("PASS legacy", {offline,guarded});
}
async function run() {
  await product.create({userId:"newfarm",stock:1,price:2.5,available:true,w01Managed:true});
  await balance.create({cycle:"2027-W01",opening:1,settled:1,replenished:0,corrections:0});
  await activate(db,9,true);
  await gate.update({receiptsOnly:true,separateSupply:true,reservationOnly:false});
  for (const [n,c] of clients.entries()) {
    await setDoc(doc(c,root+"orders/"+order(n)),{userId:buyers[n],week:1});
  }
  await race(false,false);
  await race(true,false);
  await gate.update({reservationOnly:true});
  await race(false,true);
  await race(true,true);
  await denied(updateDoc(doc(clients[0],product.path),{stock:2}));
  await denied(deleteDoc(doc(clients[0],root+"orders/cart0")));
  assert.equal(await reserve(db,buyers[1],order(0)),"review");
  // Deliberately stale catalog while the asynchronous reconciler is due.
  await product.update({stock:2});
  const outcomes = await Promise.all([send(0),send(1)]);
  assert.deepEqual([...outcomes].sort(),["accepted","sold-out"]);
  const winner = outcomes.indexOf("accepted");
  assert.equal(await send(winner),"replay");
  assert.equal(await send(1-winner),"sold-out");
  const saved = await lines.get();
  assert.equal(saved.size,1);
  assert.equal(saved.docs[0].get("userId"),buyers[winner]);
  await denied(deleteDoc(doc(clients[winner],saved.docs[0].ref.path)));
  await until("reservation not reconciled",async()=> (await report.get()).get("lines")===1);
  assert.equal((await product.get()).get("stock"),0);
  assert.equal((await balance.get()).get("units"),1);
  const moves = (await balance.collection("movements").get()).docs.flatMap(d=>d.get("movements"));
  assert.deepEqual(moves.map(m=>m.delta),[-1]);
  await db.doc("develop/labClock").set({now:ts(jan(11))});
  assert.equal(await send(1-winner),"closed");
  console.log("PASS one unit, one debit, one rejection, replay, close");
}
run().then(()=>process.exit(0),error=>{console.error(error);process.exit(1);});
