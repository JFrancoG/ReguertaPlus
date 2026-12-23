"use strict";
const {test}=require("node:test");
const assert=require("node:assert/strict");
const {readFileSync}=require("node:fs");
const {createRequire}=require("node:module");
const {runInNewContext}=require("node:vm");
const {cases,loadReviews}=require("../w53-develop/report/followup.cjs");
const {rehearsal}=require("../w53-develop/report/report.cjs");
const notices=require("../w53-develop/notices.cjs");
const {slots,project}=require("../w53-review-backup/backup.cjs");

// Exercise both scheduled callbacks with isolated clocks and no network clients.
function handlers(folder,now,rows,dependencies) {
  const filename=require.resolve("../"+folder+"/index.cjs");
  const local=createRequire(filename);
  const emit=(message,fields)=>rows.push({timestamp:new Date(now).toISOString(),
    jsonPayload:{message,...fields}});
  const stubs={
    "firebase-functions/v2/scheduler":{onSchedule:(_,fn)=>fn},
    "firebase-functions/v2/firestore":{onDocumentWritten:()=>{},onDocumentCreated:()=>{}},
    "firebase-functions/v2/https":{onRequest:()=>{}},
    "firebase-admin/app":{}, "firebase-admin/auth":{}, "./portal.cjs":{},
    "firebase-functions/logger":{info:emit,warn:emit,error:emit},
    "@google-cloud/firestore":{Firestore:class {async terminate(){}}},
    ...dependencies,
  };
  const exports={};
  runInNewContext(readFileSync(filename,"utf8"),{exports,
    Date:class extends Date {static now(){return now;}},
    process:{env:{GCLOUD_PROJECT:project}},
    require:name=>Object.hasOwn(stubs,name)?stubs[name]:local(name)});
  return exports;
}
const data=rehearsal(true);
const clear=new Map(cases(data).map(c=>[c.id,{revision:c.revision,state:"clarified"}]));
const event=ms=>({scheduleTime:new Date(ms).toISOString()});
async function flow({week,from},scenario,saved,model=data){
  const logs=[],backup=[];
  const remind=handlers("w53-develop",from+1000,logs,{"./notices.cjs":{...notices,
    reminder:async(_,w)=>{
      assert.equal(w,week);
      if(scenario==="failure") throw Error("synthetic read failure");
      return notices.pending(model,scenario==="clear"?clear:saved,w);
    }}}).remindW53ReviewsDevelop;
  if(scenario==="failure") {
    await assert.rejects(remind(event(from)),/Develop review unavailable/);
    assert.equal(logs.length,0);
  } else await remind(event(from));
  const check=handlers("w53-review-backup",from+304000,backup,{
    "google-auth-library":{GoogleAuth:class {async request({data:q}){
      assert.ok(q.filter.includes("jsonPayload.week="+week));
      return {data:{entries:logs}};
    }}}
  }).watchW53ReviewsDevelop;
  await check(event(from+303659));
  assert.equal(backup.length,1);
  assert.equal(backup[0].jsonPayload.reviewBackup,scenario==="failure"?"MISSING":"SEEN");
  assert.equal(logs.filter(r=>r.jsonPayload.reviewNotice==="UNRESOLVED").length,scenario==="pending"?1:0);
  if(scenario==="clear" || scenario==="silent") assert.equal(logs[0].jsonPayload.message,"Develop review clear");
  return logs[0]?.jsonPayload;
}
for(const slot of slots)for(const scenario of ["pending","clear","failure"]){
  test("10:00 and 10:05 week "+slot.week+" "+scenario,()=>flow(slot,scenario,new Map()));
}
test("Develop demo only, no writes",{skip:process.env.W53_READ_DEVELOP!=="1"},async t=>{
  const {Firestore}=createRequire(require.resolve("../w53-develop/index.cjs"))("@google-cloud/firestore");
  const db=new Firestore({projectId:project});
  t.after(()=>db.terminate());
  const saved=await loadReviews(db,"demo",data);
  for(const slot of slots){
    const summary=await flow(slot,"pending",saved);
    t.diagnostic(JSON.stringify(summary));
    await flow(slot,"clear",saved);
    await flow(slot,"failure",saved);
  }
  assert.deepEqual(await loadReviews(db,"demo",data),saved);
});

