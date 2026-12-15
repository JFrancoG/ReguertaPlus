"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const {FILE, OWNER, PARENT} = require("../scripts/develop-original-writer-provider.cjs");
const {createShiftPlanningDigest:digest} = require("../lib/shift-planning-digest.js");
const {createDevelopAcceptanceDriveRestriction:create} =
  require("../scripts/develop-acceptance-drive-restriction.cjs");

const sheetsDigest = "shift-sheets:v1:sha256:" + "4".repeat(64);
const scope = {environment:"develop", workbookId:FILE, operationId:"test-accept", recoveryId:"test-release",
  caseId:"test-delivery", caseRevision:4, actorId:"test-admin", stateRevision:2, writeEpoch:2,
  authorityDigest:digest("auth"), submissionDigest:digest("submission"), effectsDigest:digest("effect"),
  sourceDigest:digest("source"), evidenceDigest:digest("evidence"), requestDigest:sheetsDigest, projectionDigest:sheetsDigest};
const generation = "fixture-1";

function fixture() {
  const owner = {emailAddress:OWNER, isAuthenticatedUser:true, permissionId:"test-owner"};
  const file = {id:FILE, mimeType:"application/vnd.google-apps.spreadsheet", parents:[{id:PARENT}],
    version:"317", etag:'"opaque-initial"', ownedByMe:true, isAppAuthorized:true, labels:{trashed:false},
    owners:[owner], capabilities:{canModifyOwnerContentRestriction:true, canRemoveContentRestriction:true},
    contentRestrictions:[]};
  const options = {patchError:null, loseReply:false, loseEdit:false, race:null, afterCommit:null,
    jump:1, bodyCount:0, fields:null};
  const bodies = [], headers = [];
  const response = () => ({status:200, data:structuredClone(file), headers:{etag:file.etag}});
  const advance = (count = 1) => {
    file.version = String(BigInt(file.version) + BigInt(count));
    file.etag = '"opaque-next-' + file.version + '"';
  };
  const files = {
    async get(params, config) {
      assert.equal(params.fileId, FILE);
      assert.ok(params.fields.includes("etag") && params.fields.includes("owners("));
      assert.equal(config.retry, false);
      options.fields = params.fields;
      return response();
    },
    async patch(params, config) {
      assert.equal(params.fileId, FILE);
      assert.equal(options.fields, params.fields);
      assert.equal(params.modifiedDateBehavior, "noChange");
      assert.equal(config.retry, false);
      assert.equal(config.maxRedirects, 0);
      const body = params.requestBody;
      bodies.push(structuredClone(body));
      headers.push(config.headers["If-Match"]);
      assert.deepEqual(Object.keys(body), ["contentRestrictions"]);
      if (options.race) {
        const op = options.race;
        options.race = null;
        op();
      }
      if (config.headers["If-Match"] !== file.etag) {
        throw {response:{status:412, data:{error:{errors:[{reason:"conditionNotMet"}]}}}};
      }
      if (options.patchError) throw options.patchError;
      const [r] = body.contentRestrictions;
      if (options.loseEdit) throw Error("before dispatch");
      file.contentRestrictions = r.readOnly ? [{...r, restrictionDate:"2026-11-25T00:00:00.000Z",
        type:"globalContentRestriction", restrictingUser:owner, systemRestricted:false}] : [];
      advance(options.jump);
      options.bodyCount++;
      if (options.loseReply) throw options.loseReply;
      const reply = response();
      options.afterCommit?.();
      return reply;
    },
  };
  const operator = create({files, scope, generation, baselineVersion:"317"});
  return {file, files, options, bodies, headers, operator, advance};
}

