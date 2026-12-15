"use strict";
const assert = require("node:assert/strict");
const {test, before, beforeEach, after} = require("node:test");
const {initializeApp, deleteApp} = require("firebase-admin/app");
const {getAuth} = require("firebase-admin/auth");
const {startProvisionalShiftCoverageServer} = require("../lib/shift-coverage-local-server.js");
const {createProvisionalCreditFirestore} = require("../lib/shift-credit-publication.js");
const {createShiftPlanningDigest: digest} = require("../lib/shift-planning-digest.js");
const {materialize, initialTime, activeDigest} = require("./shift-coverage-fixture.cjs");
const projectId = "demo-reguerta-hu084-coverage", root = "develop/plus-collections";
const enabled = process.env.GCLOUD_PROJECT === projectId && process.env.FIRESTORE_EMULATOR_HOST === "127.0.0.1:8798" &&
  process.env.FIREBASE_AUTH_EMULATOR_HOST === "127.0.0.1:9098";
const run = (name, fn) => test(name, {skip: !enabled}, fn);
let app, amendedApp, db, adminApp, auth, now, sequence, tokens;
const ref = (collection, id) => db.doc(`${root}/${collection}/${id}`);
const read = async (collection, id) => (await ref(collection, id).get()).data();
const overview = {schemaVersion: 1, environment: "develop", action: "overview"};
const detail = (caseId = "case") => ({...overview, action: "detail", caseId});
const call = async (actor, body, token = tokens[actor], url = app.url) => {
  const response = await fetch(url, {method: "POST", headers: {
    authorization: `Bearer ${token}`, "Content-Type": "application/json"}, body: JSON.stringify(body)});
  return {status: response.status, value: await response.json(), headers: Object.fromEntries(response.headers)};
};
const command = async (action, extra = {}) => {
  const current = await read("shiftCoverageCases", "case");
  const shiftId = extra.shiftId ?? current?.value.shiftId ?? "shift_delivery_20270901";
  const shift = await read("shifts", shiftId);
  return {schemaVersion: 1, environment: "develop", action, caseId: "case", operationId: `app-${++sequence}`,
    expectedRevision: current?.value.revision ?? 0, expectedShiftRevision: shift.documentRevision, ...extra};
};
const execute = async (actor, action, extra = {}) => {
  const response = await call(actor, await command(action, extra));
  assert.equal(response.status, 200, JSON.stringify(response.value)); return response;
};
const open = (shiftId = "shift_delivery_20270901") => execute("a", "open",
  {shiftId, absentUserId: "a", reason: "Private absence reason"});
const offer = () => execute("admin", "offer", {userId: "d", reason: "Explicit arrangement", expiresAtMillis: now + 10_000});
const capture = async () => {
  const result = {};
  for (const name of ["users", "authLinks", "shifts", "shiftCoverageCases", "shiftCoverageOperations", "shiftCoverageEffects", "shiftCoverageProjectionState", "shiftCoverageCredits",
    "shiftCoverageMemberClaims", "shiftCoverageLedgerState", "shiftCoverageSlots", "shiftCoverageReserves"]) {
    result[name] = (await db.collection(`${root}/${name}`).orderBy("__name__").get()).docs.map((doc) => [doc.id, doc.data()]);
  }
  return result;
};
before(async () => {
  if (!enabled) return;
  db = createProvisionalCreditFirestore();
  adminApp = initializeApp({projectId}, "hu084-auth-fixture"); auth = getAuth(adminApp);
  app = await startProvisionalShiftCoverageServer({nowMillis: () => now, maximumOfferWindowMillis: 60_000,
    selectionPolicy: {version: "fifo-signup-v1", volunteerWindowMillis: 1000}}, 0);
  amendedApp = await startProvisionalShiftCoverageServer({nowMillis: () => now, maximumOfferWindowMillis: 60_000,
    selectionPolicy: {version: "hu089-provisional-v1"}}, 0);
});
after(async () => { if (amendedApp) await amendedApp.close(); if (app) await app.close();
  if (db) await db.terminate(); if (adminApp) await deleteApp(adminApp); });
