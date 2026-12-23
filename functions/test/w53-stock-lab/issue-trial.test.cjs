"use strict";
const {test}=require("node:test");
const assert=require("node:assert/strict");
const {randomUUID}=require("node:crypto");
const {Firestore,Timestamp}=require("@google-cloud/firestore");
const {queue,processRequest}=require("../../w53-develop/reserve.cjs");
const {fulfillTrial}=require("./last-unit.cjs");
const {jan,ts}=require("./cycle.cjs");

test("W01 atomic adjudication to private receipt, both portal views and 10:00",{timeout:210000},async t=>{
  const shared=process.env.W01_PRIVATE_TRIAL==="reguerta-9f27f";
  if(shared) assert(!process.env.FIRESTORE_EMULATOR_HOST);
  else assert.equal(process.env.FIRESTORE_EMULATOR_HOST,"127.0.0.1:53276");
  const projectId=shared?"reguerta-9f27f":"demo-w53-review";
  const store=new Firestore({projectId});
  const run="trial-"+randomUUID().replaceAll("-","");
  const root=store.doc("develop/w53Audit2026/checkoutTrials/"+run);
  const doc=k=>store.doc(root.path+"/"+k);
  const collection=k=>store.collection(root.path+"/"+k);
  const legacy="develop/collections/";
  const product=legacy+"products/newfarmapple";
  const reviewRoot="develop/w53Audit2026";
  const reject=id=>reviewRoot+"/checkoutRejections/"+id;
  const order=id=>legacy+"orders/"+id;
  const paths=new Set([legacy+"orderLines/reserved-ios",legacy+"orderLines/reserved-android",
    "balances/newfarmapple/movements/1","w01Results/ios","w01Results/android",reject("ios"),reject("android")]);
  const service=process.env.W01_QUEUE==="1";
  const ids=["ios","android"];
  const requests=service?ids.map(id=>store.doc(queue+run+"-"+id)):[];
  const result=id=>service?reviewRoot+"/checkoutResults/"+id:"w01Results/"+id;
  const balance=service?reviewRoot+"/balances/newfarmapple":"balances/newfarmapple";
  if(service){
    paths.clear();
    paths.add(balance+"/movements/1");
    for(const id of ids){
      paths.add(legacy+"orderLines/reserved-"+id+"-0");
      paths.add(result(id));
      paths.add(reject(id));
    }
  }
  let owned=false;
  async function cleanup(){
    if(!owned)return;
    const refs=[...paths].map(doc);
    assert(refs.every(r=>r.path.startsWith(root.path+"/")));
    await store.runTransaction(async tx=>{
      assert.equal((await tx.get(root)).get("run"),run);
      for(const ref of requests){
        const snap=await tx.get(ref);
        assert(!snap.exists || snap.get("trial")===run);
      }
      for(const ref of [...refs,...requests])tx.delete(ref);
      tx.delete(root);
    });
    assert((await store.getAll(root,...refs,...requests)).every(d=>!d.exists));
    console.log("Trial removed, absence verified");
  }
  t.after(async()=>{try{await cleanup();}finally{await store.terminate();}});
  // Only test-local time and parity. Store metadata and order versions stay intact.
  const real=Date.parse, from=Date.now()-86400000;
  const parse=t.mock.method(Date,"parse",value=>value==="2027-01-04T00:00:00+01:00"?from:real(value));
  const audit=require("../../w53-develop/audit.cjs");
  parse.mock.restore();
  assert.equal(audit.start,from);
  const evaluate=audit.evaluate,snapshot=audit.snapshot;
  t.mock.method(audit,"evaluate",(data,now,expected,...args)=>
    evaluate(data,now,expected??audit.fingerprint(data.users),...args));
  t.mock.method(audit,"snapshot",(db,cb,options)=>snapshot(db,(data,tx)=>{
    const clock=t.mock.method(Date,"now",()=>from+audit.weekMs+36000000);
    try{return cb(data,tx);}finally{clock.mock.restore();}
  },options));
  const {seal}=require("../../w53-develop/close.cjs");
  const {develop}=require("../../w53-develop/report/report.cjs");
  const {review}=require("../../w53-develop/report/review.cjs");
  const {fragment}=require("../../w53-develop/report/render.cjs");
  const {cases}=require("../../w53-develop/report/followup.cjs");
  const {pending,reminder,due}=require("../../w53-develop/notices.cjs");
  const db={projectId:audit.project,doc,collection,getAll:(...a)=>store.getAll(...a),
    runTransaction:(fn,opts)=>{assert(opts.readOnly);return store.runTransaction(fn,opts);}};
  const batch=store.batch();
  function add(k,v){paths.add(k);batch.create(doc(k),v);}
  batch.create(root,{run});
  add(service?reviewRoot+"/checkoutWindows/2027-W01":"develop/orderWindow",{key:"2027-W01",week:1,writer:"collections",enabled:true,
    start:ts(jan(9)),end:ts(jan(11)),archivedOrders:[],archivedLines:[],reservationOnly:true,
    separateSupply:true,receiptsOnly:true,allowStock:false});
  add("develop/labClock",{now:ts(jan(9)+3600000)});
  add("develop/plus-collections/deliveryCalendar/2027-W01",{ordersOpenAt:ts(jan(9)),
    ordersCloseAt:ts(jan(11)-1000),deliveryDate:ts(jan(7)),ordersBlockedDate:ts(jan(8))});
  const apple={userId:"newfarm",stock:1,price:2.5,available:true,w01Managed:true,container:"Pieza"};
  add(product,apple);
  add(balance,{cycle:"2027-W01",opening:1,settled:1,replenished:0,corrections:0});
  const users=new Map([["newfarm",{isProducer:true,typeProducer:"normal"}]]);
  for(const id of ["ios","android","incomplete"]){
    const buyer="buyer"+id;
    users.set(buyer,{typeConsumer:"sin"});
    add(order(id),{userId:buyer,week:1,weekKey:"2027-W01"});
    if(service && id!=="incomplete"){
      add("develop/plus-collections/authLinks/"+id,{memberId:buyer});
      add("develop/plus-collections/users/"+buyer,{authUid:id,isActive:true,roles:["member"]});
    }else if(id!=="incomplete")add("w01Requests/"+id,{buyer,product:"newfarmapple",units:1});
  }
  for(const [id,u] of users)add(legacy+"users/"+id,u);
  add(reviewRoot,seal({users,products:new Map([["newfarmapple",apple]]),orders:new Map(),lines:new Map()},audit.fingerprint(users)));
  console.log("Scope",root.path);
  await batch.commit();owned=true;
  const events=[];
  async function submit(){
    if(!service)return Promise.all(ids.map(id=>fulfillTrial(store,run,id)));
    if(shared)return; // Only the deployed Firestore trigger can produce cloud verdicts.
    await Promise.all(events.map(e=>processRequest(store,e)));
  }
  if(service){
    const send=store.batch();
    for(const [i,id] of ids.entries()){
      const header=await doc(order(id)).get();
      send.create(requests[i],{trial:run,orderId:id,buyer:"buyer"+id,uid:id,cycle:"2027-W01",
        headerVersion:header.updateTime,cart:[{product:"newfarmapple",units:1}]});
    }
    await send.commit();
    for(const ref of requests)events.push({params:{requestId:ref.id},data:await ref.get()});
    if(shared){
      const limit=Date.now()+150000;
      while(Date.now()<limit){
        if((await collection(reviewRoot+"/checkoutResults").get()).size===2)break;
        await new Promise(resolve=>setTimeout(resolve,3000));
      }
    }
  }
  await submit();
  const results=await store.getAll(...ids.map(id=>doc(result(id))));
  if(service)for(const [i,r] of results.entries())assert.equal(r.get("requestId"),requests[i].id);
  assert.deepEqual(results.map(r=>r.get("outcome")).sort(),["accepted","sold-out"]);
  const loser=results.find(r=>r.get("outcome")==="sold-out");
  const winner=results.find(r=>r.get("outcome")==="accepted");
  const evidence=await doc(reject(loser.id)).get();
  assert(evidence.exists && evidence.createTime.isEqual(loser.createTime));
  assert(evidence.get("headerVersion").isEqual((await doc(order(loser.id)).get()).updateTime));
  assert(!(await doc(reject(winner.id)).get()).exists);
  const versions=async()=> (await store.getAll(...[...paths].map(doc))).map(d=>d.updateTime);
  const before=await versions();
  await submit();
  assert.deepEqual(await versions(),before);
  assert.equal((await collection(legacy+"orderLines").get()).size,1);
  assert.equal((await doc(product).get()).get("stock"),0);
  assert.equal((await collection(balance+"/movements").get()).size,1);
  const data=await develop(db,true),overview=await develop(db,false);
  assert(data.available);assert.deepEqual(data.rejected,[loser.id]);
  assert.deepEqual(overview.rejected,[loser.id]);
  for(const html of [review(data),fragment(overview)])assert(html.includes("Borradores rechazados por falta de existencias (1)"));
  const list=cases(data);
  assert.equal(list.length,2);
  assert(list.some(c=>c.item.id==="incomplete"&&c.item.reasons.includes("emptyHeader")));
  const accepted=list.find(c=>c.item.id===winner.id);
  assert(accepted && !list.some(c=>c.item.id===loser.id));
  const time=from+audit.weekMs+36000000;
  assert.equal(due(new Date(time).toISOString(),time),1);
  assert.equal((await reminder(db,1)).pending,2);
  const saved=new Map([[accepted.id,{revision:accepted.revision,state:"clarified"}]]);
  assert.equal(pending(data,saved,1).pending,1);
  assert.equal(pending({...data,entries:[]},new Map(),1),undefined);
  assert.equal(await reminder(db,2),undefined);
  assert.deepEqual(await versions(),before);
  if(!shared && !service){
    // Exercise rollback and ambiguous evidence only on disposable emulator data.
    await store.batch().delete(loser.ref).delete(evidence.ref).commit();
    const failing={projectId,doc:key=>store.doc(key),collection:key=>store.collection(key),
      runTransaction:fn=>store.runTransaction(async tx=>{
        await fn(tx);
        throw Error("forced rollback");
      })};
    await assert.rejects(fulfillTrial(failing,run,loser.id),/forced rollback/);
    assert((await store.getAll(loser.ref,evidence.ref)).every(d=>!d.exists));
    const other=legacy+"orderLines/other";
    paths.add(other);
    await doc(other).create({orderId:loser.id,week:2});
    await fulfillTrial(store,run,loser.id);
    assert.equal((await loser.ref.get()).get("outcome"),"review");
    assert(!(await evidence.ref.get()).exists);
    assert.equal((await doc(product).get()).get("stock"),0);
  }
  if(service && !shared){
    await store.batch().delete(loser.ref).delete(evidence.ref).commit();
    const event=events.find(e=>e.data.get("orderId")===loser.id);
    const ref=event.data.ref;
    const change=async fields=>{
      await ref.delete();
      await ref.create({...event.data.data(),...fields});
      await processRequest(store,{params:event.params,data:await ref.get()});
    };
    await change({uid:"wrong"});
    await change({cart:[{product:"newfarmapple",units:1},{product:"newfarmapple",units:1}]});
    await change({trial:"../invalid"});
    await change({headerVersion:ts(jan(9))});
    await change({cart:[{product:"newfarmapple",units:1},{product:"missing",units:1}]});
    assert(!(await loser.ref.get()).exists && !(await evidence.ref.get()).exists);
    const second=legacy+"products/second",stock=reviewRoot+"/balances/second";
    paths.add(second);paths.add(stock);
    await doc(second).create(apple);
    await doc(stock).create({cycle:"2027-W01",opening:1,settled:1,replenished:0,corrections:0});
    await change({cart:[{product:"second",units:1},{product:"newfarmapple",units:1}]});
    assert.equal((await loser.ref.get()).get("outcome"),"sold-out");
    assert.equal((await doc(second).get()).get("stock"),1);
    assert.equal((await collection(legacy+"orderLines").get()).size,1);
  }
  console.log("One line, one debit, one rejection. Winner unverified, incomplete pending, rejection informational.");
});
