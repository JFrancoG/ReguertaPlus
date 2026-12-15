"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const {createHash} = require("node:crypto");
const {createDevelopWorkbookReadiness} = require("../scripts/develop-coverage-workbook-readiness.cjs");
const {FILE, PARENT, OWNER} = require("../scripts/develop-original-writer-provider.cjs");
const {createShiftPlanningDigest: digest} = require("../lib/shift-planning-digest.js");

const projectId = "reguerta-9f27f";
const operationId = "acceptance-from-develop";
const projectionDigest = "shift-sheets:v1:sha256:" + "a".repeat(64);
const now = Date.parse("2026-11-25T00:01:00.000Z");
const date = new Date(now).toISOString();
const runtime = "runtime@example.test";
const owner = {permissionId: "owner", emailAddress: OWNER, me: true};
const globalList = (kind, resources = []) => ({kind, resources, total: resources.length, read:true, complete:true,
  exhausted:true, pages:1, unreachable:[]});
const ownerRole = {id: "owner", type: "user", role: "owner", emailAddress: OWNER};
function situation() {
  const drive = {mode: "owner", observedAt: date, metadata: {
    file: {id: FILE, parents: [PARENT], owners: [owner], version: "317", trashed: false,
      mimeType: "application/vnd.google-apps.spreadsheet"},
    parent: {id: PARENT, owners: [owner], trashed: false, mimeType: "application/vnd.google-apps.folder"},
    filePermissions: [ownerRole, {id:"runtime", role:"writer", type:"user", emailAddress:runtime},
      {id:"reader", role:"reader", type:"user", emailAddress:"reader@example.test"}],
    parentPermissions: [ownerRole]},
    sharing: {file: {id:FILE, version:"317", writersCanShare:true}, parent: {id:PARENT, writersCanShare:false}}};
  const cloud = {schemaVersion:1, kind:"develop-workbook-services-iam-inventory", projectId,
    observedAt:date, readOnly:true, releaseAllowed:false,
    workbookHash:createHash("sha256").update(FILE).digest("hex"),
    functions:{complete:true, missingWriterFunctions:[], resources:[
      {name:"handler", location:"eu", runtimeAccount:runtime, route:null, bookMatch:null, revision:"00001"},
      {name:"oldWriter", location:"eu",runtimeAccount:"reader@example.test",route:"legacy",bookMatch:true},
      {name:"unrelated",location:"eu",runtimeAccount:"other",route:null,bookMatch:null}]},
    identities:[{email:runtime,found:true,policy:{read:true},keys:{read:true}}],
    projectIam:{read:true,rolesUnread:[],etag:"iam01"},
    run:{globalPools:globalList("WorkerPoolList"),globalExecutions:globalList("ExecutionList"),servicesRead:true,regionsRead:true,serviceRegionsUnavailable:[],services:[],jobListing:[],regionCount:0},
    eventarc:{read:true,unreachable:[]},limitations:[]};
  const drain = {schemaVersion:1,environment:"develop",observedAt:date,projectId,workbookId:FILE,readOnly:true,
    knownApplied:[{operationId,projectionDigest}],observedPending:[],unresolved:[],historicalCompleteness:"complete"};
  const calls = {drive:0,cloud:0,drain:0};
  const connection = createDevelopWorkbookReadiness({nowMillis:()=>now,
    readOwnerMetadata:async()=>{calls.drive++; return drive;},
    readServicesIam:async()=>{calls.cloud++; return cloud;},
    readDevelopWorkbookDrain:async()=>{calls.drain++; return drain;}});
  return {drive, cloud, drain, calls, connection, inspect:()=>connection.inspect({operationId})};
}

test("owner and parent ACLs are joined to actual functions by identity and route", async () => {
  const {inspect} = situation();
  const report = await inspect();
  assert.deepEqual(report.blockers, []);
  assert.equal(report.releaseAllowed, false);
  assert.equal(report.sources.drive.principals.length,4);
  assert.deepEqual(report.cloudRoutes.map(({name,listedWriter})=>[name,listedWriter]),[["handler",true],["oldWriter",false]]);
  assert.match(report.topologyDigest,/^shift-planning:v1:sha256:/);
});

test("a captured receipt keeps its age, and a reader cannot attest the owner's file and folder", async () => {
  const {drive, inspect} = situation();
  drive.observedAt = new Date(now-2).toISOString();
  drive.mode = "reader";
  const result = await inspect();
  assert.deepEqual(result.blockers, ["drive:fresh-read-required","drive:owner-and-parent-required"]);
  assert.equal(result.topologyDigest, null);
});

test("a foreign workbook or cloud project invalidates that source while retaining the others", async () => {
  const {drive, cloud, inspect} = situation();
  drive.metadata.file.id = "foreign";
  cloud.projectId = "another";
  const report = await inspect();
  assert.deepEqual(report.blockers,["cloud:source-unavailable","drive:source-unavailable"]);
  assert.deepEqual(report.sources.drain.knownApplied.map(x=>x.operationId),[operationId]);
});