beforeEach(async () => {
  if (!enabled) return;
  await db.recursiveDelete(db.doc(root));
  assert.equal((await fetch(`http://127.0.0.1:9098/emulator/v1/projects/${projectId}/accounts`, {method: "DELETE"})).ok, true);
  now = initialTime; sequence = 0; tokens = {};
  await ref("shiftPlanningState", "current").set({schemaVersion: 1, stateRevision: 1, writeEpoch: 1,
    maintenanceStatus: "open", activeRevision: "active-1", activeDigest, intakeBarrier: null, lastTransitionId: "initial"});
  for (const id of ["a", "b", "c", "d", "e", "admin"]) {
    await auth.createUser({uid: `auth-${id}`, email: `${id}@example.test`, password: "local-fixture-password", emailVerified: true});
    const response = await fetch("http://127.0.0.1:9098/identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=fake-api-key", {
      method: "POST", headers: {"Content-Type": "application/json"},
      body: JSON.stringify({email: `${id}@example.test`, password: "local-fixture-password", returnSecureToken: true})});
    assert.equal(response.ok, true); const result = await response.json();
    assert.equal(JSON.parse(Buffer.from(result.idToken.split(".")[1], "base64url")).aud, projectId);
    tokens[id] = result.idToken;
    await ref("authLinks", `auth-${id}`).set({memberId: id});
    await ref("users", id).set({displayName: `Member ${id}`, authUid: `auth-${id}`, isActive: true, isCommonPurchaseManager: false,
      roles: id === "admin" ? ["member", "admin"] : ["member"]});
  }
  for (const [id, date, assigned, helper] of [["shift_delivery_20270825", "2027-08-25", ["b"], "a"],
    ["shift_delivery_20270901", "2027-09-01", ["a"], "c"], ["shift_delivery_20270908", "2027-09-08", ["c"], "e"]]) {
    await ref("shifts", id).set(materialize(id, "delivery", date, assigned, helper));
  }
  await ref("shifts", "shift_market_20270904").set(materialize("shift_market_20270904", "market", "2027-09-04", ["a", "b", "c"]));
});

for (const type of ["delivery", "market"]) run(`real Auth tokens cover ${type} from opening to own earned credit without disclosing internal records`, async () => {
  const shiftId = type === "delivery" ? "shift_delivery_20270901" : "shift_market_20270904";
  await open(shiftId); await offer();
  let response = await call("d", overview); assert.equal(response.status, 200);
  assert.equal(response.value.data.memberId, "d"); assert.equal(response.value.data.cases[0].offer.userId, "d");
  assert.equal(response.value.data.cases[0].administration, null);
  assert.equal(JSON.stringify(response.value).includes("assignmentContextDigest"), false);
  assert.equal((await call("e", overview)).value.data.cases[0].offer, null);
  assert.equal((await call("admin", overview)).value.data.cases[0].administration.reason, "Private absence reason");
  const accepted = await execute("d", "accept"); assert.deepEqual(Object.keys(accepted.value.data).sort(),
    ["caseId", "environment", "operationId", "replayed", "revision", "schemaVersion"]);
  now = (await read("shifts", shiftId)).date.toMillis() + 1000;
  await execute("admin", "complete");
  response = await call("d", overview); assert.equal(response.value.data.credits.length, 1);
  assert.equal(response.value.data.credits[0].state, "pending"); assert.equal(response.value.data.credits[0].type, type);
  assert.equal((await call("a", overview)).value.data.credits.length, 0);
  assert.equal((await call("e", detail())).value.code, "coverage_case_unavailable");
  assert.equal((await call("admin", detail())).status, 200);
  const shift = await read("shifts", shiftId);
  assert.deepEqual(type === "delivery" ? [shift.rotationOwnerUserId] : shift.rotationOwnerUserIds,
    type === "delivery" ? ["a"] : ["a", "b", "c"]);
});

