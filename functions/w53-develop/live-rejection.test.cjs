"use strict";
const {test}=require("node:test");
const assert=require("node:assert/strict");
const {Firestore,Timestamp}=require("@google-cloud/firestore");

test("Develop real report and reminder share private W01 receipts",{
  skip:!/^127\.0\.0\.1:\d+$/.test(process.env.FIRESTORE_EMULATOR_HOST||""),
},async t=>{
  // The emulator assigns current creation times. Align its week with the
  // simulated checkout without changing server metadata or the system clock.
  const real=Date.parse;
  const from=Date.now()-86400000;
  const parse=t.mock.method(Date,"parse",value=>value==="2027-01-04T00:00:00+01:00"?from:real(value));
  const audit=require("./audit.cjs");
  parse.mock.restore();
  assert.equal(audit.start,from);
  const evaluate=audit.evaluate;
  t.mock.method(audit,"evaluate",(data,now,expected,...args)=>
    evaluate(data,now,expected??audit.fingerprint(data.users),...args));
  // Advance only the report clock, never Firestore's transaction deadlines.
  const snapshot=audit.snapshot;
  t.mock.method(audit,"snapshot",(db,callback,options)=>snapshot(db,callback?(data,tx)=>{
    const clock=t.mock.method(Date,"now",()=>from+audit.weekMs+36000000);
    try {return callback(data,tx);} finally {clock.mock.restore();}
  }:null,options));
  const {develop,collect}=require("./report/report.cjs");
  const {review}=require("./report/review.cjs");
  const {fragment}=require("./report/render.cjs");
  const {cases}=require("./report/followup.cjs");
  const {reminder}=require("./notices.cjs");
  const {seal,path}=require("./close.cjs");
  const local=new Firestore({projectId:"demo-w01-receipts-"+Date.now()});
  t.after(()=>local.terminate());
  const db={projectId:audit.project,doc:key=>local.doc(key),collection:key=>local.collection(key),
    getAll:(...args)=>local.getAll(...args),runTransaction:(fn,options)=>{
      assert.equal(options.readOnly,true);return local.runTransaction(fn,options);
    }};
  const root="develop/collections/";
  const header=id=>local.doc(root+"orders/"+id);
  const receipt=id=>local.doc(path+"/checkoutRejections/"+id);
  const seed=async(id,extra={})=>{
    const userId="buyer-"+id;
    await local.doc(root+"users/"+userId).create({typeConsumer:"normal"});
    await header(id).create({week:1,userId,...extra});
    return {schema:1,cycle:"2027-W01",scope:"whole-order",orderId:id,buyer:userId,
      outcome:"sold-out",line:null,headerVersion:(await header(id).get()).updateTime};
  };
  const clean={users:new Map(),products:new Map(),orders:new Map(),lines:new Map()};
  const saved=seal(clean,audit.fingerprint(clean.users));
  await local.doc(path).create(saved);
  const valid=await seed("sold");
  await receipt("sold").create(valid);
  const versions=async()=>Promise.all([header("sold"),receipt("sold")].map(async ref=>(await ref.get()).updateTime));
  const before=await versions();
  const report=await develop(db,true);
  assert.deepEqual(report.rejected,["sold"]);
  assert.match(review(report),/Borradores rechazados por falta de existencias \(1\)/);
  assert.equal(cases(report).length,0);
  assert.equal(await reminder(db,1),undefined);
  const overview=await develop(db,false);
  assert.match(fragment(overview),/Borradores rechazados/);
  assert.equal(overview.weeks.find(w=>w.week===1).flagged,0);
  await seed("empty");
  assert.deepEqual(await reminder(db,1),{reviewNotice:"UNRESOLVED",week:1,pending:1,escalated:0});
  assert.equal(await reminder(db,2),undefined);
  assert.deepEqual(await versions(),before);
  const bad={wrongBuyer:{buyer:"other"},wrongOrder:{orderId:"other"},partial:{scope:"line"},
    stale:{headerVersion:Timestamp.fromMillis(from)},wrongWeek:{cycle:"2027-W02"},
    accepted:{outcome:"accepted"},withLine:{line:"one"},missingVersion:{headerVersion:null}};
  for (const [id,patch] of Object.entries(bad)) await receipt(id).create({...await seed(id),...patch});
  await receipt("edited").create(await seed("edited"));
  await receipt("edited").update({tampered:true});
  await receipt("changed").create(await seed("changed"));
  await header("changed").update({edited:true});
  await receipt("cross").create(await seed("cross"));
  await local.doc(root+"orderLines/other").create({week:3,orderId:"cross"});
  await receipt("duplicate").create(await seed("duplicate"));
  await header("duplicate2").create({week:1,userId:"buyer-duplicate"});
  await receipt("historic").create(await seed("historic",{year:2025}));
  const checked=await develop(db,true);
  assert.deepEqual(checked.rejected,["sold"]);
  assert.equal(checked.entries.length,Object.keys(bad).length+7);
  assert.equal((await reminder(db,1)).pending,checked.entries.length);
  const data=await audit.snapshot(db,null,{includeClose:true});
  assert.equal(collect(data,Date.now(),audit.fingerprint(data.users),saved).revision,
    collect({...data,rejected:["sold"]},Date.now(),audit.fingerprint(data.users),saved).revision);
});
