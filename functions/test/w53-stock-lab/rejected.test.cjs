"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const {Timestamp} = require("@google-cloud/firestore");
const {rejected} = require("./rejected.cjs");

const time = Timestamp.fromMillis(1000);
const w = {key:"2027-W01",reservationOnly:true,receiptsOnly:true};
const receipt = {cycle:w.key,orderId:"one",outcome:"sold-out",line:null,buyer:"buyerios",
  headerVersion:time,commandCreated:time,at:time};
const q = {buyer:"buyerios",product:"newfarmapple",units:1};
const h = {id:"one",updateTime:time,get:key=>({userId:"buyerios",week:1})[key]};
const db = {doc:key=>key,collection:()=>({where:()=>({limit:()=>null})})};
async function run({result={},command={},window={},linked=false,headers=[h],missing=false}={}) {
  const tx = {
    getAll:async(...refs)=>{
      assert.deepEqual(refs,["w01Requests/one","w01Results/one"]);
      return [{exists:true,createTime:time,data:()=>({...q,...command})},
        {exists:!missing,createTime:time,updateTime:time,data:()=>({...receipt,...result})}];
    },
    get:async()=>({empty:!linked}),
  };
  return rejected(db,tx,{...w,...window},headers);
}
test("a single exact sold-out receipt explains an empty W01 draft",async()=>{
  assert.deepEqual(await run(),["one"]);
});
test("no suppression on stale, ambiguous, malformed or conflicting evidence",async()=>{
  for (const result of [{cycle:"2027-W02"},{orderId:"two"},{buyer:"buyerandroid"},
    {line:"reserved-one"},{headerVersion:Timestamp.fromMillis(2000)},{commandCreated:null},
    {at:"yesterday"},...["closed","review","accepted",undefined].map(outcome=>({outcome}))]) {
    assert.deepEqual(await run({result}),[]);
  }
  for (const input of [{missing:true},{linked:true},{window:{key:"2026-W53"}},
    {window:{key:"2027-W02"}},{window:{reservationOnly:false}},
    {headers:[h,{...h,id:"two"}]},{command:{units:2}},{command:{buyer:"buyerandroid"}},
    {command:{product:"other"}}]) assert.deepEqual(await run(input),[]);
});
test("informational rejections have no review form or reminder, including after filtering",()=>{
  const {pending} = require("../../w53-develop/notices.cjs");
  const {review} = require("../../w53-develop/report/review.cjs");
  const model = {entries:[],balances:[],demo:true,rejected:["one"]};
  assert.equal(pending(model,new Map(),1),undefined);
  assert.doesNotMatch(review(model),/<form|<article/);
  const entry = {id:"two",member:"Test",ref:"ref",lineCount:0,week:1,details:[],
    state:"check",closed:true,reasons:["emptyHeader"]};
  model.entries.push(entry);
  assert.equal(pending(model,new Map(),1).pending,1);
  assert.equal(pending(model,new Map(),2),undefined);
  assert.match(review(model),/Sin líneas al cierre/);
  assert.doesNotMatch(review(model,new Map(),true),/<form/);
});