run("selection views show own reserve/volunteer data, never candidate snapshots, exclusions or another member's credit", async () => {
  const reserveId = digest(["delivery", "d"]).split(":").at(-1);
  await ref("shiftCoverageReserves", reserveId).set({userId: "d", type: "delivery", active: true, enteredAtMillis: now, revision: 1});
  await open(); await execute("admin", "startSelection");
  await execute("admin", "offerNext", {expiresAtMillis: now + 10_000});
  await execute("d", "decline");
  await execute("admin", "offerNext", {expiresAtMillis: now + 10_000});
  await execute("e", "volunteer");
  const before = await capture();
  for (const id of ["d", "e", "admin"]) {
    const response = await call(id, overview); assert.equal(response.status, 200);
    const value = response.value.data;
    assert.equal(value.cases[0].selectionPhase, "volunteers");
    assert.equal(value.cases[0].volunteered, id === "e");
    assert.equal(value.reserves.length, id === "d" ? 1 : 0);
    for (const forbidden of ["snapshot", "exclusion", "memberDigest", "latestExclusions", "attemptedUserIds"]) {
      assert.equal(JSON.stringify(value).includes(forbidden), false);
    }
  }
  assert.deepEqual(await capture(), before);
  await execute("e", "withdrawVolunteer");
  const withdrawn = (await call("e", detail())).value.data.cases[0];
  assert.equal(withdrawn.volunteered, false);
  assert.equal(withdrawn.hasVolunteered, true);
});

for (const drift of ["inactive", "unlink", "wrongLink", "authDisabled", "authDeleted", "authRevoked"]) {
  run(`${drift} after token issuance rejects queries, commands and replay without partial writes`, async () => {
    await open(); await offer(); const accept = await command("accept");
    assert.equal((await call("d", accept)).status, 200);
    if (drift === "inactive") await ref("users", "d").update({isActive: false});
    if (drift === "unlink") await ref("authLinks", "auth-d").delete();
    if (drift === "wrongLink") await ref("authLinks", "auth-d").set({memberId: "admin"});
    if (drift === "authDisabled") await auth.updateUser("auth-d", {disabled: true});
    if (drift === "authDeleted") await auth.deleteUser("auth-d");
    if (drift === "authRevoked") {
      await new Promise((resolve) => setTimeout(resolve, 1100));
      await auth.revokeRefreshTokens("auth-d");
    }
    const before = await capture();
    for (const body of [overview, detail(), accept]) {
      const response = await call("d", body); assert.ok([401, 403].includes(response.status), JSON.stringify(response.value));
      assert.equal(response.value.data, undefined);
    }
    assert.deepEqual(await capture(), before);
  });
}

run("admin demotion, another user's acceptance and client actor forgery cannot change coverage", async () => {
  await open();
  const offered = await command("offer", {userId: "d", reason: "Consent", expiresAtMillis: now + 10_000});
  await ref("users", "admin").update({roles: ["member"]}); const before = await capture();
  assert.equal((await call("admin", offered)).value.code, "coverage_actor_forbidden");
  assert.deepEqual(await capture(), before);
  await ref("users", "admin").update({roles: ["admin", "member"]}); await offer();
  const accept = await command("accept"); const active = await capture();
  assert.equal((await call("e", accept)).value.code, "coverage_actor_forbidden");
  assert.equal((await call("e", {...accept, actorMemberId: "d"})).status, 400);
  assert.equal((await call("d", {...accept, environment: "production"})).status, 400);
  assert.deepEqual(await capture(), active);
});

run("authenticated replay is bound to UID/member/command and competing acceptance commits once", async () => {
  await open(); await offer(); const accept = await command("accept");
  const responses = await Promise.all([call("d", accept), call("d", accept)]);
  assert.ok(responses.every((response) => response.status === 200));
  assert.equal(responses.filter((response) => !response.value.data.replayed).length, 1);
  const before = await capture();
  assert.equal((await call("d", accept)).value.data.replayed, true);
  assert.equal((await call("e", accept)).value.code, "coverage_operation_conflict");
  assert.deepEqual(await capture(), before);
  assert.equal((await read("shiftCoverageOperations", accept.operationId)).authUid, "auth-d");
});

