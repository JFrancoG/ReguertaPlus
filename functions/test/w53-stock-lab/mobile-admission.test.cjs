"use strict";
const {test}=require("node:test");
const assert=require("node:assert/strict");
const {authenticate,fixture,newTrial}=require("./mobile-admission.cjs");
const {processRequest,queue}=require("../../w53-develop/reserve.cjs");
const {Firestore}=require("node:module").createRequire(require.resolve("../../w53-develop/reserve.cjs"))("@google-cloud/firestore");
const mock=(id,data)=>({id,exists:true,get:k=>data[k]});
const session={uid:"trial_ios",email:"trial@example.invalid",aud:"reguerta-9f27f",
  auth_time:Math.floor(Date.now()/1000),firebase:{sign_in_provider:"password"}};
const account={device:"ios",uid:session.uid,email:session.email,since:session.auth_time-30};
const sign=claims=>authenticate({verifyIdToken:async (token,revoked)=>{
  assert.equal(token,"fake");assert.equal(revoked,true);return {...session,...claims};
}},account,{order:"order1",token:"fake"},mock("order1",{buyer:"buyerios",product:"newfarmapple",units:1}),
mock("order1",{week:1,userId:"buyerios"}));
test("only a recent session for the assigned buyer may submit",async()=>{
  assert.equal((await sign({})).uid,session.uid);
  for(const other of [{uid:"trial_android"},{email:"wrong"},{auth_time:0},{aud:"demo"},{firebase:{}},{auth_time:undefined}]){
    await assert.rejects(sign(other),/Invalid session/);
  }
});
test("local mobile admission round trip",{skip:process.env.FIRESTORE_EMULATOR_HOST!=="127.0.0.1:53276"},async()=>{
  const db=new Firestore({projectId:"demo-w53-review"});
  const people=[await sign({}),{device:"android",orderId:"order2",buyer:"buyerandroid",uid:"trial_android"}];
  const trial=newTrial();
  const run=fixture(db,trial,people);
  try{
    await run.submit();
    assert.equal(await run.read(),undefined);
    const events=await Promise.all(people.map(async p=>{
      const requestId=trial+"-"+p.device;
      return {params:{requestId},data:await db.doc(queue+requestId).get()};
    }));
    for(const e of [...events,...events])await processRequest(db,e);
    assert.deepEqual((await run.read()).map(a=>a.outcome),["accepted","sold-out"]);
  }finally{try{await run.clean();}finally{await db.terminate();}}
});

