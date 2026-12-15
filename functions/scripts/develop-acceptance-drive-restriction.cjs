"use strict";

const {FILE, OWNER, PARENT} = require("./develop-original-writer-provider.cjs");
const {createShiftPlanningDigest: digest} = require("../lib/shift-planning-digest.js");
const {verifyCoverageWorkbookScope} = require("../lib/shift-coverage-workbook-fence.js");

// Drive v2 exposes the native etag in files.get and files.patch results.
// Both methods must use exactly the same partial representation.
const userFields = "emailAddress,isAuthenticatedUser,permissionId";
const fields = [
  "id,mimeType,version,etag,ownedByMe,isAppAuthorized,driveId,labels(trashed),parents(id)",
  "owners(" + userFields + ")",
  "capabilities(canModifyOwnerContentRestriction,canRemoveContentRestriction)",
  "contentRestrictions(readOnly,ownerRestricted,systemRestricted,type,reason,restrictionDate,restrictingUser(" +
    userFields + "))",
].join(",");
const readOptions = () => ({retry:false, timeout:15000, maxRedirects:0});
const fail = code => { throw Object.assign(new Error(code), {code}); };
const required = (value, code) => { if (!value) fail(code); };
const decimal = v => typeof v === "string" && /^[1-9]\d*$/.test(v);
const strongETag = v => typeof v === "string" && /^"[\x21\x23-\x7e]+"$/.test(v);
const equal = (a, b) => digest(a) === digest(b);
const codeOf = error => error?.response?.status ?? error?.code;
const nextVersion = (previous, current) => BigInt(current) === BigInt(previous) + 1n;