run("invalid/wrong-project tokens and runtime environment drift fail before accessing private case data", async () => {
  const before = await capture();
  assert.equal((await call("a", overview, "not-a-token")).status, 401);
  const parts = tokens.a.split(".");
  for (const patch of [{aud: "another-project"}, {iss: "https://untrusted.example.test"}, {exp: 1}]) {
    const payload = {...JSON.parse(Buffer.from(parts[1], "base64url")), ...patch};
    const wrong = [parts[0], Buffer.from(JSON.stringify(payload)).toString("base64url"), parts[2]].join(".");
    assert.equal((await call("a", overview, wrong)).status, 401);
  }
  const saved = process.env.FIREBASE_AUTH_EMULATOR_HOST;
  try { delete process.env.FIREBASE_AUTH_EMULATOR_HOST;
    assert.equal((await call("a", overview)).value.code, "coverage_provisional_auth_emulator_required");
  } finally { process.env.FIREBASE_AUTH_EMULATOR_HOST = saved; }
  assert.deepEqual(await capture(), before);
});

run("a relinked session cannot replay a receipt issued to a different Auth UID for the same member", async () => {
  await open(); await offer(); const accept = await command("accept");
  assert.equal((await call("d", accept)).status, 200);
  await ref("authLinks", "auth-e").set({memberId: "d"});
  await ref("users", "d").update({authUid: "auth-e"});
  const before = await capture();
  assert.equal((await call("e", overview)).value.data.memberId, "d");
  assert.equal((await call("e", accept)).value.code, "coverage_operation_conflict");
  assert.equal((await call("d", accept)).value.code, "invalid_link");
  assert.deepEqual(await capture(), before);
});

run("maintenance leaves a read-only case and a changed authority disables stale actions", async () => {
  await open();
  const state = await read("shiftPlanningState", "current");
  await ref("shiftPlanningState", "current").set({...state, maintenanceStatus: "closed",
    intakeBarrier: {revision: "closed", digest: digest("closed"), verifiedAtMillis: now}});
  const before = await capture();
  const response = await call("a", detail());
  assert.equal(response.status, 200, JSON.stringify(response.value));
  assert.equal(response.value.data.cases[0].writable, false);
  assert.deepEqual(await capture(), before);
  await ref("shiftPlanningState", "current").set({...state, stateRevision: 2});
  assert.equal((await call("a", detail())).value.data.cases[0].writable, false);
  assert.equal((await call("a", await command("cancel", {reason: "No longer needed"}))).value.code, "coverage_authority_changed");
});

run("real producers do not browse vacancies; common purchase managers retain membership eligibility", async () => {
  await open();
  await ref("users", "d").update({roles: ["member", "producer"]});
  const producer = await call("d", overview);
  assert.equal(producer.status, 200); assert.equal(producer.value.data.eligible, false);
  assert.deepEqual(producer.value.data.cases, []);
  assert.equal((await call("d", detail())).value.code, "coverage_case_unavailable");
  await ref("users", "d").update({isCommonPurchaseManager: true});
  const manager = await call("d", overview);
  assert.equal(manager.value.data.eligible, true); assert.equal(manager.value.data.cases.length, 1);
  assert.deepEqual(manager.value.data.policy,
    {maximumOfferWindowMillis: 60_000, volunteerWindowMillis: 1000, drawAvailable: false});
});

run("an oversized inbox fails explicitly without exposing a partial board or mutating any state", async () => {
  await open(); const stored = await read("shiftCoverageCases", "case"); const batch = db.batch();
  for (let i = 0; i < 250; i++) {
    const value = {...stored.value, id: `extra-${i}`};
    batch.set(ref("shiftCoverageCases", value.id), {...stored, value, digest: digest(value)});
  }
  await batch.commit(); const before = await capture();
  const response = await call("d", overview);
  assert.equal(response.value.code, "coverage_read_limit"); assert.equal(response.value.data, undefined);
  assert.equal((await call("d", detail())).status, 200);
  assert.deepEqual(await capture(), before);
});