test("emulated password sessions, offline admission, adjudication and replay",{
  skip:process.env.FIRESTORE_EMULATOR_HOST!=="127.0.0.1:53276" ||
       process.env.FIREBASE_AUTH_EMULATOR_HOST!=="127.0.0.1:53277" ||
       process.env.GCLOUD_PROJECT!=="demo-w53-review",timeout:60000},async t=>{
  const settings={projectId:"demo-w53-review",apiKey:"fake"};
  const {initializeApp,deleteApp}=require("firebase/app");
  const admin=require("firebase-admin/app");
  const {getAuth:serverAuth}=require("firebase-admin/auth");
  const {getAuth,connectAuthEmulator,createUserWithEmailAndPassword}=require("firebase/auth");
  const {doc,setDoc,getFirestore,connectFirestoreEmulator,disableNetwork,enableNetwork}=require("firebase/firestore");
  const backend=admin.initializeApp(settings,"lab");
  const db=new Firestore({projectId:settings.projectId});
  t.after(async()=>{await db.terminate();await admin.deleteApp(backend);});
  const clients=[];
  for(const device of ["ios","android"]){
    const app=initializeApp(settings,device);
    t.after(()=>deleteApp(app));
    const client=getFirestore(app),login=getAuth(app);
    connectFirestoreEmulator(client,"127.0.0.1",53276);
    connectAuthEmulator(login,"http://127.0.0.1:53277",{disableWarnings:true});
    const email=device+"@example.invalid",since=Math.floor(Date.now()/1000)-5;
    const {user}=await createUserWithEmailAndPassword(login,email,require("node:crypto").randomUUID());
    clients.push({client,device,token:await user.getIdToken(),identity:{email,uid:user.uid,device,since}});
  }
  for(const offline of [false,true]){
    const trial=newTrial();
    const prefix="test/"+trial;
    const submissions=[];
    const people=[];
    for(const {client,device} of clients){
      const buyer="buyer"+device;
      await setDoc(doc(client,prefix+"/orders/"+device),{userId:buyer,week:1});
      if(offline)await disableNetwork(client);
      submissions.push(setDoc(doc(client,prefix+"/requests/"+device),{buyer,product:"newfarmapple",units:1}));
    }
    if(offline){
      await new Promise(resolve=>setTimeout(resolve,300));
      assert((await db.collection(prefix+"/requests").get()).empty);
      await Promise.all(clients.map(({client})=>enableNetwork(client)));
    }
    await Promise.all(submissions);
    for(const {identity,token,device} of clients){
      const request=await db.doc(prefix+"/requests/"+device).get();
      const header=await db.doc(prefix+"/orders/"+device).get();
      const check=proof=>authenticate(serverAuth(backend),identity,{token:proof,order:device},request,header);
      await assert.rejects(check(clients.find(c=>c.device!==device).token));
      people.push(await check(token));
    }
    const run=fixture(db,trial,people);
    try{
      await run.prepare();
      const {checkout,lookup}=require("../../w53-develop/checkout.cjs");
      const post=(device,extra={},token=clients.find(c=>c.device===device).token)=>
        checkout(db,serverAuth(backend),"Bearer "+token,{trial,cartId:device,product:"newfarmapple",units:1,...extra});
      const read=(device,extra={},token=clients.find(c=>c.device===device).token)=>
        lookup(db,serverAuth(backend),"Bearer "+token,{trial,cartId:device,...extra});
      assert.equal((await read("ios")).status,404);
      assert.equal((await read("ios",{units:1,product:"newfarmapple"})).status,400);
      assert.equal((await read("ios",{},"invalid")).status,401);
      assert.equal((await read("ios",{buyer:"buyerios"})).status,400);
      assert.equal((await read("ios",{trial:newTrial()})).status,403);
      assert(!(await db.doc(queue+trial+"-ios").get()).exists);
      const root=db.doc("develop/w53Audit2026/checkoutTrials/"+trial);
      const actor=people.find(p=>p.device==="ios");
      const account=db.doc(root.path+"/develop/plus-collections/users/"+actor.buyer);
      await root.update({"admission.ios.uid":"unassigned"});
      assert.equal((await post("ios")).status,403);
      await root.update({"admission.ios.uid":actor.uid});
      await account.update({isActive:false});
      assert.equal((await post("ios")).status,403);
      await account.update({isActive:true});
      assert.equal((await post("ios",{},"invalid")).status,401);
      assert.equal((await post("ios",{buyer:"buyerandroid"})).status,400);
      assert.equal((await post("ios",{trial:newTrial()})).status,403);
      assert.equal((await post("ios",{units:2})).status,400);
      assert.equal((await post("ios",{trial:"../production"})).status,400);
      for(const p of offline?[...people].reverse():people){
        const responses=await Promise.all([post(p.device),post(p.device)]);
        assert.deepEqual(responses.map(r=>r.status),[202,202]);
        assert.equal((await post(p.device,{cartId:"replacement"})).status,409);
        const requestId=trial+"-"+p.device;
        const event={params:{requestId},data:await db.doc(queue+requestId).get()};
        assert.equal(event.data.get("uid"),p.uid);
        assert.equal((await read(p.device)).status,202);
        await processRequest(db,event);
        await processRequest(db,event);
        const done=await post(p.device);
        assert.equal(done.status,200);
        assert.equal(done.body.buyer,p.buyer);
        assert.equal(done.body.outcome,p.device===(offline?"android":"ios")?"accepted":"sold-out");
        assert.deepEqual(await post(p.device),done);
      }

      await new Promise(resolve=>setTimeout(resolve,30));
      await root.update({expiresMs:Date.now()-1});
      const refs=people.flatMap(p=>[db.doc(queue+trial+"-"+p.device),
        db.doc(root.path+"/develop/w53Audit2026/checkoutResults/"+p.orderId)]);
      const versions=async()=> (await db.getAll(...refs)).map(d=>d.updateTime);
      const before=await versions();
      for(const p of people){
        assert.equal((await post(p.device)).status,403);
        assert.equal((await post(p.device,{cartId:"replacement"})).status,403);
        const done=await read(p.device);
        assert.equal(done.status,200);
        assert.equal(done.body.outcome,p.device===(offline?"android":"ios")?"accepted":"sold-out");
        assert.deepEqual(await read(p.device),done);
        assert.equal((await read(p.device,{},clients.find(c=>c.device!==p.device).token)).status,409);
        assert.equal((await read(p.device,{cartId:"replacement"})).status,409);
      }
      assert.deepEqual(await versions(),before);
      await account.update({isActive:false});
      assert.equal((await read("ios")).status,403);
      await account.update({isActive:true});
      const answers=await run.read();
      assert.equal(answers.find(a=>a.outcome==="accepted").device,offline?"android":"ios");
      assert.equal(answers.find(a=>a.outcome==="sold-out").device,offline?"ios":"android");
      const winner=answers.find(a=>a.outcome==="accepted"),loser=answers.find(a=>a.outcome==="sold-out");
      await db.doc(root.path+"/develop/collections/orderLines/reserved-"+winner.orderId+"-0").delete();
      await db.doc(root.path+"/develop/w53Audit2026/checkoutRejections/"+loser.orderId).delete();
      for(const p of people)assert.equal((await read(p.device)).status,409);
      await root.update({expiresMs:0});
      assert.equal((await post("ios")).status,403);
    }finally{await run.clean();}
  }
});

