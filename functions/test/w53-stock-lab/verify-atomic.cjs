"use strict";
const assert = require("node:assert/strict");
const {setTimeout: wait} = require("node:timers/promises");
const {Firestore} = require("@google-cloud/firestore");
const {initializeApp} = require("firebase/app");
const {connectFirestoreEmulator,getFirestore,doc,setDoc,deleteDoc,updateDoc,
  disableNetwork,enableNetwork,setLogLevel} = require("firebase/firestore");
const {activate,jan,ts} = require("./cycle.cjs");
const {fulfill} = require("./last-unit.cjs");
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
const denied = p=>assert.rejects(p,{code:"permission-denied"});
async function until(label,cond) {
  for (let i=0;i<180;i++) {
    if (await cond()) return;
    await wait(150);
  }
  throw Error(label);
}
const requests = db.collection("w01Requests");
const results = db.collection("w01Results");
async function race(offline) {
  const keys = buyers.map((_,n)=>order(n)+(offline?"queued":"online"));
  const payload = n=>({buyer:buyers[n],product:id,units:1});
  const send = n=>setDoc(doc(clients[n],requests.path+"/"+keys[n]),payload(n));
  for (const [n,c] of clients.entries()) {
    await setDoc(doc(c,root+"orders/"+keys[n]),{userId:buyers[n],week:1});
    await denied(setDoc(doc(c,requests.path+"/"+keys[n]),payload(1-n)));
    await denied(setDoc(doc(c,requests.path+"/"+keys[n]),{...payload(n),units:2}));
    await denied(setDoc(doc(c,results.path+"/"+keys[n]),{outcome:"accepted"}));
    await denied(setDoc(doc(c,lines.path+"/legacy"+n),{userId:buyers[n],orderId:keys[n],
      week:1,productId:id,quantity:1,subtotal:2.5}));
  }
  if (offline) await Promise.all(clients.map(c=>disableNetwork(c)));
  else await product.update({stock:2});
  const writes = Promise.all([send(0),send(1),send(0),send(1)]);
  if (offline) {
    await wait(300);
    for (const k of keys) {
      assert.equal((await requests.doc(k).get()).exists,false);
      assert.equal((await results.doc(k).get()).exists,false);
    }
    assert.equal((await lines.get()).size,0);
    await Promise.all(clients.map(c=>enableNetwork(c)));
  }
  await writes;
  await until("receipts",async()=> (await Promise.all(keys.map(k=>results.doc(k).get()))).every(d=>d.exists));
  const before = await Promise.all(keys.map(k=>results.doc(k).get()));
  assert.deepEqual(before.map(d=>d.get("outcome")).sort(),["accepted","sold-out"]);
  const winner = before.findIndex(d=>d.get("outcome")==="accepted");
  await Promise.all([send(0),send(1),...keys.map(k=>fulfill(db,k))]);
  for (const [n,k] of keys.entries()) {
    const current = await results.doc(k).get();
    assert(current.updateTime.isEqual(before[n].updateTime));
    assert.equal(current.get("buyer"),buyers[n]);
    const evidence = await db.doc("develop/w53Audit2026/checkoutRejections/"+k).get();
    assert.equal(evidence.exists,n!==winner);
    if (evidence.exists) {
      assert(evidence.createTime.isEqual(current.createTime));
      assert(evidence.updateTime.isEqual(current.createTime));
      assert.equal(evidence.get("buyer"),buyers[n]);
      assert.equal(evidence.get("outcome"),"sold-out");
      assert(evidence.get("headerVersion").isEqual(current.get("headerVersion")));
    }
    assert.equal(current.get("line"),winner===n?"reserved-"+k:null);
    await denied(deleteDoc(doc(clients[n],requests.path+"/"+k)));
  }
  const saved = await lines.get();
  assert.equal(saved.size,1);
  assert.equal(saved.docs[0].id,before[winner].get("line"));
  assert.equal(saved.docs[0].get("userId"),buyers[winner]);
  assert(saved.docs[0].createTime.isEqual(before[winner].createTime));
  assert.equal((await product.get()).get("stock"),0);
  assert.equal((await balance.get()).get("units"),1);
  await until("report",async()=> (await report.get()).get("lines")===1);
  console.log("PASS",offline?"reconnect":"online","double submit, receipt replay, one committed line");
  return keys[1-winner];
}
async function run() {
  await product.create({userId:"newfarm",stock:1,price:2.5,available:true,w01Managed:true});
  await balance.create({cycle:"2027-W01",opening:1,settled:1,replenished:0,corrections:0});
  await activate(db,9,false);
  await gate.update({receiptsOnly:true,separateSupply:true,reservationOnly:true});
  await denied(updateDoc(doc(clients[0],product.path),{stock:0}));
  await race(false);
  const batch = db.batch();
  for (const col of [lines,db.collection(root+"orders")]) {
    for (const d of (await col.get()).docs) batch.delete(d.ref);
  }
  await batch.commit();
  await until("reset",async()=> (await report.get()).get("lines")===0 && (await product.get()).get("stock")===1);
  const rejected = await race(true);
  const portal = require("./verify-rejected.cjs");
  await portal.prepare(db);
  await until("pending draft",async()=> {
    const s = (await report.get()).data();
    return s?.rejected?.includes(rejected) && s.issues.includes("pending:unconfirmed");
  });
  await portal.check(db,rejected,false);
  const moves = (await balance.collection("movements").get()).docs.flatMap(d=>d.get("movements"));
  assert.deepEqual(moves.map(m=>m.delta),[-1,1,-1]);
  await db.doc("develop/labClock").set({now:ts(jan(11))});
  await denied(setDoc(doc(clients[0],"w01Requests/cart0queued"),{buyer:buyers[0],product:id,units:1}));
  await until("closed draft",async()=> (await report.get()).get("closed"));
  await portal.check(db,rejected,true);
  console.log("PASS closed window, movement history");
}
run().then(()=>process.exit(0),error=>{console.error(error);process.exit(1);});