run("loopback HTTP enforces route, JSON, method, bounded body and no-cache errors without state changes", async () => {
  assert.equal(new URL(app.url).hostname, "127.0.0.1");
  const before = await capture();
  for (const [url, options, status] of [
    [app.url, {method: "GET"}, 405],
    [app.url.replace("/coverage", "/other"), {method: "POST"}, 404],
    [app.url, {method: "POST", body: "text"}, 415],
    [app.url, {method: "POST", headers: {"Content-Type": "application/json"}, body: "{"}, 400],
    [app.url, {method: "POST", headers: {"Content-Type": "application/json"}, body: JSON.stringify({padding: "x".repeat(20_000)})}, 413],
  ]) {
    const response = await fetch(url, options);
    assert.equal(response.status, status); assert.equal(response.headers.get("cache-control"), "no-store");
    assert.equal((await response.json()).ok, false);
  }
  assert.deepEqual(await capture(), before);
});

run("form choices expose owned lead slots and visible names, with eligible admin candidates and no writes", async () => {
  await open(); await offer();
  await ref("users", "e").update({isActive: false});
  const before = await capture();
  const member = (await call("a", overview)).value.data;
  assert.deepEqual(member.availableShifts.map((s) => s.shiftId), ["shift_delivery_20270901", "shift_market_20270904"]);
  assert.ok(member.availableShifts.every((s) => s.assignedUserIds.join() === "a"));
  assert.deepEqual(member.members, [{memberId: "a", displayName: "Member a", offerCandidate: false}]);
  assert.equal(member.cases[0].openedByMe, true);
  const offered = (await call("d", overview)).value.data;
  assert.deepEqual(offered.members.map((m) => m.memberId).sort(), ["a", "d"]);
  const admin = (await call("admin", overview)).value.data;
  assert.deepEqual(admin.members.filter((m) => m.offerCandidate).map((m) => m.memberId).sort(), ["a", "admin", "b", "c", "d"]);
  assert.ok(admin.members.every((m) => Object.keys(m).sort().join() === "displayName,memberId,offerCandidate"));
  assert.deepEqual(await capture(), before);
  await ref("users", "a").update({isActive: false});
  const inactive = (await call("admin", overview)).value.data.members.find((m) => m.memberId === "a");
  assert.equal(inactive.displayName, "Member a"); assert.equal(inactive.offerCandidate, false);
});

run("maintenance makes new absence choices read-only", async () => {
  const state = await read("shiftPlanningState", "current");
  await ref("shiftPlanningState", "current").set({...state, maintenanceStatus: "closed",
    intakeBarrier: {revision: "closed", digest: digest("closed"), verifiedAtMillis: now}});
  const before = await capture();
  const value = (await call("a", overview)).value.data;
  assert.ok(value.availableShifts.length > 0);
  assert.ok(value.availableShifts.every((s) => !s.writable));
  assert.deepEqual(await capture(), before);
});

run("admin absence choices retain inactive assigned owners before any case exists", async () => {
  await ref("users", "a").update({isActive: false});
  const before = await capture();
  const value = (await call("admin", overview)).value.data;
  assert.deepEqual(value.cases, []);
  assert.ok(value.availableShifts.some((s) => s.assignedUserIds.includes("a")));
  assert.deepEqual(value.members.find((m) => m.memberId === "a"),
    {memberId: "a", displayName: "Member a", offerCandidate: false});
  assert.deepEqual(await capture(), before);
});

const deliverCoverageNotice = async (operationId) => {
  const {createProvisionalCoverageEffectsWorker} = require("../lib/shift-coverage-effects-worker.js");
  const {createShiftSheetsConfig} = require("../lib/shift-sheets-config.js");
  const worker = createProvisionalCoverageEffectsWorker({
    config: createShiftSheetsConfig({environment: "develop", workbooks: {develop: "coverage-rehearsal-book"}}),
    sheets: {}, tabs: [], readWorkbookVersion: async () => "1", nowMillis: () => now});
  try { await worker.drain(operationId); } finally { await worker.close(); }
};

