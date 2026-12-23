"use strict";
const assert = require("node:assert/strict");
const {setTimeout: wait} = require("node:timers/promises");
const {Firestore} = require("@google-cloud/firestore");
const {initializeApp} = require("firebase/app");
const {getFirestore,connectFirestoreEmulator,doc,setDoc,updateDoc,writeBatch,
  disableNetwork,enableNetwork,setLogLevel} = require("firebase/firestore");
const {activate,jan,ts} = require("./cycle.cjs");

const projectId = "demo-w53-lab";
assert.equal(process.env.GCLOUD_PROJECT,projectId);
assert.equal(process.env.FIRESTORE_EMULATOR_HOST,"127.0.0.1:52936");
const db = new Firestore({projectId});
const cycle = "2027-W01";
const root = "develop/collections/";
const productId = "newfarmapple";
const product = db.doc(root+"products/"+productId);
const balance = db.doc("balances/"+productId);
const lease = db.doc("w01Leases/"+productId);
const lines = db.collection(root+"orderLines");
const clock = db.doc("develop/labClock");
const start = jan(9);
const tick = now=>clock.set({now:ts(now)});
const buyers = ["buyerios","buyerandroid"];
setLogLevel("silent");
const clients = buyers.map(name=>{
  const c = getFirestore(initializeApp({projectId},name));
  connectFirestoreEmulator(c,"127.0.0.1",52936);
  return c;
});
const draft = n=>setDoc(doc(clients[n],root+"orders/cart"+n),{userId:buyers[n],week:1});
const line = n=>({week:1,orderId:"cart"+n,userId:buyers[n],productId,quantity:1,subtotal:2.5});
const send = (n,id,changes={})=>setDoc(doc(clients[n],lines.path+"/"+id),{...line(n),...changes});
const denied = promise=>assert.rejects(promise,{code:"permission-denied"});
async function until(label,read) {
  for (let i=0;i<240;i++) {
    if (await read()) return;
    await wait(150);
  }
  throw Error(label);
}
const status = (state,owner) => until(state,async()=>{
  const h = (await lease.get()).data();
  return h?.status===state && (owner===undefined || h.buyer===buyers[owner]);
});
async function reset() {
  const batch=db.batch();
  for(const name of ["orders","orderLines"]) {
    for(const d of (await db.collection(root+name).get()).docs) batch.delete(d.ref);
  }
  await batch.commit();
  await until("reset",async()=> (await product.get()).get("stock")===1 &&
    (await balance.get()).get("settled")===1 && (await lease.get()).get("status")==="idle");
}
async function run(){
  await product.create({userId:"newfarm",stock:1,price:2.5,available:true,w01Managed:true});
  await balance.create({cycle,opening:1,settled:1,replenished:0,corrections:0});
  await activate(db,9,true);
  await db.doc("develop/orderWindow").update({receiptsOnly:true,separateSupply:true});
  await draft(0);
  await status("held",0);
  await draft(1);
  await denied(updateDoc(doc(clients[0],lease.path),{buyer:buyers[1]}));
  await denied(send(0,"large",{quantity:2,subtotal:5}));
  await denied(send(1,"wrong",{orderId:"cart0"}));
  await tick(start+89999);
  await denied(send(1,"early"));
  await Promise.all([send(0,"online"),denied(send(1,"other"))]);
  await status("consumed");
  await tick(start+90000);
  await denied(send(1,"expired"));
  await until("settle",async()=> (await balance.get()).get("units")===1);
  assert.equal((await lines.get()).size,1);
  console.log("PASS online, consumed before expiry, no reassignment");
  await reset();
  await draft(0);
  await status("held",0);
  await draft(1);
  await Promise.all(clients.map(c=>disableNetwork(c)));
  const queued = Promise.all([denied(send(0,"late")),send(1,"next")]);
  await tick(start+180000);
  await status("held",1);
  assert.equal((await lines.get()).size,0);
  await Promise.all(clients.map(c=>enableNetwork(c)));
  await queued;
  await status("consumed");
  await until("stock",async()=> (await product.get()).get("stock")===0);
  assert.equal((await lines.get()).size,1);
  console.log("PASS offline, expiry at boundary, handoff, late rejection");
  await reset();
  await draft(0);
  await status("held",0);
  // Two distinct random IDs before the trigger can mark a lease consumed.
  const burst = writeBatch(clients[0]);
  for (const id of ["retry1","retry2"]) burst.set(doc(clients[0],lines.path+"/"+id),line(0));
  await burst.commit();
  assert.equal((await lines.get()).size,2);
  await status("review");
  console.log("LIMIT same-holder duplicate persisted, review required");
  await tick(jan(11));
  await status("closed");
  await denied(send(0,"closed"));
  console.log("PASS W01 close");
}
run().then(()=>process.exit(0),error=>{console.error(error);process.exit(1);});
