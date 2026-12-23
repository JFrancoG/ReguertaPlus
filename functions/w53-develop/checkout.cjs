"use strict";
const {isDeepStrictEqual:same}=require("node:util");
const {queue}=require("./reserve.cjs");
const project="reguerta-9f27f", cycle="2027-W01", base="develop/w53Audit2026/";
const invalid=()=>({status:403});
const pending={status:202,body:{outcome:"pending"}};
const identifier=x=>typeof x==="string" && /^[a-zA-Z0-9_-]{1,100}$/.test(x);

// These are closed, server-provisioned trials. Never take prices or a recipe from a phone.
const apple=[{product:"newfarmapple",units:1}];
const basket=[...apple,{product:"w01pear",units:2},{product:"w01basket",units:1}];
const subtotals=[250,250,1200];
const recipe="w01-pickup-v1", waiverRecipe="w01-waiver-v1";

// The server-created marker is the only authority for trial membership and
// the canonical header. A local cart id is bound once per participant.
function checkout(db,auth,bearer,body){
  return resolveCart(db,auth,bearer,body,false);
}

// The route selects the operation. Clients cannot opt into writes via the body.
function lookup(db,auth,bearer,body){
  return resolveCart(db,auth,bearer,body,true);
}

async function resolveCart(db,auth,bearer,body,readOnly){
  const local=db.projectId==="demo-w53-review" &&
    process.env.FIRESTORE_EMULATOR_HOST==="127.0.0.1:53276" &&
    process.env.FIREBASE_AUTH_EMULATOR_HOST==="127.0.0.1:53277";
  if(!local && db.projectId!==project)throw Error("Wrong project");
  const multi=!readOnly && body?.cart!==undefined;
  const keys=readOnly?"cartId,trial":multi?"cart,cartId,eco,trial":"cartId,product,trial,units";
  if(!body || Object.keys(body).sort().join()!==keys ||
     !identifier(body.cartId) || typeof body.trial!=="string" || !/^trial-[a-f0-9]{32}$/.test(body.trial) ||
     (!readOnly && (multi ? !same(body.cart,basket) || !["pickup","no_pickup"].includes(body.eco) :
       body.product!=="newfarmapple" || body.units!==1)))return {status:400};
  const token=/^Bearer ([\w.\-]+)$/.exec(bearer)?.[1];
  if(!token || token.length>8192)return {status:401};
  let user;
  try {user=await auth.verifyIdToken(token,true);} catch {return {status:401};}
  if(!identifier(user.uid) || user.aud!==db.projectId || user.firebase?.sign_in_provider!=="password" ||
     !Number.isSafeInteger(user.auth_time) || user.auth_time<Date.now()/1000-1800)return invalid();
  const {trial,cartId}=body;

  const root=db.doc(base+"checkoutTrials/"+trial);
  return db.runTransaction(async tx=>{
    const marker=await tx.get(root);
    const scenario=marker.get("recipe");
    const waiver=scenario===waiverRecipe;
    const isBasket=scenario===recipe || waiver;
    const eco=waiver?"no_pickup":"pickup";
    if(!readOnly && multi && body.eco!==eco)return {status:400};
    if((scenario!==undefined && !isBasket) || (!readOnly && isBasket!==multi))return invalid();
    const cart=isBasket?basket:apple;
    const actors=marker.get("admission");
    const expires=marker.get("expiresMs");
    if(marker.get("run")!==trial || !Number.isSafeInteger(expires) || (!readOnly && expires<=Date.now()) ||
       expires>marker.createTime.toMillis()+1800000 || !actors)return invalid();
    const device=["ios","android"].find(d=>actors[d]?.uid===user.uid);
    if(!device)return invalid();
    const {uid,buyer,orderId}=actors[device];
    if(!identifier(orderId) || buyer!=="buyer"+device)return invalid();
    const ref=k=>db.doc(root.path+"/"+k);
    const requestId=trial+"-"+device;
    const [header,link,member,command,result]=await tx.getAll(
      ref("develop/collections/orders/"+orderId),ref("develop/plus-collections/authLinks/"+uid),
      ref("develop/plus-collections/users/"+buyer),db.doc(queue+requestId),ref(base+"checkoutResults/"+orderId));
    if(header.get("userId")!==buyer || header.get("weekKey")!==cycle || header.get("week")!==1 ||
       link.get("memberId")!==buyer || member.get("authUid")!==uid || member.get("isActive")!==true ||
       !Array.isArray(member.get("roles")) || !member.get("roles").includes("member"))return invalid();
    const headerVersion=header.updateTime;
    if(!command.exists){
      if(result.exists)return {status:409};
      if(readOnly)return {status:404};
      tx.create(command.ref,{trial,cartId,buyer,uid,orderId,cycle,headerVersion,cart,...(waiver?{eco}:{})});
      return pending;
    }
    // Only immutable commands admitted during the original window are recoverable.
    if(readOnly && (command.createTime.toMillis()>=expires ||
       !command.updateTime.isEqual(command.createTime)))return {status:409};
    const c=command.data();
    if(c.eco!==(waiver?eco:undefined) || c.cartId!==cartId || c.uid!==uid || c.buyer!==buyer || c.trial!==trial || c.orderId!==orderId ||
       c.cycle!==cycle || !headerVersion.isEqual(c.headerVersion) || !same(c.cart,cart))return {status:409};
    if(!result.exists)return pending;
    if(readOnly && !result.updateTime.isEqual(result.createTime))return {status:409};
    const r=result.data();
    if(r.requestId!==requestId || r.cycle!==cycle || r.orderId!==orderId || r.buyer!==buyer ||
       !headerVersion.isEqual(r.headerVersion) || !["accepted","sold-out"].includes(r.outcome))return {status:409};
    const lines=await tx.get(db.collection(root.path+"/develop/collections/orderLines")
      .where("orderId","==",orderId).limit(cart.length+1));
    const receipt=await tx.get(ref(base+"checkoutRejections/"+orderId));
    const ok=r.outcome==="accepted";
    const original=d=>d?.exists && d.createTime.isEqual(result.createTime) &&
      d.updateTime.isEqual(d.createTime) && d.get("orderId")===orderId;
    if(lines.size!==(ok?cart.length:0) || receipt.exists===ok)return {status:409};
    if(ok){
      for(const [index,row] of cart.entries()){
        const line=lines.docs.find(d=>d.id==="reserved-"+orderId+"-"+index);
        const option=waiver && row.product==="w01basket"?eco:undefined;
        if(line?.get("ecoBasketOptionAtOrder")!==option)return {status:409};
        if(!original(line) || line.get("productId")!==row.product || line.get("quantity")!==row.units ||
           line.get("userId")!==buyer || line.get("weekKey")!==cycle ||
           line.get("subtotal")!==subtotals[index]/100)return {status:409};
      }
    }else if(!original(receipt) || receipt.get("buyer")!==buyer || receipt.get("outcome")!=="sold-out" ||
      receipt.get("scope")!=="whole-order" || !headerVersion.isEqual(receipt.get("headerVersion")))return {status:409};
    const response={trial,cartId,buyer,cycle,outcome:r.outcome};
    if(isBasket)Object.assign(response,{recipe:scenario,eco,totalCents:ok?"1700":"0"});
    return {status:200,body:response};
  },readOnly?{readOnly:true}:undefined);
}
module.exports={checkout,lookup};