run("notification reference resolves only for its recipient and returns current case state", async () => {
  await open(); const offered = await offer();
  await deliverCoverageNotice(offered.value.data.operationId);
  const response = await call("d", overview);
  assert.equal(response.value.data.notifications.length, 1);
  const {eventId} = response.value.data.notifications[0];
  assert.deepEqual(response.value.data.notifications[0],
    {eventId, sentAtMillis: now, offerExpiresAtMillis: now + 10_000});
  assert.deepEqual((await call("e", overview)).value.data.notifications, []);
  assert.deepEqual((await call("admin", overview)).value.data.notifications, []);
  const query = {...overview, action: "notification", eventId};
  assert.equal((await call("e", query)).value.code, "coverage_notification_unavailable");
  assert.equal((await call("admin", query)).value.code, "coverage_notification_unavailable", "admin is not the recipient");
  assert.equal((await call("d", {...query, caseId: "case"})).status, 400);
  const before = await capture();
  const selected = await call("d", query);
  assert.equal(selected.status, 200); assert.equal(selected.value.data.notification.caseId, "case");
  assert.equal(selected.value.data.cases[0].status, "offered");
  assert.equal(JSON.stringify(selected.value).includes("Private absence reason"), false);
  assert.deepEqual(await capture(), before, "opening a notification is read-only");
  await execute("d", "accept");
  const current = await call("d", query);
  assert.equal(current.value.data.cases[0].status, "accepted", "old offer opens current state");
  assert.equal(current.value.data.cases[0].revision, 3);
  assert.deepEqual((await call("d", overview)).value.data.notifications[0],
    {eventId, sentAtMillis: now}, "accepted offer no longer has the pending hint");
  await ref("users", "d").update({isActive: false});
  assert.equal((await call("d", query)).status, 403);
});

run("only the delivered current offer has the pending hint when notices survive expiry and reoffer", async () => {
  await open();
  const first = await offer();
  await deliverCoverageNotice(first.value.data.operationId);
  const {eventId: firstEvent, offerExpiresAtMillis: deadline} = (await call("d", overview)).value.data.notifications[0];
  assert.equal(deadline, now + 10_000);
  now = deadline;
  const expired = (await call("d", overview)).value.data;
  assert.equal(expired.cases[0].status, "offered", "the expiry worker has not run yet");
  assert.equal(expired.notifications[0].offerExpiresAtMillis, undefined);
  await execute("admin", "expire");
  const second = await offer();
  const newOperation = second.value.data.operationId;
  await deliverCoverageNotice(newOperation);
  const inbox = ref("users", "d").collection("notificationInbox");
  await inbox.doc("wrong-event").set({
    coverageOperationId: newOperation, notificationEventId: "wrong-event", sentAt: new Date(now),
  });

  const notices = (await call("d", overview)).value.data.notifications;
  assert.equal(notices.length, 3);
  assert.equal(notices.find((notice) => notice.eventId === firstEvent).offerExpiresAtMillis, undefined);
  assert.equal(notices.find((notice) => notice.eventId === "wrong-event").offerExpiresAtMillis, undefined);
  const {value: effect} = await read("shiftCoverageEffects", newOperation);
  assert.equal(notices.find((notice) => notice.eventId === effect.notifications[0].push.data.eventId)
    .offerExpiresAtMillis, now + 10_000);
});

run("missing, pending and forged notification references cannot reveal a case", async () => {
  await open(); const offered = await offer();
  const effect = await read("shiftCoverageEffects", offered.value.data.operationId);
  const eventId = effect.value.notifications[0].push.data.eventId;
  const query = {...overview, action: "notification", eventId};
  assert.equal((await call("d", query)).value.code, "coverage_notification_unavailable");
  const inboxRef = ref("users", "d").collection("notificationInbox").doc(eventId);
  await inboxRef.set({coverageOperationId: offered.value.data.operationId, type: "shift_updated", sentAt: new Date()});
  assert.equal((await call("d", query)).value.code, "coverage_notification_unavailable", "no completed delivery");
  await ref("shiftCoverageEffects", offered.value.data.operationId).update({state: "completed", deliveredTo: ["e"]});
  assert.equal((await call("d", query)).value.code, "coverage_notification_unavailable", "not a delivered recipient");
});

