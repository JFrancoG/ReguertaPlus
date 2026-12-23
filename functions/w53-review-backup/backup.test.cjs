"use strict";
const {test}=require("node:test");
const assert=require("node:assert/strict");
const {check,slots,schedule,project}=require("./backup.cjs");
const {policy}=require("./policy.cjs");
const iso=t=>new Date(t).toISOString();
const clear={message:"Develop review clear"};
const unresolved={message:"Develop review reminder",reviewNotice:"UNRESOLVED",pending:0,escalated:1};
const entry=(s,payload,t=s.from)=>({timestamp:iso(t),jsonPayload:{week:s.week,...payload}});
const run=(s,request)=>check(request,s.from+301000,iso(s.from+300000));
for(const [i,s] of slots.entries()){
  test("W"+s.week+" checks the Madrid slot and accepts either completed result",async()=>{
    assert.equal(schedule,"5 10 4,11,18 1 *");
    assert.equal(s.week,[53,1,2][i]);
    assert.equal(s.from,Date.parse("2027-01-"+["04","11","18"][i]+"T10:00:00+01:00"));
    for(const payload of [clear,unresolved,{...unresolved,pending:4,escalated:0}]){
      let pages=0;
      const result=await run(s,async q=>{
        assert.deepEqual(q.resourceNames,["projects/"+project]);
        for(const text of ['resource.labels.service_name="remindw53reviewsdevelop"',
          'timestamp>="'+iso(s.from)+'"','timestamp<"'+iso(s.from+300000)+'"','jsonPayload.week='+s.week]) assert.ok(q.filter.includes(text));
        pages++;
        return q.pageToken?{entries:[entry(s,payload,s.from+299999)]}:{nextPageToken:"more"};
      });
      assert.equal(pages,2);
      assert.deepEqual(result,{week:s.week,reviewBackup:"SEEN"});
    }
  });
  test("W"+s.week+" excludes unrelated, test, failed and out-of-window entries",async()=>{
    const entries=[entry(s,clear,s.from-1),entry(s,clear,s.from+300000),
      entry(s,{...clear,week:42}),entry(s,{message:"Develop review unavailable"}),
      entry(s,{...unresolved,reviewNotice:"TEST_UNRESOLVED"}),entry(s,{...unresolved,escalated:0}),
      entry(s,{...unresolved,pending:-1}),entry(s,{})];
    for(const response of [{},{entries}])assert.equal((await run(s,async()=>response)).reviewBackup,"MISSING");
    assert.equal((await run(s,async()=>({entries:[...entries,entry(s,clear)]}))).reviewBackup,"SEEN");
  });
}
test("unreadable and incomplete queries are not a successful check",async()=>{
  for(const lookup of [async()=>{throw Error("denied")},async()=>({nextPageToken:"more"})]){
    assert.equal((await run(slots[0],lookup)).reviewBackup,"UNKNOWN");
  }
});
test("no early or repeated annual run and no live alert during manual rehearsal",async()=>{
  const due=slots[0].from+300000;
  for(const t of [due-1,due+60000,due+86400000,due+365*86400000]){
    assert.equal(await check(assert.fail,t,iso(t)),undefined);
  }
  assert.equal(await check(assert.fail,due-1,iso(due)),undefined);
  assert.equal(await check(assert.fail,due+43200000,iso(due)),undefined);
  const now=Date.parse("2026-12-19T10:00Z");
  for(const stamp of [iso(now),iso(due),iso(due+3659)]) {
    assert.equal((await check(async()=>({}),now,stamp)).reviewBackup,"TEST_MISSING");
  }
  for(const delta of [3659,59999]){
    assert.equal((await check(async()=>({}),due+delta,iso(due+delta))).reviewBackup,"MISSING");
  }
});
test("critical policy is distinct from rehearsal and scoped to backup",()=>{
  const channel="projects/reguerta-9f27f/notificationChannels/1";
  const live=policy(channel),test=policy(channel,true);
  assert.equal(live.severity,"CRITICAL");
  assert.deepEqual(live.notificationChannels,[channel]);
  const filter=live.conditions[0].conditionMatchedLog.filter;
  assert.ok(!filter.includes("TEST_"));
  for(const s of slots)assert.ok(filter.includes(iso(s.from+300000)));
  for(const key of ["MISSING","UNKNOWN","watchw53reviewsdevelop","firebase-schedule-watchW53ReviewsDevelop-europe-west1"])assert.ok(filter.includes(key));
  assert.ok(test.conditions[0].conditionMatchedLog.filter.includes("TEST_MISSING"));
});
