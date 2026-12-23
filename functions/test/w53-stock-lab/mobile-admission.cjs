"use strict";
const {randomUUID}=require("node:crypto");
const {Timestamp}=require("node:module").createRequire(require.resolve("../../w53-develop/reserve.cjs"))("@google-cloud/firestore");
const {queue}=require("../../w53-develop/reserve.cjs");
const project="reguerta-9f27f";
const trialRoot="develop/w53Audit2026/checkoutTrials/";
const cycle="2027-W01";
const jan=d=>Timestamp.fromMillis(Date.UTC(2027,0,d)-3600000);
const actors=["ios","android"];
const safe=x=>typeof x==="string" && /^[a-zA-Z0-9_-]{1,100}$/.test(x);
function scope(store,trial){
  if((store.projectId!==project && !(store.projectId==="demo-w53-review" && process.env.FIRESTORE_EMULATOR_HOST==="127.0.0.1:53276")) || !/^trial-[a-f0-9]{32}$/.test(trial))throw Error("Invalid trial");
  return store.doc(trialRoot+trial);
}
async function authenticate(auth,account,proof,request,header){
  if(!actors.includes(account.device) || !safe(account.uid) || !safe(request.id) ||
      !request.exists || !header.exists || request.id!==header.id || proof.order!==header.id ||
      request.get("buyer")!=="buyer"+account.device || header.get("userId")!==request.get("buyer") ||
      header.get("week")!==1 || request.get("product")!=="newfarmapple" || request.get("units")!==1)
    throw Error("Invalid cart");
  const user=await auth.verifyIdToken(proof.token,true);
  const local=auth.app?.options.projectId==="demo-w53-review" &&
    process.env.FIREBASE_AUTH_EMULATOR_HOST==="127.0.0.1:53277" &&
    process.env.FIRESTORE_EMULATOR_HOST==="127.0.0.1:53276";
  if(user.aud!==(local?"demo-w53-review":project) || user.uid!==account.uid || user.email!==account.email ||
      user.firebase?.sign_in_provider!=="password" || !Number.isSafeInteger(user.auth_time) || user.auth_time<account.since ||
      user.auth_time<Date.now()/1000-1800)throw Error("Invalid session");
  return {uid:user.uid,orderId:header.id,buyer:request.get("buyer"),device:account.device};
}
function fixture(store,trial,people,multi=false){
  if(![false,true,"no_pickup"].includes(multi))throw Error("Invalid trial mode");
  const root=scope(store,trial);
  if(people.length!==2 || ["uid","orderId","device","buyer"].some(k=>new Set(people.map(p=>p[k])).size!==2) ||
    !people.every(p=>actors.includes(p.device)&&p.buyer==="buyer"+p.device&&safe(p.uid)&&safe(p.orderId)))
    throw Error("Invalid participants");
  const doc=k=>store.doc(root.path+"/"+k);
  const legacy="develop/collections/",plus="develop/plus-collections/",audit="develop/w53Audit2026/";
  const product=doc(legacy+"products/newfarmapple");
  const balance=doc(audit+"balances/newfarmapple");
  const seed=new Map([[root,{run:trial}],[product,{stock:1,available:true,w01Managed:true,price:2.5,userId:"newfarm"}],
    [balance,{cycle,opening:1,settled:1,corrections:0,replenished:0}],
    [doc(audit+"checkoutWindows/"+cycle),{enabled:true,writer:"collections",reservationOnly:true,separateSupply:true,start:jan(9),end:jan(11)}],
    [doc(plus+"deliveryCalendar/"+cycle),{deliveryDate:jan(7),ordersBlockedDate:jan(8),ordersOpenAt:jan(9),ordersCloseAt:Timestamp.fromMillis(jan(11).toMillis()-1000)}]]);
  const rows=people.map(({buyer,orderId,device,uid})=>{
    const header=doc(legacy+"orders/"+orderId);
    seed.set(header,{userId:buyer,week:1,weekKey:cycle});
    seed.set(doc(legacy+"users/"+buyer),{typeConsumer:"sin"});
    seed.set(doc(plus+"users/"+buyer),{authUid:uid,isActive:true,roles:["member"]});
    seed.set(doc(plus+"authLinks/"+uid),{memberId:buyer});
    return {header,command:store.doc(queue+trial+"-"+device),result:doc(audit+"checkoutResults/"+orderId),
      receipt:doc(audit+"checkoutRejections/"+orderId),line:doc(legacy+"orderLines/reserved-"+orderId+"-0")};
  });
  const movement=balance.collection("movements").doc("1");
  const extras=[];
  if(multi){
    for(const [id,stock,price] of [["w01pear",4,1.25],["w01basket",2,12]]){
      const state=doc(audit+"balances/"+id);
      seed.set(doc(legacy+"products/"+id),{stock,price,w01Managed:true,available:true,userId:"newfarm"});
      seed.set(state,{cycle,opening:stock,settled:stock,corrections:0,replenished:0});
      extras.push(state.collection("movements").doc("1"));
    }
    for(const {orderId} of people)for(const i of [1,2])
      extras.push(doc(legacy+"orderLines/reserved-"+orderId+"-"+i));
  }
  const refs=[...extras,...seed.keys(),movement,...rows.flatMap(r=>[r.command,r.result,r.receipt,r.line])];
  return {async prepare(opening=1){
    if(opening!==0 && opening!==1)throw Error("Invalid opening stock");
    seed.get(product).stock=opening;
    seed.get(balance).opening=opening;
    seed.get(balance).settled=opening;
    const init=store.batch();
    const admission=Object.fromEntries(people.map(({device,uid,buyer,orderId})=>[device,{uid,buyer,orderId}]));
    for(const [ref,data] of seed)init.create(ref,ref===root?
      {run:trial,admission,...(multi?{recipe:multi==="no_pickup"?"w01-waiver-v1":"w01-pickup-v1"}:{}),expiresMs:Date.now()+1200000}:data);
    await init.commit();
  },async submit(first){
    if(first!==undefined && !actors.includes(first))throw Error("Invalid first actor");
    const init=store.batch();
    for(const [ref,data] of seed)init.create(ref,data);
    await init.commit();
    const headers=await store.getAll(...rows.map(r=>r.header));
    const requests=rows.map((r,i)=>{
      const {buyer,orderId,uid}=people[i];
      return {trial,buyer,orderId,uid,cycle,headerVersion:headers[i].updateTime,
        cart:[{product:"newfarmapple",units:1}]};
    });
    if(first===undefined){
      const send=store.batch();
      rows.forEach((r,i)=>send.create(r.command,requests[i]));
      await send.commit();
      return;
    }
    // Control arrival order only. The deployed trigger decides both outcomes.
    const i=people.findIndex(p=>p.device===first);
    await rows[i].command.create(requests[i]);
    for(let n=0;n<30;n++){
      if((await rows[i].result.get()).exists){
        await rows[1-i].command.create(requests[1-i]);
        return;
      }
      await new Promise(resolve=>setTimeout(resolve,200));
    }
    throw Error("First verdict unavailable");
  },async read(){
    const [item,stock,entry,...docs]=await store.getAll(product,balance,movement,
      ...rows.flatMap(r=>[r.result,r.receipt,r.line,r.header]));
    if(!docs[0].exists || !docs[4].exists)return;
    const answers=rows.map((r,i)=>{
      const [result,receipt,line,header]=docs.slice(i*4,i*4+4);
      const {buyer,orderId,device}=people[i],outcome=result.get("outcome");
      const accepted=outcome==="accepted";
      if(![ "accepted","sold-out" ].includes(outcome) || result.get("buyer")!==buyer ||
         result.get("requestId")!==r.command.id || result.get("cycle")!==cycle ||
         !result.get("headerVersion").isEqual(header.updateTime) || result.get("orderId")!==orderId ||
         line.exists!==accepted || receipt.exists===accepted ||
         (accepted ? line.get("quantity")!==1 || line.get("orderId")!==orderId || line.get("userId")!==buyer ||
           line.get("productId")!=="newfarmapple" || line.get("subtotal")!==2.5 :
           !receipt.createTime.isEqual(result.createTime) || receipt.get("buyer")!==buyer ||
           receipt.get("outcome")!=="sold-out" || !receipt.get("headerVersion").isEqual(header.updateTime)))
        throw Error("Inconsistent result");
      return {device,orderId,buyer,outcome,line:accepted?"reserved-"+orderId:null};
    });
    if(item.get("stock")!==0 || stock.get("settled")!==0 || stock.get("units")!==1 ||
       stock.get("version")!==1 || !entry.exists || answers[0].outcome===answers[1].outcome)throw Error("Wrong stock");
    return answers;
  },async clean(){
    await store.runTransaction(async tx=>{
      const [marker,...commands]=await tx.getAll(root,...rows.map(r=>r.command));
      if(!marker.exists)return;
      if(marker.get("run")!==trial || commands.some(d=>d.exists&&d.get("trial")!==trial))throw Error("Ownership mismatch");
      for(const ref of refs)tx.delete(ref);
    });
    if((await store.getAll(...refs)).some(d=>d.exists) || (await root.listCollections()).length)throw Error("Cleanup incomplete");
  }};
}
module.exports={authenticate,fixture,newTrial:()=>"trial-"+randomUUID().replaceAll("-","")};
