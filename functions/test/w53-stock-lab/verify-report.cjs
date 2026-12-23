"use strict";
const assert = require("node:assert/strict");
const fs = require("node:fs");
const {setTimeout: wait} = require("node:timers/promises");
const {Firestore} = require("@google-cloud/firestore");
const {activate, jan, ts} = require("./cycle.cjs");
const {report} = require("./report.cjs");
const {render} = require("./render-report.cjs");
const projectId = "demo-w53-lab";
assert.equal(process.env.GCLOUD_PROJECT,projectId);
assert.equal(process.env.FIRESTORE_EMULATOR_HOST,"127.0.0.1:52936");
const db = new Firestore({projectId});
const root = "develop/collections/";
const actor = {uid:"admin-lab", disabled:false, emailVerified:true};
const grants = new Set([actor.uid,"member-lab"]);
const load = () => report(db, actor, grants);
const versions = async () => {
  const versions = {};
  for (const col of [root+"orders",root+"orderLines",root+"products","balances","reviews","develop"]) {
    for (const d of (await db.collection(col).get()).docs) versions[d.ref.path] = JSON.stringify([d.updateTime.seconds,d.updateTime.nanoseconds,d.data()]);
  }
  return versions;
};
async function ready() {
  for (let i=0;i<100;i++) {
    try {return await load();} catch (e) {
      if(e.message !== "Conciliación pendiente") throw e;
      await wait(300);
    }
  }
  throw Error("No se recibió la conciliación");
}

async function run(){
  const batch = db.batch();
  function create(key, value) {batch.create(db.doc(key),value);}
  for(const uid of grants){
    create("develop/plus-collections/authLinks/"+uid,{memberId:uid});
    create("develop/plus-collections/users/"+uid,{authUid:uid,isActive:true,
      roles:uid===actor.uid?["member","admin"]:["member"]});
  }
  const header = (id,name) => create(root+"orders/"+id,{week:1,name,userId:id});
  header("P-101","Socio 01");
  header("P-102","Socio 02");
  header("P-103","Socio 03");
  header("historic","EXCLUIDO");
  const product = (id,name,companyName,opening,stock,replenished=0) => {
    create(root+"products/"+id,{name,companyName,stock});
    create("balances/"+id,{cycle:"2027-W01",opening,settled:opening,corrections:0,replenished});
  };
  product("T-11","Tomate de ensalada","Huerta Norte",10,6,2);
  product("C-12","Calabacín","La Ribera",3,3);
  product("H-13","Huevos camperos","El Prado",12,12);
  product("M-14","Manzanas","La Vega",8,8);
  const line = (id,orderId,productId,quantity) => create(root+"orderLines/"+id,{orderId,userId:orderId,week:1,productId,quantity});
  line("L-01","P-102","T-11",3);
  line("L-02","P-103","C-12",5);
  line("L-03","P-102","H-13",1);
  line("L-04","P-102","H-13",1);
  line("L-05","P-999","M-14",2);
  line("historic","historic","T-11",100);
  await batch.commit();
  await activate(db,9);
  for (const a of [null,{...actor,emailVerified:false},{...actor,disabled:true},{...actor,uid:"member-lab"}]) {
    await assert.rejects(report(db,a,grants),/Acceso denegado/);
  }
  await assert.rejects(report(db,actor,new Set()),/Acceso denegado/);
  const open = await ready();
  assert.ok(open.entries.some(e => e.reason==="pending"));
  assert.ok(!open.entries.some(e => ["verify","empty-at-close"].includes(e.reason)));
  await db.doc("develop/labClock").set({now:ts(jan(11)+3600000)});
  const model = await ready();
  assert.equal(model.closed,true);
  assert.equal(model.headers,3);
  assert.equal(model.lines,5);
  assert.deepEqual(model.entries.map(e=>e.reason).sort(),["duplicate-review","empty-at-close","invalid","invalid-line",
    "shortage","unexplained","verify","verify"]);
  const find = id => model.entries.find(e=>e.id===id);
  assert.deepEqual(find("T-11").numbers,[10,2,3,9,6,-3]);
  assert.deepEqual(find("C-12").numbers,[3,0,5,-2,3,5]);
  assert.equal(find("C-12").badge,"Faltan 2 unidades");
  assert.ok(!find("H-13").numbers);
  assert.equal(find("P-102").details.length,3);
  const before = await versions();
  const html = render(await load());
  assert.deepEqual(await versions(),before);
  assert.ok(!html.includes("EXCLUIDO") && !html.includes("admin-lab"));
  const unsafe=structuredClone(model);
  unsafe.entries[0].title="<img src=x>";
  assert.match(render(unsafe),/&lt;img src=x&gt;/);
  // Freeze worker writes. A later source change must not be presented as a settled report.
  await db.doc("develop/orderWindow").update({enabled:false});
  assert.deepEqual(await load(),model);
  await db.doc(root+"orderLines/L-01").update({quantity:1});
  await assert.rejects(load(),/Conciliación pendiente/);
  if(process.env.LAB_REPORT) fs.writeFileSync(process.env.LAB_REPORT,html,{mode:0o600});
  console.log("PASS isolated report: roles, pending/closed, archive, 8 cards, stock, read-only, stale, escaping");
}
run().then(()=>process.exit(0),err=>{console.error(err);process.exit(1);});