for(const waiver of [false,true])test("W01 "+(waiver?"paid waiver":"pickup")+" validates full carts and stock",{
  skip:process.env.FIRESTORE_EMULATOR_HOST!=="127.0.0.1:53276" ||
       process.env.FIREBASE_AUTH_EMULATOR_HOST!=="127.0.0.1:53277" ||
       process.env.GCLOUD_PROJECT!=="demo-w53-review"},async t=>{
  const {checkout,lookup}=require("../../w53-develop/checkout.cjs");
  const db=new Firestore({projectId:"demo-w53-review"});
  t.after(()=>db.terminate());
  const trial=newTrial(),root="develop/w53Audit2026/checkoutTrials/"+trial+"/";
  const people=["ios","android"].map(device=>({device,uid:device,buyer:"buyer"+device,orderId:"w01-"+device}));
  const auth={verifyIdToken:async uid=>({...session,uid,aud:db.projectId})};
  const run=fixture(db,trial,people,waiver?"no_pickup":true);
  const cart=[{product:"newfarmapple",units:1},{product:"w01pear",units:2},{product:"w01basket",units:1}];
  const post=(id,change={})=>checkout(db,auth,"Bearer "+id,{trial,cartId:id,cart,eco:waiver?"no_pickup":"pickup",...change});
  const read=id=>lookup(db,auth,"Bearer "+id,{trial,cartId:id});
  await run.prepare();
  try{
    for(const change of [{eco:waiver?"pickup":"no_pickup"},{cart:cart.slice(0,2)},{cart:[cart[0],cart[0],cart[2]]},
      {cart:[cart[0],{...cart[1],units:1},cart[2]]},{price:1}])assert.equal((await post("ios",change)).status,400);
    assert.equal((await checkout(db,auth,"Bearer ios",{trial,cartId:"ios",...cart[0]})).status,403);
    assert.equal((await read("ios")).status,404);
    for(const id of ["ios","android"]){
      assert.equal((await post(id)).status,202);
      assert.equal((await post(id)).status,202);
      assert.equal((await post(id,{cartId:"replacement"})).status,409);
      const requestId=trial+"-"+id;
      const event={params:{requestId},data:await db.doc(queue+requestId).get()};
      await processRequest(db,event);
      await processRequest(db,event);
    }
    await new Promise(resolve=>setTimeout(resolve,25));
    await db.doc(root.slice(0,-1)).update({expiresMs:Date.now()-1});
    for(const id of ["ios","android"]){
      assert.equal((await post(id)).status,403);
      const result=await read(id);
      assert.equal(result.status,200);
      assert.equal(result.body.eco,waiver?"no_pickup":"pickup");
      assert.equal(result.body.totalCents,id==="ios"?"1700":"0");
      assert.deepEqual(await read(id),result);
    }
    assert.equal((await db.collection(root+"develop/collections/orderLines").get()).size,3);
    for(const [index,row] of cart.entries()){
      const balance=db.doc(root+"develop/w53Audit2026/balances/"+row.product);
      const waived=waiver && row.product==="w01basket";
      const item=await db.doc(root+"develop/collections/products/"+row.product).get();
      const line=await db.doc(root+"develop/collections/orderLines/reserved-w01-ios-"+index).get();
      assert.equal(line.get("ecoBasketOptionAtOrder"),waived?"no_pickup":undefined);
      assert.equal(line.get("subtotal"),[2.5,2.5,12][index]);
      assert.equal(item.get("stock"),waived?2:[0,2,1][index]);
      assert.equal((await balance.get()).get("settled"),item.get("stock"));
      assert.equal((await balance.collection("movements").get()).size,waived?0:1);
    }
    await db.doc(root+"develop/collections/orderLines/reserved-w01-ios-2").delete();
    assert.equal((await read("ios")).status,409);
  }finally{await run.clean();}
});
