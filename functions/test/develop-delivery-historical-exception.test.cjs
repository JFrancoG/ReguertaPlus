"use strict";

const {test} = require("node:test");
const assert = require("node:assert/strict");
const {readFileSync} = require("node:fs");
const {dirname, resolve} = require("node:path");
const {generateKeyPairSync, sign} = require("node:crypto");
const {assertPacket, createDevelopDeliveryExceptionFence, heldRecord, executionPath,
  protocol, reviewedPacketDigest, verifyExceptionReadiness, verifyExecution} =
  require("../scripts/develop-delivery-historical-exception.cjs");
const {canonicalShiftPlanningJson, createShiftPlanningDigest: digest} = require("../lib/shift-planning-digest.js");

test("the public entry rejects any other incident before accessing Firebase, Drive or an execution decision", () => {
  const other = {protocol, projectId:"reguerta-9f27f", environment:"develop", caseRevision:4,
    actorId:"a", operationId:"o", caseId:"c", recoveryId:"r", workbookId:"w",
    submissionDigest:digest("two rows"),effectsDigest:digest("four recipients"),projectionDigest:digest("marker")};
  for (const check of [() => assertPacket(other), () => executionPath(other),
    () => verifyExceptionReadiness(other, null),
    () => verifyExecution({packet:other}), () => createDevelopDeliveryExceptionFence({packet:other}),
    () => heldRecord({packet:other})]) {
    assert.throws(check, {code:"delivery_exception_packet_mismatch"});
  }
});