test("only two owner restrictions can be written; each update is conditional and independently reread",async()=>{
  const f=fixture(), before=await f.operator.inspect();
  const held=await f.operator.acquire(before);
  assert.equal(held.workbookRevision,"318"); assert.equal(held.version,held.workbookRevision);
  assert.equal(held.restrictionDigest,held.lockDigest);
  assert.deepEqual(await f.operator.observeHeld(scope,generation),held);
  assert.deepEqual(await f.operator.verify(held),held);
  assert.deepEqual(await f.operator.acquire(before),held);
  const cleared=await f.operator.release(held);
  assert.equal(cleared.version,"319"); assert.equal(cleared.workbookRevision,cleared.version);
  assert.equal(cleared.priorLockDigest,held.lockDigest);
  assert.equal(cleared.acknowledgement,"provider-response");
  const replay=await f.operator.release(held);
  assert.equal(replay.acknowledgement,"observed-next-version");
  assert.deepEqual(f.bodies,[{contentRestrictions:[{readOnly:true, ownerRestricted:true, reason:held.reason}]},
    {contentRestrictions:[{readOnly:false}]}]);
  assert.deepEqual(f.headers,[before.etag,held.etag]);
});

test("wrong account, misplaced file, unauthorized app or missing strong validator prevents any patch",async()=>{
  for (const change of [
    f=>{f.ownedByMe=false;}, f=>{f.owners[0].isAuthenticatedUser=false;}, f=>{f.owners[0].emailAddress="other";},
    f=>{f.parents=[{id:"wrong"}];}, f=>{f.isAppAuthorized=false;}, f=>{f.labels.trashed=true;},
    f=>{f.etag='W/"317"';}, f=>{delete f.etag;}, f=>{f.driveId="another";},
    f=>{f.capabilities.canModifyOwnerContentRestriction=false;}, f=>{f.version="318";},
  ]) {
    const f=fixture(); change(f.file); await assert.rejects(f.operator.inspect()); assert.equal(f.bodies.length,0);
  }
});

test("another file, environment, case revision, or generation cannot use the recovery operator",async()=>{
  const f=fixture();
  for(const changes of [{workbookId:"other"},{caseRevision:5},{environment:"production"}]){
    assert.throws(()=>create({files:f.files,scope:{...scope,...changes},generation,baselineVersion:"317"}));
  }
  const before=await f.operator.inspect(), held=await f.operator.acquire(before);
  await assert.rejects(f.operator.observeHeld({...scope,recoveryId:"different"},generation));
  await assert.rejects(f.operator.observeHeld(scope,"different"));
  const other=create({files:f.files,scope,generation:"another",baselineVersion:"317"});
  await assert.rejects(other.release(held),{code:"drive_restriction_receipt_mismatch"});
  await assert.rejects(other.inspect(),{code:"drive_restriction_foreign_or_changed"});
  assert.equal(f.options.bodyCount,1);
});

test("a provider denial stops the restriction update without retrying",async()=>{
  for(const phase of ["acquire","release"]){
    const f=fixture(), before=await f.operator.inspect();
    const held=phase==="release"?await f.operator.acquire(before):null;
    const previous=f.bodies.length, image=structuredClone(f.file);
    f.options.patchError={response:{status:403}};
    await assert.rejects(held?f.operator.release(held):f.operator.acquire(before),{code:"drive_restriction_patch_rejected"});
    assert.equal(f.bodies.length,previous+1);
    assert.deepEqual(f.file,image);
  }
});

test("a foreign restriction racing acquire or release is never overwritten",async()=>{
  for(const phase of ["acquire","release"]){
    const f=fixture(),before=await f.operator.inspect(),held=phase==="release"?await f.operator.acquire(before):null;
    f.options.race=()=>{f.file.contentRestrictions=[{reason:"another operation",readOnly:true}]; f.advance();};
    const previous=f.options.bodyCount;
    await assert.rejects(held?f.operator.release(held):f.operator.acquire(before),{code:"drive_restriction_precondition_failed"});
    assert.equal(f.file.contentRestrictions[0].reason,"another operation");
    assert.equal(f.options.bodyCount,previous);
    assert.equal(f.bodies.length,previous+1);
    assert.equal(f.headers.at(-1),(held??before).etag);
  }
});