// No active scheduler, mail, order or review writes. Replay one card at a
// time as well as the entire demo to avoid masking a false alert with stock.
const weekOne=slots.find(s=>s.week===1);
const training=rehearsal(true,true);
const only=(...ids)=>({...training,entries:training.entries.filter(e=>ids.includes(e.id)),balances:[]});
async function compare(saved,t) {
  assert.deepEqual(training.rejected,["RECHAZADO-01"]);
  assert.deepEqual(cases(training),cases(data));
  assert.equal(weekOne.from,Date.parse("2027-01-11T10:00:00+01:00"));
  const rejected=only();
  assert.equal(cases(rejected).length,0);
  assert.equal((await flow(weekOne,"silent",saved,rejected)).reviewNotice,undefined);
  assert.equal(notices.escalation({params:{reviewId:"a".repeat(64)},data:{after:{
    exists:true,ref:{path:"develop/w53Audit2026/demoReviews/"+"a".repeat(64)},
    data:()=>({state:"escalated",version:1})}}}),undefined);
  for(const id of ["VACIO-01","AUSENTE-01"]){
    const model=only(id);
    const [card]=cases(model);
    assert.equal(card.item.week,1);
    assert(card.item.reasons.includes(id==="VACIO-01"?"emptyHeader":"orphanLines"));
    const record=saved.get(card.id);
    const state=record?.revision===card.revision?record.state:"pending";
    const actual=await flow(weekOne,state==="clarified"?"silent":"pending",saved,model);
    assert.equal(actual.escalated??0,Number(state==="escalated"));
    assert.equal(actual.pending??0,Number(state==="pending"));
    t.diagnostic(JSON.stringify({id,state,signal:actual.reviewNotice||"CLEAR"}));
    const pending=await flow(weekOne,"pending",new Map(),model);
    assert.equal(pending.pending,1);
    assert.equal(pending.escalated,0);
    assert.equal(pending.week,1);
    assert(!JSON.stringify(pending).includes(id));
    await flow(weekOne,"clear",clear,model);
    await flow(slots.find(s=>s.week===2),"silent",new Map(),model);
  }
  const run=model=>flow(weekOne,notices.pending(model,saved,1)?"pending":"silent",saved,model);
  const whole=await run(training);
  assert.deepEqual(whole,await run(data));
  const orderCards=only(...training.entries.map(e=>e.id));
  const orders=await run(orderCards);
  const without=await run({...training,entries:training.entries.filter(e=>e.id!=="AUSENTE-01")});
  const orphan=notices.pending(only("AUSENTE-01"),saved,1);
  for (const key of ["pending","escalated"]) {
    assert.equal((whole[key]??0)-(without[key]??0),orphan?.[key]??0);
  }
  t.diagnostic(JSON.stringify({whole,orders,without}));
}
test("W01 isolated rejection, empty and orphan order, 10:00 and backup",async t=>compare(new Map(),t));
test("W01 saved Develop demo, read-only differential", {skip:process.env.W53_READ_DEVELOP!=="1"},async t=>{
  const {Firestore}=createRequire(require.resolve("../w53-develop/index.cjs"))("@google-cloud/firestore");
  const db=new Firestore({projectId:project});
  t.after(()=>db.terminate());
  const read=async()=>loadReviews(db,"demo",training,{
    getAll:(...refs)=>{
      assert.equal(refs.length,17);
      assert(refs.every(r=>/^develop\/w53Audit2026\/demoReviews\/[a-f0-9]{64}$/.test(r.path)));
      return db.getAll(...refs,{fieldMask:["revision","state","version"]});
    },
  });
  const saved=await read();
  await compare(saved,t);
  assert.deepEqual(await read(),saved);
});
