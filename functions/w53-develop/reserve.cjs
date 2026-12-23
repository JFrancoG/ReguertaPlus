"use strict";
const project="reguerta-9f27f";
const {recordShortage}=require("./checkout-rejection.cjs");
const {plan}=require("./ledger-plan.cjs");
const base="develop/w53Audit2026/";
const queue=base+"checkoutRequests/";
const cycle="2027-W01";
const end=Date.UTC(2027,0,10,23);
const day=86400000;
const start=end-7*day;
const id=x=>typeof x==="string" && /^[A-Za-z0-9_-]{1,100}$/.test(x);
const ms=value=>value?.toMillis?.();

// Only a trusted backend submits a complete, authenticated cart. There is
// no client-controlled path, stock value, verdict or live clock override.
async function processRequest(store,event) {
  const requestId=event.params.requestId;
  if(!id(requestId) || event.data?.ref.path!==queue+requestId ||
      !(store.projectId===project || (store.projectId==="demo-w53-review" &&
        process.env.FIRESTORE_EMULATOR_HOST==="127.0.0.1:53276"))) throw Error("Invalid checkout scope");
  return store.runTransaction(async tx=>{
    const command=await tx.get(store.doc(queue+requestId));
    if(!command.exists || !command.createTime.isEqual(command.updateTime) ||
       command.createTime.seconds!==event.data.createTime.seconds ||
       command.createTime.nanoseconds!==event.data.createTime.nanoseconds) return;
    const {trial,orderId,buyer,uid,cart,headerVersion}=command.data();
    if(command.get("cycle")!==cycle || ![orderId,buyer,uid].every(id) ||
       !Array.isArray(cart) || !cart.length || cart.length>30 ||
       !cart.every(row=>id(row?.product) && Number.isSafeInteger(row.units) && row.units>0) ||
       new Set(cart.map(row=>row.product)).size!==cart.length) return;
    const demo=trial!==undefined;
    if(demo && (typeof trial!=="string" || !/^trial-[a-f0-9]{32}$/.test(trial))) return;
    const root=demo?base+"checkoutTrials/"+trial+"/":"";
    const marker=demo?await tx.get(store.doc(root.slice(0,-1))):null;
    if(demo && marker.get("run")!==trial) return;
    // Only the private waiver recipe may bill a basket without allocating it.
    const waiver=marker?.get("recipe")==="w01-waiver-v1";
    if(command.get("eco")!==(waiver?"no_pickup":undefined))return;
    if(waiver && !require("node:util").isDeepStrictEqual(cart,[
      {product:"newfarmapple",units:1},{product:"w01pear",units:2},{product:"w01basket",units:1}]))return;
    const doc=k=>store.doc(root+k);
    const legacy="develop/collections/";
    const plus="develop/plus-collections/";
    const results=doc(base+"checkoutResults/"+orderId);
    const rejection=doc(base+"checkoutRejections/"+orderId);
    const [prior,evidence,gate,calendar,link,member,user,header]=await tx.getAll(results,rejection,
      doc(base+"checkoutWindows/"+cycle),doc(plus+"deliveryCalendar/"+cycle),
      doc(plus+"authLinks/"+uid),doc(plus+"users/"+buyer),doc(legacy+"users/"+buyer),
      doc(legacy+"orders/"+orderId));
    if(prior.exists || evidence.exists) return;
    const now=demo?end-day:Date.now();
    const open=ms(calendar.get("ordersOpenAt"));
    if(gate.get("enabled")!==true || gate.get("writer")!=="collections" ||
       gate.get("reservationOnly")!==true || gate.get("separateSupply")!==true ||
       ![end-4*day,end-2*day].includes(open) || ms(gate.get("start"))!==open ||
       ms(gate.get("end"))!==end || ms(calendar.get("ordersCloseAt"))!==end-1000 ||
       ms(calendar.get("deliveryDate"))!==open-2*day || ms(calendar.get("ordersBlockedDate"))!==open-day ||
       now<open || now>=end || (!demo && (ms(command.createTime)<open || ms(header.createTime)<open))) return;
    if(link.get("memberId")!==buyer || member.get("authUid")!==uid || member.get("isActive")!==true ||
       !Array.isArray(member.get("roles")) || !member.get("roles").includes("member") || !user.exists ||
       header.get("userId")!==buyer || header.get("week")!==1 || header.get("weekKey")!==cycle ||
       ![header.get("year"),header.get("isoYear")].every(y=>y==null || y===2027 || y==="2027") ||
       !headerVersion || !header.updateTime.isEqual(headerVersion)) return;
    const query=(name,field,value)=>store.collection(root+legacy+name).where(field,"==",value);
    const linked=await tx.get(query("orderLines","orderId",orderId).limit(1));
    const orders=await tx.get(query("orders","userId",buyer).limit(501));
    if(!linked.empty || orders.size>500 || orders.docs.some(d=>d.id!==orderId && d.get("week")===1 &&
       (d.get("weekKey")===cycle || ms(d.createTime)>=start))) return;
    const rows=await tx.get(query("orderLines","week",1).limit(2001));
    if(rows.size>2000) return;
    const writes=[];
    let shortage=false;
    for(const {product,units} of cart){
      const lineRef=doc(legacy+"orderLines/reserved-"+orderId+"-"+writes.length);
      const [item,state,existing]=await tx.getAll(doc(legacy+"products/"+product),
        doc(base+"balances/"+product),lineRef);
      const cents=Math.round(item.get("price")*100);
      if(existing.exists || item.get("available")!==true || item.get("w01Managed")!==true ||
         !id(item.get("userId")) || !Number.isSafeInteger(cents*units) || cents<=0 ||
         cents/100!==item.get("price") || state.get("cycle")!==cycle ||
         state.get("settled")!==item.get("stock")) return;
      const waived=waiver && product==="w01basket";
      if(waived && cents!==1200)return;
      const active=rows.docs.filter(d=>d.get("productId")===product &&
        !(waived && d.get("ecoBasketOptionAtOrder")==="no_pickup") &&
        (d.get("weekKey")===cycle || ms(d.createTime)>=start));
      if(active.some(d=>d.get("weekKey")!==cycle || !id(d.get("orderId")) ||
        !Number.isSafeInteger(d.get("quantity")) || d.get("quantity")<=0 || d.get("userId")===buyer) ||
        new Set(active.map(d=>d.get("orderId"))).size!==active.length) return;
      const restocks=await tx.get(store.collection(root+base+"restocks").where("productId","==",product).limit(501));
      if(restocks.size>500) return;
      const source={doc:item,status:"ok"};
      const baseline=plan(state,source,active,restocks.docs);
      if(baseline.error || baseline.entry) return;
      const line={userId:buyer,orderId,productId:product,week:1,weekKey:cycle,quantity:units,
        companyName:item.get("companyName") || item.get("userId"),subtotal:cents*units/100};
      if(waived){
        line.ecoBasketOptionAtOrder="no_pickup";
        writes.push({lineRef,line});
        continue;
      }
      const next=plan(state,source,[...active,{get:k=>line[k],data:()=>line}],restocks.docs);
      if(next.error==="shortage") shortage=true;
      else if(next.error || !next.entry) return;
      writes.push({lineRef,line,item,state,next});
    }
    if(!demo && Date.now()>=end) return;
    if(shortage) recordShortage(tx,rejection,header,buyer);
    else for(const {lineRef,line,item,state,next} of writes){
      tx.create(lineRef,line);
      if(!next)continue;
      tx.update(item.ref,{stock:next.result.settled});
      tx.update(state.ref,next.result);
      tx.create(state.ref.collection("movements").doc(String(next.entry.version)),next.entry);
    }
    tx.create(results,{cycle,requestId,orderId,buyer,headerVersion,outcome:shortage?"sold-out":"accepted"});
  });
}
module.exports={queue,processRequest};