test("a 412 on removal is not credited as our removal if somebody else removed the restriction first",async()=>{
  const f=fixture(),before=await f.operator.inspect(),held=await f.operator.acquire(before);
  f.options.race=()=>{f.file.contentRestrictions=[]; f.advance();};
  await assert.rejects(f.operator.release(held),{code:"drive_restriction_precondition_failed"});
  assert.equal(f.options.bodyCount,1);
  assert.deepEqual(f.headers,[before.etag,held.etag]);
});

test("verify and release reject metadata drift, a changed restricting user or a replaced restriction time",async()=>{
  for(const change of [f=>f.advance(),f=>{f.file.contentRestrictions[0].restrictionDate="2026-11-25T00:10:00.000Z";},
    f=>{f.file.contentRestrictions[0].restrictingUser={...f.file.owners[0],permissionId:"other"};}]) {
    const f=fixture(),before=await f.operator.inspect(),held=await f.operator.acquire(before);
    change(f); await assert.rejects(f.operator.verify(held)); await assert.rejects(f.operator.release(held));
    assert.equal(f.options.bodyCount,1);
  }
});

test("missing acknowledgements reconcile by next-version read without submitting the body again",async()=>{
  for(const error of [Error("response lost"), {response:{status:500}}]){
    const f=fixture(),before=await f.operator.inspect(); f.options.loseReply=error;
    const held=await f.operator.acquire(before);
    assert.equal(held.version,"318"); assert.deepEqual(await f.operator.acquire(before),held);
    const cleared=await f.operator.release(held);
    assert.equal(cleared.acknowledgement,"observed-next-version");
    assert.equal(cleared.version,"319"); assert.equal(f.options.bodyCount,2);
    f.advance();
    await assert.rejects(f.operator.release(held),{code:"drive_release_unconfirmed"});
    assert.equal(f.bodies.length,2);
  }
});

test("an uncertain jump or a patch that never applied cannot produce a receipt",async()=>{
  for(const phase of ["acquire","release"]){
    for(const lost of ["not-applied","advanced-more-than-once"]){
      const f=fixture(),before=await f.operator.inspect(),held=phase==="release"?await f.operator.acquire(before):null;
      f.options.loseEdit=lost==="not-applied"; f.options.loseReply=Error("response lost"); f.options.jump=3;
      await assert.rejects(held?f.operator.release(held):f.operator.acquire(before),
        {code:held?"drive_release_unconfirmed":"drive_acquisition_unconfirmed"});
    }
  }
});

test("a changed preimage before acquiring or releasing stops before any PATCH",async()=>{
  for(const phase of ["acquire","release"]){
    const f=fixture(),before=await f.operator.inspect(),held=phase==="release"?await f.operator.acquire(before):null;
    const previous=f.bodies.length;
    f.advance();
    await assert.rejects(held?f.operator.release(held):f.operator.acquire(before),
      {code:held?"drive_restriction_held_image_changed":"drive_restriction_preimage_changed"});
    assert.equal(f.bodies.length,previous);
  }
});

test("a successful reply requires the exact next version and an identical follow-up read",async()=>{
  for(const phase of ["acquire","release"]){
    for(const drift of ["version-jump","changed-after-acknowledgement"]){
      const f=fixture(),before=await f.operator.inspect(),held=phase==="release"?await f.operator.acquire(before):null;
      const previous=f.bodies.length;
      if(drift==="version-jump") f.options.jump=2;
      else f.options.afterCommit=()=>f.advance();
      await assert.rejects(held?f.operator.release(held):f.operator.acquire(before),
        {code:held?"drive_release_unconfirmed":"drive_acquisition_unconfirmed"});
      assert.equal(f.bodies.length,previous+1);
    }
  }
});
