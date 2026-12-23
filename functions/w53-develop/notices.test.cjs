"use strict";
const {test}=require("node:test");
const assert=require("node:assert/strict");
const {escalation,due,pending,document,schedule}=require("./notices.cjs");
const {policy}=require("./notices-policy.cjs");
const {rehearsal}=require("./report/report.cjs");
const {cases}=require("./report/followup.cjs");
const data=rehearsal(true);
const list=cases(data);
const id=list[0].id;
const doc=document.replace("{reviewId}",id);
function event(before,after,path=doc) {
  return {params:{reviewId:id},data:{before:{data:()=>before},
    after:{exists:!!after,ref:{path},data:()=>after}}};
}
test("escalation excludes training, history, deletions and edits without a transition",()=>{
  const row={state:"escalated",version:1,revision:"a",note:"private",owner:"private"};
  assert.deepEqual(escalation(event(undefined,row)),{reviewNotice:"ESCALATED"});
  for(const path of [doc.replace("reviews","demoReviews"),doc+"/history/1",doc.replace("develop","production")]){
    assert.equal(escalation(event(undefined,row,path)),undefined);
  }
  assert.equal(escalation(event(row,null)),undefined);
  assert.equal(escalation(event(row,{...row,version:2,note:"next"})),undefined);
  assert.equal(escalation(event(row,{...row,state:"clarified",version:2})),undefined);
  for(const prev of [{...row,state:"pending"},{...row,state:"clarified"},{...row,revision:"old"}]){
    assert.deepEqual(escalation(event(prev,{...row,version:2})),{reviewNotice:"ESCALATED"});
  }
});
test("Madrid January 2027 only, retries within one hour",()=>{
  const hour=Number(schedule.split(" ")[1]);
  for(const [day,week] of [[4,53],[11,1],[18,2]]) {
    const ms=Date.UTC(2027,0,day,hour-1);
    for(const delta of [0,300000,3599999]) assert.equal(due(new Date(ms).toISOString(),ms+delta),week);
    for(const delta of [-1,3600000]) assert.equal(due(new Date(ms).toISOString(),ms+delta),undefined);
    for(const delta of [60000,3600000,86400000,365*86400000]) assert.equal(due(new Date(ms+delta).toISOString(),ms+delta),undefined);
  }
});
test("weekly review includes shared stock, ignores clarified, reopens stale, excludes other weeks",()=>{
  const saved=new Map(list.map(c=>[c.id,{revision:c.revision,state:"clarified"}]));
  for(const [week,total] of [[53,4],[1,10],[2,9]]){
    assert.equal(pending(data,saved,week),undefined);
    assert.deepEqual(pending(data,new Map(),week),{reviewNotice:"UNRESOLVED",week,pending:total,escalated:0});
  }
  saved.get(list.find(c=>c.item.week===1).id).revision="old";
  saved.get(list.find(c=>c.item.product).id).state="escalated";
  assert.deepEqual(pending(data,saved,1),{reviewNotice:"UNRESOLVED",week:1,pending:1,escalated:1});
  assert.equal(pending(data,saved,2).pending,0);
});
test("test policies cannot match real signals",()=>{
  for(const k of ["ESCALATED","UNRESOLVED"]){
    const channel=["projects/reguerta-9f27f/notificationChannels/1"];
    const live=policy(k,channel),demo=policy(k,channel,true);
    assert.ok(live.conditions[0].conditionMatchedLog.filter.includes('="'+k+'"'));
    assert.ok(demo.conditions[0].conditionMatchedLog.filter.includes('="TEST_'+k+'"'));
    assert.match(demo.documentation.content,/mode=demo/);
    assert.match(live.documentation.content,/mode=live/);
    assert.throws(()=>policy(k,[]));
  }
});
test("emulator follows persisted handover and the alert payload omits private fields",
  {skip:!/^127\.0\.0\.1:\d+$/.test(process.env.FIRESTORE_EMULATOR_HOST || "")},async t=>{
    const {Firestore}=require("@google-cloud/firestore");
    const {project}=require("./audit.cjs");
    const {saveReview,loadReviews}=require("./report/followup.cjs");
    const local=new Firestore({projectId:"demo-notices-"+Date.now()});
    t.after(()=>local.terminate());
    const db={projectId:project,doc:p=>local.doc(p),getAll:(...a)=>local.getAll(...a),
      runTransaction:(...a)=>local.runTransaction(...a)};
    const example={...data,demo:false,entries:data.entries.filter(r=>r.id==="VACIO-01"),balances:[]};
    const current=cases(example)[0];
    const ref=local.doc(document.replace("{reviewId}",current.id));
    const evaluate=async()=>pending(example,await loadReviews(db,"live",example),1);
    assert.equal((await evaluate()).pending,1);
    let version=0;
    for (const state of ["pending","escalated","escalated","clarified","escalated"]) {
      const before=await ref.get();
      const body={mode:"live",id:current.id,revision:current.revision,version,state,owner:"Turno ficticio",note:"Privado "+version};
      const result=await saveReview(db,{uid:"test"},async()=>true,async()=>example,"live",body);
      assert.equal(result.code,200);
      const after=await ref.get();
      const signal=escalation({params:{reviewId:current.id},data:{before,after}});
      assert.deepEqual(signal,[1,4].includes(version)?{reviewNotice:"ESCALATED"}:undefined);
      if (state==="clarified") assert.equal(await evaluate(),undefined);
      else assert.equal((await evaluate())[state],1);
      version++;
    }
    assert.equal((await ref.collection("history").get()).size,5);
    assert.equal((await local.collection("develop/w53Audit2026/demoReviews").get()).size,0);
  });
