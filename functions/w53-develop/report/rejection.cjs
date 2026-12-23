"use strict";

// Only a trusted, immutable receipt for this exact empty W01 draft is evidence.
// Callers supply server snapshots or the isolated training fixtures below.
function soldOut(h, request, result, Timestamp) {
  const buyer = h.get("userId");
  if (!buyer || h.get("week") !== 1 || h.get("weekKey") !== "2027-W01") return false;
  if (!request.exists || !result.exists) return false;
  const q = request.data(), r = result.data();
  if (r.outcome !== "sold-out" || r.line !== null || r.cycle !== "2027-W01" ||
      r.orderId !== h.id || r.buyer !== buyer || q.buyer !== buyer ||
      q.product !== "newfarmapple" || q.units !== 1 || Object.keys(q).length !== 3 ||
      !(r.headerVersion instanceof Timestamp) || !(r.commandCreated instanceof Timestamp) ||
      !(r.at instanceof Timestamp) || !h.updateTime.isEqual(r.headerVersion) || !request.createTime.isEqual(r.commandCreated) ||
      !result.createTime.isEqual(result.updateTime)) return false;
  // Server timestamp records request time in ms. Commit metadata has
  // finer precision and may come later. Version checks above stay exact.
  if (r.at.toMillis() < Math.floor(request.createTime.toMillis()) ||
      r.at.toMillis() > result.createTime.toMillis()) return false;
  return true;
}

function trainingEvidence(orderId,order) {
  const {Timestamp} = require("@google-cloud/firestore");
  const version = Timestamp.fromMillis(order.updated);
  const created = Timestamp.fromMillis(order.updated+1000);
  const at = Timestamp.fromMillis(order.updated+2000);
  const buyer = order.userId;
  return {
    request:{exists:true,createTime:created,data:()=>({buyer,product:"newfarmapple",units:1})},
    result:{exists:true,createTime:at,updateTime:at,data:()=>({
      cycle:"2027-W01",orderId,buyer,outcome:"sold-out",line:null,
      headerVersion:version,commandCreated:created,at,
    })},
  };
}

function classifyTraining(data,evidence) {
  const {Timestamp} = require("@google-cloud/firestore");
  const rejected = [];
  const orders = new Map(data.orders);
  for (const [id,{request,result}] of evidence) {
    const order = orders.get(id);
    if (!order || [...data.lines.values()].some(row=>row.orderId===id)) continue;
    if ([...data.orders.values()].some(other=>other!==order && other.week===1 &&
        other.userId===order.userId)) continue;
    const h = {id,get:k=>order[k],updateTime:Timestamp.fromMillis(order.updated)};
    if (!soldOut(h,request,result,Timestamp)) continue;
    rejected.push(id);
    orders.delete(id);
  }
  return {orders,rejected};
}
module.exports = {soldOut,trainingEvidence,classifyTraining};