const amendedCall = (actor, body) => call(actor, body, tokens[actor], amendedApp.url);
const amendedExecute = async (actor, action, extra = {}) => {
  const response = await amendedCall(actor, await command(action, extra));
  assert.equal(response.status, 200, JSON.stringify(response.value));
  return response;
};
const amendedShiftId = "shift_market_20270930", amendedDue = Date.parse("2027-09-30T00:00:00Z"), day = 86_400_000;
const seedAmendedCase = async (remainingDays) => {
  now = amendedDue - remainingDays * day;
  await ref("shifts", amendedShiftId).set(materialize(amendedShiftId, "market", "2027-09-30", ["a", "b", "c"]));
  await amendedExecute("a", "open", {shiftId: amendedShiftId, absentUserId: "a", reason: "Private amended-policy absence"});
};
const assertAmendedEarnedCredit = async (actor) => {
  const storedCredit = await read("shiftCoverageCredits", "case");
  assert.ok(storedCredit, "confirmed service must persist its credit");
  assert.equal(storedCredit.id, "case");
  assert.equal(storedCredit.caseId, "case");
  assert.equal(storedCredit.userId, actor);
  assert.equal(storedCredit.shiftId, amendedShiftId);
  assert.equal(storedCredit.type, "market");
  assert.equal(storedCredit.state, "pending");
  assert.equal(storedCredit.earnedAtMillis, now);
  assert.equal((await read("shiftCoverageMemberClaims", digest(["market", actor]).split(":").at(-1))).state,
    "creditPending");
  const response = await amendedCall(actor, overview);
  assert.equal(response.status, 200, JSON.stringify(response.value));
  assert.deepEqual(response.value.data.credits, [{creditId: "case", shiftId: amendedShiftId, type: "market",
    state: "pending", earnedAtMillis: now, consumedAtMillis: null}],
  "the authenticated projection uses the public creditId contract and omits private credit ownership fields");
};

run("real Auth and HTTP enforce HU089 selection, project its deadlines and offer the first volunteer before close", async () => {
  await seedAmendedCase(30);
  const bypass = await command("offer", {userId: "d", reason: "Bypass", expiresAtMillis: now + 10_000});
  const before = await capture();
  assert.equal((await amendedCall("admin", bypass)).value.code, "coverage_selection_missing");
  assert.deepEqual(await capture(), before);
  await amendedExecute("admin", "startSelection");
  await amendedExecute("admin", "offerNext", {expiresAtMillis: now + 10_000});
  const phaseEnd = now + 7 * day;
  const projected = (await amendedCall("d", overview)).value.data;
  assert.deepEqual(projected.policy,
    {maximumOfferWindowMillis: 60_000, volunteerWindowMillis: null, drawAvailable: false, selectionRequired: true});
  assert.equal(projected.cases[0].selectionPhase, "volunteers");
  assert.equal(projected.cases[0].phaseClosesAtMillis, phaseEnd);
  assert.equal(projected.cases[0].volunteerClosesAtMillis, phaseEnd);
  await amendedExecute("e", "volunteer"); now += 1000; await amendedExecute("d", "volunteer");
  await amendedExecute("admin", "offerNext", {expiresAtMillis: now + 10_000});
  const offered = (await amendedCall("e", overview)).value.data.cases[0];
  assert.equal(offered.offer.userId, "e");
  assert.equal(offered.offer.source, "volunteer");
  assert.equal(offered.phaseClosesAtMillis, phaseEnd);
  assert.ok(now < phaseEnd);
  assert.deepEqual((await read("shifts", amendedShiftId)).assignedUserIds, ["a", "b", "c"]);
  await amendedExecute("e", "accept");
  assert.deepEqual((await read("shifts", amendedShiftId)).assignedUserIds, ["e", "b", "c"]);
  now = amendedDue;
  await amendedExecute("admin", "complete");
  await assertAmendedEarnedCredit("e");
});