const reasons = [
  {source:"pre-instrumentation",reason:"provider-outcomes-and-workbook-targets-not-recorded-for-all-submitted-external-writes"},
  {source:"retired-runtime",reason:"retired-containers-do-not-establish-terminal-state-of-requests-previously-submitted-to-providers"},
];
// Optional local incident fixture contains private member/operation IDs. The
// same production fingerprint is required even with in-memory provider doubles.
const file = process.env.HU084_EXCEPTION_PRIVATE_PACKET;
if (file) {
  const packet = assertPacket(JSON.parse(readFileSync(file, "utf8")));
  const originalReport = process.env.HU084_EXCEPTION_PRIVATE_READINESS ||
    resolve(dirname(file), "..", "disponibilidad-1795561784433.json");
  const originalApplied = JSON.parse(readFileSync(originalReport, "utf8")).report.sources.drain.knownApplied;
  const start = Date.parse("2026-11-25T08:00:00Z");
  const window = 30 * 60_000;
  const date = new Date(start).toISOString();
  const keys = generateKeyPairSync("ed25519");
  function fixture() {
    let now = start;
    const scope = Object.fromEntries(["environment","workbookId","operationId","caseId","caseRevision",
      "actorId","recoveryId","effectsDigest","submissionDigest","projectionDigest"].map(k => [k, packet[k]]));
    Object.assign(scope,{writeEpoch:2,stateRevision:2,sourceDigest:digest("source"),
      evidenceDigest:digest("evidence"),authorityDigest:digest("authority"),
      requestDigest:"shift-sheets:v1:sha256:"+"c".repeat(64)});
    const payload = {protocol,packetDigest:reviewedPacketDigest,scopeDigest:digest(scope),generation:"generation-a",
      issuedAtMillis:start-1000,expiresAtMillis:start+window,acceptedHistoricalRisk:true,
      administratorsKeepControls:true,ownerKeepsRestriction:true};
    const signPayload = (p) => ({payload:p,signature:sign(null,Buffer.from(canonicalShiftPlanningJson(p)),keys.privateKey).toString("base64")});
    const approval = signPayload(payload);
    const record = heldRecord({packet,scope,approval,generation:payload.generation,lockedVersion:"318",
      restrictionDigest:digest("actual generation, etag and reason")});
    const native = {workbookId:scope.workbookId,generation:record.generation,version:record.lockedVersion,
      scopeDigest:record.scopeDigest,restrictionDigest:record.restrictionDigest,readOnly:true,ownerRestricted:true};
    const report = {environment:"develop",projectId:packet.projectId,operationId:scope.operationId,
      workbookId:packet.workbookId,topologyDigest:packet.topologyDigest,blockers:["drain:unresolved-submissions"],
      startedAt:date,observedAt:date,readOnly:true,releaseAllowed:false,sources:{
        drive:{version:"318",ownerView:true,observedAt:date},cloud:{observedAt:date},
        drain:{historicalCompleteness:"unknown",unresolved:structuredClone(reasons),observedAt:date,observedPending:[],
          knownApplied:structuredClone(originalApplied)} }};
    let holdRev=1,authRev=1;
    function snapshot(value,revision) {
      const server=now;
      const data=structuredClone(value);
      return {exists:true,readTime:{toMillis:()=>server},updateTime:{rev:revision,isEqual:(other)=>revision===other.rev},
        get:(key)=>data[key],data:()=>data};
    }
    const read=async()=>[snapshot(record,holdRev),snapshot(approval,authRev)];
    const callCounts={drive:0,report:0};
    const settings = {packet,publicKey:keys.publicKey,nowMillis:()=>now,
      firestore:{databaseId:"(default)",projectId:"reguerta-9f27f",doc:(s)=>s,getAll:read},
      readiness:{inspect:async()=>{callCounts.report++;return report;}},
      drive:{observeHeld:async()=>{callCounts.drive++;return native;}}};
    if (process.env.FIRESTORE_EMULATOR_HOST==="127.0.0.1:8798" && process.env.GCLOUD_PROJECT==="demo-reguerta-hu084-coverage") {
      settings.firestore.projectId=process.env.GCLOUD_PROJECT;
    }
    const execute = (body) => createDevelopDeliveryExceptionFence(settings).withFence(scope,body);
    const image = {workbookRevision:"318",workbookDigest:scope.projectionDigest};
    return {scope,packet,report,record,native,approval,settings,payload,signPayload,execute,image,tx:{getAll:read},callCounts,
      setTime:value=>{now=value;},changeRecord:()=>holdRev++,changeApproval:()=>authRev++};
  }

  test("the sealed real incident accepts only its exact actor, revision, recovery and immutable original data", () => {
    const f=fixture();
    for (const key of ["operationId","actorId","caseId","caseRevision","submissionDigest","projectionDigest",
      "recoveryId","topologyDigest","evidenceSetDigest","effectsDigest","environment","workbookId"]) {
      assert.throws(()=>assertPacket({...f.packet,[key]:"different"}),{code:"delivery_exception_packet_mismatch"});
    }
    assert.equal(digest(f.packet),reviewedPacketDigest);
    assert.ok(executionPath(f.packet).endsWith("/workbookExceptionExecutions/"+f.packet.recoveryId));
  });

  test("the private app entry binds preparation and replay to the original operation, even before the book is read", async () => {
    const {runDevelopCoverageAcceptanceOperator: run} = require("../lib/shift-coverage-acceptance-operator.js");
    for (const mode of ["prepare", "reconcile"]) {
      const input={historicalException:{packet},get firestore(){ throw Error("unnecessary external access"); }};
      for (const command of [{mode,operationId:"other",recoveryId:packet.recoveryId},
        {mode,operationId:packet.operationId,recoveryId:"other"}]) {
        await assert.rejects(run(input,"",command),{code:"coverage_reconciliation_exception_scope_changed"});
      }
      await assert.rejects(run({historicalException:{packet},controller:{}}, "", {mode}),
        {code:"coverage_reconciliation_installation_conflict"});
    }
  });

  test("a preparation, forged signature, missing co-operation, different actor and invalid time do not authorize execution", () => {
    const f=fixture(),verify=(a,n=start)=>verifyExecution({packet,scope:f.scope,approval:a,publicKey:keys.publicKey,nowMillis:n});
    assert.equal(verify(f.approval).scopeDigest,digest(f.scope));
    for (const a of [null,{payload:f.payload,signature:"unverified"},f.signPayload({...f.payload,ownerKeepsRestriction:false}),
      f.signPayload({...f.payload,administratorsKeepControls:false}),f.signPayload({...f.payload,acceptedHistoricalRisk:false}),
      f.signPayload({...f.payload,scopeDigest:digest("other")}),f.signPayload({...f.payload,issuedAtMillis:start+1}),
      f.signPayload({...f.payload,expiresAtMillis:start+65*60_000})]) assert.throws(()=>verify(a));
    assert.throws(()=>verify(f.approval,start+window));
    assert.throws(()=>verifyExecution({packet,scope:{...f.scope,recoveryId:"another"},approval:f.approval,publicKey:keys.publicKey,nowMillis:start}));
  });

  test("the actual two historical gaps stay unknown before and under the native lock", () => {
    const f=fixture();
    f.report.sources.drive.version="317";
    verifyExceptionReadiness(packet,f.report,{nowMillis:start});
    assert.throws(()=>verifyExceptionReadiness(packet,f.report,{lockedVersion:"317",nowMillis:start}));
    f.report.sources.drive.version="318";
    verifyExceptionReadiness(packet,f.report,{lockedVersion:"318",nowMillis:start});
    assert.deepEqual(f.report.sources.drain.unresolved,reasons);
    assert.equal(f.report.sources.drain.historicalCompleteness,"unknown");
  });

  test("only the two original application identities are admitted, independent of order and poll time", () => {
    const {report}=fixture(), applied=report.sources.drain.knownApplied;
    assert.deepEqual(applied.map(v=>v.kind).sort(),["coverage-acceptance","migration-sheets-continuation"]);
    applied.reverse();
    applied.forEach(v=>{v.verifiedAt="2026-11-25T07:00:00.000Z";});
    const verify=()=>verifyExceptionReadiness(packet,report,{lockedVersion:"318",nowMillis:start});
    verify();
    applied.push({kind:"coverage-acceptance",operationId:"subsequent",projectionDigest:digest("additional")});
    assert.throws(verify,{code:"delivery_exception_projection_changed"});
    applied.pop();
    const saved=applied.pop();
    assert.throws(verify,{code:"delivery_exception_projection_changed"});
    applied.push({...saved,operationId:"replacement"});
    assert.throws(verify,{code:"delivery_exception_projection_changed"});
  });

  test("any new work, extra source, false historical zero, wrong projection or stale inventory still prevents release", () => {
    for(const change of [
      v=>v.sources.drain.observedPending.push({kind:"new",count:1}), v=>v.sources.drain.unresolved.push({source:"other",reason:"new"}),
      v=>v.sources.drain.historicalCompleteness="complete",v=>v.sources.drain.unresolved.pop(),
      v=>v.sources.drain.knownApplied[0].projectionDigest=digest("other"),
      v=>v.sources.drain.knownApplied.push(v.sources.drain.knownApplied[0]),
      v=>v.sources.drive.ownerView=false,v=>v.topologyDigest=digest("other"),
      v=>v.blockers.push("cloud:unread"),v=>v.sources.drain.observedAt=start-1,
    ]) {
      const f=fixture(); change(f.report);
      assert.throws(()=>verifyExceptionReadiness(packet,f.report,{lockedVersion:"318",nowMillis:start}));
    }
  });

  test("the gate audits the unresolved history and rechecks the native and transactional holds for the same image", async () => {
    const f=fixture();
    const audit=await f.execute(async held=>{
      await held.recheck(f.image); await held.assertHeldInTransaction(f.tx);
      return held.historicalException;
    });
    assert.deepEqual(f.callCounts,{drive:2,report:2});
    assert.equal(audit.historicalCompleteness,"unknown");
    assert.equal(audit.approvalDigest,digest(f.approval));
    assert.equal(audit.packetDigest,reviewedPacketDigest);
    assert.equal(audit.restrictionDigest,f.native.restrictionDigest);
    assert.equal(audit.generation,f.payload.generation);
    assert.equal(audit.lockedVersion,"318");
  });

  test("lost or replaced native restriction, wrong marker and changed file version stop the second check", async () => {
    for(const change of [f=>f.native.ownerRestricted=false,f=>f.native.readOnly=false,
      f=>f.native.generation="other",f=>f.native.version="319",f=>f.native.restrictionDigest=digest("another restriction"),
      f=>f.image.workbookDigest=digest("another marker"), f=>f.setTime(start+1)]) {
      const f=fixture();
      await assert.rejects(f.execute(async held=>{change(f);await held.recheck(f.image);await held.assertHeldInTransaction(f.tx);}));
    }
  });

  test("concurrent revocation, including an identical record recreated after checking, prevents the transaction", async () => {
    for(const change of [f=>f.changeRecord(),f=>f.changeApproval(),f=>f.record.state="revoked",
      f=>f.approval.signature="removed",f=>f.setTime(start+61_000)]) {
      const f=fixture();
      await assert.rejects(f.execute(async held=>{await held.recheck(f.image);change(f);await held.assertHeldInTransaction(f.tx);}));
    }
    const f=fixture();
    Object.assign(f.approval,f.signPayload({...f.payload,expiresAtMillis:start+60_000}));
    f.record.approvalDigest=digest(f.approval);
    await assert.rejects(f.execute(async held=>{await held.recheck(f.image);await held.assertHeldInTransaction(f.tx);}), {code:"delivery_exception_window_expired"});
    await assert.rejects(f.execute(async held=>{await held.assertHeldInTransaction(f.tx);}), {code:"delivery_exception_check_order"});
    await assert.rejects(f.execute(async()=>true));
  });
}