// The separate owner client is google.drive({version:"v2", auth}).files. The
// private coordinator pins and authorizes scope and records the original ETag
// before it calls acquire. It revokes its Firestore hold before calling release.
function createDevelopAcceptanceDriveRestriction({files, scope, generation, baselineVersion}) {
  verifyCoverageWorkbookScope(scope);
  required(scope.environment === "develop" && scope.workbookId === FILE && scope.caseRevision === 4 &&
    decimal(baselineVersion) && typeof generation === "string" && /^[\w-]{1,128}$/.test(generation),
  "drive_restriction_invalid_scope");
  required(typeof files?.get === "function" && typeof files?.patch === "function", "drive_owner_client_required");
  const scopeDigest = digest(scope);
  const binding = Object.freeze({workbookId:FILE, scopeDigest, generation});
  const reason = "HU-084 Develop / " + digest({scopeDigest, generation}).split(":").pop();
  const params = {fileId:FILE, fields};
  async function readFile() {
    const response = await files.get({...params}, readOptions()).catch(() => fail("drive_restriction_read_failed"));
    return parseFile(response);
  }
  function parseFile(response) {
    required(response?.status === 200 && response.data?.id === FILE, "drive_restriction_wrong_file");
    const f = response.data;
    required(f.mimeType === "application/vnd.google-apps.spreadsheet" && !f.driveId &&
      f.labels?.trashed === false && f.parents?.length === 1 && f.parents[0].id === PARENT &&
      f.ownedByMe === true && f.isAppAuthorized === true &&
      f.owners?.length === 1 && f.owners[0].emailAddress === OWNER && f.owners[0].isAuthenticatedUser === true &&
      typeof f.owners[0].permissionId === "string" && f.owners[0].permissionId.length > 0,
    "drive_restriction_owner_or_location_changed");
    required(decimal(f.version) && strongETag(f.etag), "drive_restriction_missing_version_or_strong_etag");
    const httpTag = typeof response.headers?.get === "function" ? response.headers.get("etag") : response.headers?.etag;
    required(!httpTag || httpTag === f.etag, "drive_restriction_etag_disagreement");
    required(f.capabilities?.canModifyOwnerContentRestriction === true, "drive_owner_restriction_capability_required");
    const restrictions = f.contentRestrictions ?? [];
    required(Array.isArray(restrictions), "drive_restriction_invalid_image");
    const shared = {...binding, version:f.version, workbookRevision:f.version, etag:f.etag,
      ownerPermissionId:f.owners[0].permissionId};
    if (!restrictions.length) return {kind:"open", ...shared};
    const r = restrictions[0];
    required(restrictions.length === 1 && r.readOnly === true && r.ownerRestricted === true &&
      r.systemRestricted !== true && r.type === "globalContentRestriction" && r.reason === reason &&
      r.restrictingUser?.isAuthenticatedUser === true && r.restrictingUser.emailAddress === OWNER &&
      r.restrictingUser.permissionId === shared.ownerPermissionId && Number.isFinite(Date.parse(r.restrictionDate)) &&
      f.capabilities.canRemoveContentRestriction === true, "drive_restriction_foreign_or_changed");
    const held = {kind:"held", ...shared, readOnly:true, ownerRestricted:true, reason, restrictionTime:r.restrictionDate};
    const lockDigest = digest(held);
    return {...held, lockDigest, restrictionDigest:lockDigest};
  }
  function assertBound(image, kind) {
    required(image?.kind === kind && image.workbookId === FILE && image.scopeDigest === scopeDigest &&
      image.generation === generation && decimal(image.version) && image.workbookRevision === image.version &&
      strongETag(image.etag) && typeof image.ownerPermissionId === "string" && image.ownerPermissionId.length > 0,
    "drive_restriction_receipt_mismatch");
    if (kind === "held") {
      const {lockDigest, restrictionDigest, ...body} = image;
      required(body.readOnly === true && body.ownerRestricted === true && body.reason === reason &&
        Number.isFinite(Date.parse(body.restrictionTime)) && lockDigest === digest(body) && restrictionDigest === lockDigest,
      "drive_restriction_receipt_mismatch");
    }
  }
  async function inspect() {
    const current = await readFile();
    required(current.kind === "open" && current.version === baselineVersion, "drive_restriction_preimage_changed");
    return current;
  }
  async function observeHeld(expectedScope, expectedGeneration) {
    required(digest(expectedScope) === scopeDigest && expectedGeneration === generation, "drive_restriction_wrong_generation");
    const held = await readFile();
    required(held.kind === "held" && nextVersion(baselineVersion, held.version), "drive_restriction_not_held");
    return held;
  }
  async function verify(receipt) {
    assertBound(receipt, "held");
    const current = await readFile();
    required(equal(current, receipt), "drive_restriction_held_image_changed");
    return current;
  }
  async function apply(body, before, verifyAfter, ambiguousCode) {
    let reply;
    try {
      reply = await files.patch({...params, modifiedDateBehavior:"noChange", requestBody:body},
        {...readOptions(), headers:{"If-Match":before.etag}});
    } catch (error) {
      const status = codeOf(error);
      if (status === 412) fail("drive_restriction_precondition_failed");
      if ([400, 401, 403, 404, 409].includes(status)) fail("drive_restriction_patch_rejected");
      // A transport failure can arrive after Google committed the change.
      // One read of the same representation can establish the exact next state.
      const current = await readFile();
      required(verifyAfter(current) && nextVersion(before.version, current.version), ambiguousCode);
      return {current, acknowledgement:"observed-next-version"};
    }
    const acknowledged = parseFile(reply);
    required(verifyAfter(acknowledged) && nextVersion(before.version, acknowledged.version), ambiguousCode);
    const current = await readFile();
    required(equal(current, acknowledged), ambiguousCode);
    return {current, acknowledgement:"provider-response"};
  }
  async function acquire(original) {
    assertBound(original, "open");
    required(original.version === baselineVersion, "drive_restriction_preimage_changed");
    const current = await readFile();
    const isNewHeld = file => file.kind === "held" && file.ownerPermissionId === original.ownerPermissionId &&
      BigInt(file.version) > BigInt(original.version) && file.etag !== original.etag;
    if (isNewHeld(current)) {
      required(nextVersion(original.version, current.version), "drive_acquisition_unconfirmed");
      return current;
    }
    required(equal(current, original), "drive_restriction_preimage_changed");
    const result = await apply({contentRestrictions:[{readOnly:true, ownerRestricted:true, reason}]},
      original, isNewHeld, "drive_acquisition_unconfirmed");
    return result.current;
  }
  async function release(held) {
    assertBound(held, "held");
    const current = await readFile();
    const isReleased = file => file.kind === "open" && file.ownerPermissionId === held.ownerPermissionId &&
      BigInt(file.version) > BigInt(held.version) && file.etag !== held.etag;
    const receipt = (after, acknowledgement) => ({...after, kind:"released",
      priorLockDigest:held.lockDigest, acknowledgement});
    if (isReleased(current)) {
      required(nextVersion(held.version, current.version), "drive_release_unconfirmed");
      return receipt(current, "observed-next-version");
    }
    required(equal(current, held), "drive_restriction_held_image_changed");
    const result = await apply({contentRestrictions:[{readOnly:false}]}, held, isReleased, "drive_release_unconfirmed");
    return receipt(result.current, result.acknowledgement);
  }
  return {inspect, acquire, observeHeld, verify, release};
}

module.exports = {createDevelopAcceptanceDriveRestriction};