for (const [remainingDays, mode, elapsedDays] of [[30, "normal", 14], [10, "urgent", 5]]) {
  run(`real Auth and HTTP permit late ${mode} administrative resolution while keeping delay evidence private and replay stable`, async () => {
    await seedAmendedCase(remainingDays);
    const openedAt = now, phaseEnd = openedAt + elapsedDays * day;
    now = phaseEnd + 1000;
    await amendedExecute("admin", "startSelection");
    const persisted = (await read("shiftCoverageCases", "case")).value.selection.timing;
    assert.equal(persisted.mode, mode);
    assert.equal(persisted.openedAtMillis, openedAt);
    assert.equal(persisted.phaseClosesAtMillis, phaseEnd);
    const beforeRead = await capture();
    const view = await amendedCall("admin", overview);
    assert.equal(view.status, 200);
    assert.equal(view.value.data.cases[0].selectionPhase, "adminRequired");
    assert.equal(view.value.data.cases[0].phaseClosesAtMillis, phaseEnd);
    assert.equal(view.value.data.cases[0].writable, true);
    assert.deepEqual(await capture(), beforeRead);
    const offeredAt = now;
    const input = await command("offerAdmin", {userId: "d", reason: "Late resolution before the shift",
      expiresAtMillis: now + 10_000});
    const beforeOffer = await capture();
    assert.equal((await amendedCall("e", input)).value.code, "coverage_actor_forbidden");
    assert.equal((await amendedCall("admin", {...input,
      delayedAdministration: {phaseClosesAtMillis: phaseEnd, offeredAtMillis: openedAt}})).status, 400);
    assert.deepEqual(await capture(), beforeOffer, "clients cannot authorize or manufacture delay evidence");
    const offered = await amendedCall("admin", input);
    assert.equal(offered.status, 200, JSON.stringify(offered.value));
    assert.deepEqual(Object.keys(offered.value.data).sort(),
      ["caseId", "environment", "operationId", "replayed", "revision", "schemaVersion"]);
    const receipt = await read("shiftCoverageOperations", input.operationId);
    assert.deepEqual(receipt.delayedAdministration,
      {phaseClosesAtMillis: phaseEnd, offeredAtMillis: offeredAt});
    assert.equal(receipt.actorMemberId, "admin");
    assert.equal(receipt.authUid, "auth-admin");
    assert.equal(receipt.command.reason, input.reason);
    assert.deepEqual((await read("shiftCoverageCases", "case")).value.selection.timing, persisted);
    assert.deepEqual((await read("shifts", amendedShiftId)).assignedUserIds, ["a", "b", "c"]);
    for (const actor of ["admin", "d", "e"]) {
      const response = await amendedCall(actor, overview);
      assert.equal(response.status, 200);
      for (const key of ["delayedAdministration", "offeredAtMillis", "snapshot", "attemptedUserIds", "authUid"]) {
        assert.equal(JSON.stringify(response.value).includes(key), false, key);
      }
    }
    now += 1000;
    const beforeReplay = await capture();
    assert.equal((await amendedCall("admin", input)).value.data.replayed, true);
    assert.deepEqual(await capture(), beforeReplay);
    const accept = await command("accept");
    assert.equal((await amendedCall("e", accept)).value.code, "coverage_actor_forbidden");
    assert.deepEqual(await capture(), beforeReplay);
    assert.equal((await amendedCall("d", accept)).status, 200);
    assert.deepEqual((await read("shifts", amendedShiftId)).assignedUserIds, ["d", "b", "c"]);
    assert.deepEqual((await read("shifts", amendedShiftId)).rotationOwnerUserIds, ["a", "b", "c"]);
    now = amendedDue;
    await amendedExecute("admin", "complete");
    await assertAmendedEarnedCredit("d");
    assert.deepEqual((await read("shiftCoverageOperations", input.operationId)).delayedAdministration,
      {phaseClosesAtMillis: phaseEnd, offeredAtMillis: offeredAt});
  });
}

run("real Auth and HTTP never turn a late administrative solution into an offer after shift start", async () => {
  await seedAmendedCase(30);
  now += 15 * day;
  await amendedExecute("admin", "startSelection");
  await amendedExecute("admin", "offerAdmin", {userId: "d", reason: "Still before the shift", expiresAtMillis: now + 10_000});
  await amendedExecute("d", "decline");
  now = amendedDue;
  const input = await command("offerAdmin", {userId: "e", reason: "After shift start", expiresAtMillis: now + 10_000});
  const before = await capture();
  const rejected = await amendedCall("admin", input);
  assert.equal(rejected.status, 409);
  assert.equal(rejected.value.code, "coverage_shift_unavailable");
  assert.deepEqual(await capture(), before);
});
