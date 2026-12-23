"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const {done, verify, eligible} = require("./check.cjs");
const {buildMemberDirectoryDocument} = require("./member-directory.js");
const source = {displayName: "Example", isActive: true, roles: ["member","producer"],
  ecoCommitment: {mode: "biweekly", parity: "par"}, producerParity: "impar"};
const row = buildMemberDirectoryDocument("demo", source);
const snap = (value, version = 1) => ({
  ref: {path: "production/plus-collections/users/demo"}, exists: !!value, data: () => value,
  updateTime: {version, isEqual: other => version === other.version},
});
const event = value => ({data: {after: snap(value)}, params: {memberId: "demo"}});
const check = (value, profile) => verify(event(value), () => [snap(value), snap(profile)], () => {});
test("projection, late sync and unchanged visible data", async () => {
  let n = 0;
  assert.equal(await verify(event(source), () => [snap(source),snap(++n === 3 ? row : null)], () => {}),"OK");
  assert.equal(n,3);
  assert.equal(await check({...source,private: true},row),"OK");
});
test("parity, unexpected fields and missing documents",async () => {
  for (const profile of [null, {...row, producerParity:"even"}, {...row,ecoCommitment:{}}, {...row,email:"test"}])
    assert.equal(await check(source,profile),"REVIEW");
  assert.equal(await check({isActive:true},null),"REVIEW");
});
test("deactivation and deletion",async () => {
  for (const value of [undefined, {...source,isActive:false}]) {
    assert.equal(await check(value,undefined),"OK");
    assert.equal(await check(value,row),"REVIEW");
  }
});
test("superseded, unreadable and wrong environment",async () => {
  assert.equal(await verify(event(source),()=>[snap(source,2),snap(row)],()=>{}),"REVIEW");
  assert.equal(await verify(event(source),()=>{throw Error();},()=>{}),"REVIEW");
  const dev=event(source);
  dev.data.after.ref.path="develop/plus-collections/users/demo";
  let reads=0;
  assert.equal(await verify(dev,()=>{reads++;},()=>{}),"REVIEW");
  assert.equal(reads,0);
});
test("a previous result suppresses further checks, including after paging",async () => {
  assert.equal(await done(async q=>q.pageToken?{entries:[{}]}:{nextPageToken:"next"},1),true);
  assert.equal(await done(async()=>({}),1),false);
  await assert.rejects(done(async()=>({nextPageToken:"more"}),1));
});
test("window excludes past and expired events",()=>{
  const ts=100000;
  assert(eligible(ts,ts,new Date(ts).toISOString()));
  assert(!eligible(ts,ts,new Date(ts-1).toISOString()));
  assert(!eligible(ts,ts+28*86400000,new Date(ts).toISOString()));
});
test("email filters cannot match the other outcome or a different service", () => {
  const {policy} = require("./alerts.cjs");
  for (const ok of [true,false]) {
    const p = policy("channel",ok);
    const filter = p.conditions[0].conditionMatchedLog.filter;
    assert.ok(filter.includes('resource.labels.service_name="verifynextmemberdirectoryproduction"'));
    assert.ok(filter.includes(ok ? 'directoryResult="OK"' : 'directoryResult="REVIEW"'));
    assert.deepEqual(p.notificationChannels,["channel"]);
    assert.doesNotMatch(p.documentation.content,/memberId|displayName|@/);
  }
});