test("detect incomplete IAM, revisions, sharing authority and group membership independently", async () => {
  const {drive, cloud, inspect} = situation();
  delete drive.sharing.file.writersCanShare;
  drive.metadata.parentPermissions.push({id:"g",role:"writer",type:"group",emailAddress:"group@example.test"});
  cloud.projectIam.rolesUnread.push("aRole");
  cloud.run.services=[{name:"one",location:"eu",revisions:null}];
  assert.deepEqual((await inspect()).blockers,["cloud:unread-project-IAM-roles","cloud:unread-run-revisions-or-jobs",
    "drive:file:sharing-authority-unknown","drive:parent:non-individual-writer"]);
});

test("same book at the same version does not hide changed sharing, IAM or Run traffic", async () => {
  const {drive,cloud,inspect} = situation();
  const original = (await inspect()).topologyDigest;
  drive.sharing.file.writersCanShare = false;
  const restricted = (await inspect()).topologyDigest;
  assert.notEqual(restricted, original);
  cloud.projectIam.etag = "iam02";
  const iam = (await inspect()).topologyDigest;
  assert.notEqual(iam,restricted);
  cloud.run.services.push({name:"one",location:"eu",revisions:["00002"]});
  assert.notEqual((await inspect()).topologyDigest,iam);
});

test("registered pending work and inconclusive history remain separate from the applied acceptance", async () => {
  const {drain,inspect} = situation();
  drain.observedPending.push({source:"planning",kind:"still-in-flight",count:1});
  drain.unresolved.push({source:"legacy",reason:"missing-provider-receipt"});
  drain.historicalCompleteness="unknown";
  const report=await inspect();
  assert.deepEqual(report.blockers,["drain:pending-submissions","drain:unresolved-submissions"]);
  assert.deepEqual(report.sources.drain.knownApplied,drain.knownApplied);
});

function install(f, receipt) {
  return f.connection.connectProviders({operator:{
    firestore:{projectId,databaseId:"(default)"},
    settings:{SHIFT_SHEETS_ALIASES_DEVELOP:"[]",SHEETS_SPREADSHEET_ID_DEVELOP:FILE},
    sheets:{get(){}},files:{get(){}},
  }, retained:{readRetainedWriter:receipt,readOwnerAgreement(){},restoreGeneration(){}}});
}

test("one fresh observation for concurrent native controls, with independent retention bound to actual inventory", async () => {
  const f = situation();
  const digestBefore = (await f.inspect()).topologyDigest;
  const scope = {operationId, projectionDigest};
  const request = {scope,generation:"g1",requestedAtMillis:now};
  const makeReceipt = (key) => ({binding:{scopeDigest:digest(scope),generation:"g1",writerId:key,topologyDigest:digestBefore},
    control:{writerId:key,controlDigest:digest("actual-native-hold")}});
  const provider = install(f,async (_,key)=>makeReceipt(key));
  const first = await Promise.all(["one","two"].map(id=>provider.readRetainedWriter(request,id)));
  assert.equal(first.length,2);
  assert.deepEqual(f.calls,{drive:2,cloud:2,drain:2}); // one baseline plus one shared challenge
  assert.notEqual(first[0].controlDigest,first[1].controlDigest);
  assert.notEqual(first[0].controlDigest, makeReceipt("one").control.controlDigest);
  f.drive.sharing.file.writersCanShare = false;
  await assert.rejects(provider.readRetainedWriter({...request},"one"), {code:"held_writer_inventory_changed"});
  assert.deepEqual(f.calls,{drive:3,cloud:3,drain:3});
});

test("incomplete history, a different projection and missing actual holds each prevent controller admission", async () => {
  const f=situation();
  const request={scope:{operationId,projectionDigest},generation:"g1",requestedAtMillis:now};
  const actual=install(f,async()=>({}));
  f.drain.historicalCompleteness="unknown";
  await assert.rejects(actual.readRetainedWriter(request,"any"), /live_writer_inventory_incomplete/);
  f.drain.historicalCompleteness="complete";
  f.drain.knownApplied[0].projectionDigest="different";
  await assert.rejects(actual.readRetainedWriter({...request},"any"),{code:"applied_projection_changed"});
  f.drain.knownApplied[0].projectionDigest=projectionDigest;
  await assert.rejects(actual.readRetainedWriter({...request},"any"),{code:"held_writer_inventory_changed"});
});

test("a complete authenticated global Run census covers refused regional lists and identifies additional writers", async () => {
  const {cloud, inspect} = situation();
  const {run} = cloud;
  run.serviceCount = 1;
  run.serviceRegionsUnavailable = [{read:false,location:"region-b"}];
  run.jobListing = [{read:false,location:"region-b"}];
  run.regionCount = 1;
  const service = {name:"service1",location:"region-a",runtimeAccount:runtime};
  run.services = [{...service,revisions:[]}];
  run.globalServices = globalList("ServiceList",[service]);
  run.globalJobs = globalList("JobList");
  run.servicesAgreement = {allV2NamesInV1:true,matchedIdentity:true,verifiedV2Count:1,verifiedV1Count:1,supplementalRevisionsUnavailable:[]};
  assert.deepEqual((await inspect()).preparationFindings,[]);
  run.globalServices.resources.push({...service,name:"another-writer"});
  run.globalServices.total++;
  assert.ok((await inspect()).preparationFindings.includes("cloud:unread-run-revisions-or-jobs"));
  run.globalServices.resources.pop();
  run.globalServices.total--;
  run.globalJobs.unreachable.push("region-b");
  assert.ok((await inspect()).preparationFindings.includes("cloud:unread-run-revisions-or-jobs"));
});
