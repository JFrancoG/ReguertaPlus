const assert = require("node:assert/strict");
const test = require("node:test");
const {randomUUID, generateKeyPairSync} = require("node:crypto");
const {Firestore} = require("@google-cloud/firestore");
const {createShiftPlanningDigest: digest} = require("../lib/shift-planning-digest.js");
const {createCoverageWorkbookFence, coverageWorkbookFencePath} = require("../lib/shift-coverage-workbook-fence.js");
const {createCoverageWorkbookFenceController} = require("../lib/shift-coverage-workbook-fence-controller.js");
const {controllerFixture} = require("./shift-coverage-workbook-fence-fixture.cjs");
const emulator = process.env.FIRESTORE_EMULATOR_HOST;
const local = Boolean(emulator && /^127\.0\.0\.1:\d+$/.test(emulator));
if (emulator && !local) throw new Error("Loopback Firestore required");
const run = local ? test : test.skip;
let db;
test.after(async () => {if (db) await db.terminate();});

async function fixture(options = {}) {
  db ??= new Firestore({projectId: "demo-reguerta-hu084-coverage"});
  const id = randomUUID();
  const asSheets = (s) => "shift-sheets:v1:sha256:" + digest(s).slice(-64);
  const scope = {environment: "develop", workbookId: "book-" + id, operationId: "accept-" + id,
    recoveryId: "recover-" + id, actorId: "admin", caseId: "case-" + id, caseRevision: 4,
    effectsDigest: digest("effects"), submissionDigest: digest("submission"), sourceDigest: digest("source"),
    projectionDigest: asSheets("cells"), requestDigest: asSheets("request"), evidenceDigest: digest("evidence"),
    stateRevision: 2, writeEpoch: 2, authorityDigest: digest({schemaVersion: 1, stateRevision: 2, writeEpoch: 2,
      activeRevision: "bundle-1", activeDigest: digest("bundle-1")})};
  let loseCommit = false, loseRestoration = false, changeScope = false, drains = 0, restored = 0;
  const generations = new Map(), evidence = new WeakMap(), scopes = new Map([[scope.recoveryId, scope]]);
  const hold = db.doc(coverageWorkbookFencePath(scope.workbookId));
  const shared = {projectId: options.projectId ?? "demo-reguerta-hu084-coverage",
    databaseId: options.databaseId ?? "(default)", doc: (path) => db.doc(path), async runTransaction(fn, options) {
    const value = await db.runTransaction(fn, options);
    if (loseCommit) {loseCommit = false; throw new Error("commit acknowledgement lost");}
    return value;
  }};
  const read = (request) => {
    let cached = evidence.get(request);
    if (!cached) {
      const f = generations.get(request.generation);
      if (!f || !f.retained) throw new Error("provider hold unavailable");
      cached = f.proof.controller.observe(request.scope, request.challenge).then(({observation}) => observation);
      evidence.set(request, cached);
    }
    return cached;
  };
  const providers = {
    async approvedScope(s) {return changeScope ? {...scopes.get(s.recoveryId), caseRevision: 9} :
      scopes.get(s.recoveryId);},
    async readWorkbookImage(r) {const {workbookRevision, workbookDigest} = await read(r); return {workbookRevision, workbookDigest};},
    async readOwnerAgreement(r) {const {ownerAgreement, ownerObservation} = await read(r); return {ownerAgreement, ownerObservation};},
    async readRetainedWriter(r, id) {const c = (await read(r)).controls.find((item) => item.writerId === id);
      return drains && id === "worker-shift-coverage-effects" ? {...c, inFlightWorkCount: drains} : c;},
    async restoreGeneration(s, generation) {
      assert.equal((await hold.get()).get("state"), "revoked");
      const f = generations.get(generation);
      if (f?.retained) {f.retained = false; restored++;}
      if (loseRestoration) {loseRestoration = false; throw new Error("provider acknowledgement lost");}
    },
  };
  const {privateKey} = generateKeyPairSync("ed25519");
  const issuer = createCoverageWorkbookFenceController({firestore: shared, privateKey, providers, nowMillis: Date.now});
  const guard = createCoverageWorkbookFence({firestore: db, controllerPublicKey: issuer.publicKey,
    observe: issuer.observe, nowMillis: Date.now});
  const journal = db.doc("develop/plus-collections/shiftCoverageEffects/" + scope.operationId +
    "/workbookReconciliations/" + scope.recoveryId);
  const bind = async (s = scope) => {
    scopes.set(s.recoveryId, s); const generation = await issuer.reserve(s);
    if (!generations.has(generation)) generations.set(generation, {retained: true,
      proof: controllerFixture({scope: s, firestore: db, generation})});
    return generation;
  };
  const commit = (during = async () => {}) => guard.withFence(scope, async (held) => {
    await held.recheck({workbookRevision: "317", workbookDigest: scope.projectionDigest});
    await during();
    return db.runTransaction(async (tx) => {
      await held.assertHeldInTransaction(tx);
      tx.create(journal, {bindingDigest: digest(scope), evidenceDigest: scope.evidenceDigest,
        operationId: scope.operationId, recoveryId: scope.recoveryId, actorId: scope.actorId});
    });
  });
  return {scope, issuer, guard, bind, hold, commit, journal, get restored() {return restored;},
    unknownCommit: () => {loseCommit = true;}, unknownRestore: () => {loseRestoration = true;},
    setDrain: (n) => {drains = n;}, revokeApproval: () => {changeScope = true;}};
}

run("independent issuer admits, signs two fresh observations, commits and releases exactly once", async () => {
  const f = await fixture(); const generation = await f.bind();
  assert.equal(await f.issuer.reserve(f.scope), generation);
  await f.issuer.admit(f.scope, generation); await f.issuer.admit(f.scope, generation);
  await f.commit();
  assert.equal(await f.issuer.settle(f.scope, generation, "afterCommit"), "committed");
  assert.equal(await f.issuer.settle(f.scope, generation, "afterCommit"), "committed");
  assert.equal(f.restored, 1);
  assert.equal((await f.hold.get()).get("state"), "released");
  await assert.rejects(f.issuer.reserve(f.scope));
});

run("incomplete provider evidence and changed backend approval cannot publish a held marker", async () => {
  const f = await fixture(); const g = await f.bind(); f.setDrain(1);
  await assert.rejects(f.issuer.admit(f.scope, g));
  assert.equal((await f.hold.get()).get("state"), "preparing");
  f.setDrain(0); f.revokeApproval(); await assert.rejects(f.issuer.admit(f.scope, g));
  assert.equal(await f.issuer.settle(f.scope, g, "abandon"), "abandoned");
});

run("lost commit response leaves providers held until revocation is reread", async () => {
  const f = await fixture(); const g = await f.bind(); await f.issuer.admit(f.scope, g); await f.commit();
  f.unknownCommit(); await assert.rejects(f.issuer.settle(f.scope, g, "afterCommit"), /acknowledgement lost/);
  assert.equal((await f.hold.get()).get("state"), "revoked"); assert.equal(f.restored, 0);
  assert.equal(await f.issuer.settle(f.scope, g, "afterCommit"), "committed"); assert.equal(f.restored, 1);
});

run("revocation wins against an admitted consumer before its commit", async () => {
  const f = await fixture(); const g = await f.bind(); await f.issuer.admit(f.scope, g);
  await assert.rejects(f.commit(() => f.issuer.settle(f.scope, g, "abandon")));
  assert.equal((await f.journal.get()).exists, false);
  assert.equal((await f.hold.get()).get("state"), "released");
  assert.equal(f.restored, 1);
});

run("a lost provider restoration response blocks competitors until the same generation is settled", async () => {
  const f = await fixture(); const g = await f.bind(); await f.issuer.admit(f.scope, g);
  await assert.rejects(f.issuer.settle(f.scope, g, "afterCommit")); assert.equal(f.restored, 0);
  f.unknownRestore(); await assert.rejects(f.issuer.settle(f.scope, g, "abandon"), /acknowledgement lost/);
  assert.equal((await f.hold.get()).get("state"), "revoked");
  const next = {...f.scope, recoveryId: randomUUID()};
  await assert.rejects(f.bind(next)); assert.equal(f.restored, 1);
  await f.issuer.settle(f.scope, g, "abandon");
  const nextGen = await f.bind(next); assert.notEqual(nextGen, g);
  assert.equal(await f.issuer.settle(f.scope, g, "abandon"), "abandoned");
  assert.equal((await f.hold.get()).get("generation"), nextGen);
  assert.equal(f.restored, 1);
});

run("an ambiguous admission retries the existing generation without rewriting its record", async () => {
  const f = await fixture(); const g = await f.bind(); f.unknownCommit();
  await assert.rejects(f.issuer.admit(f.scope, g), /acknowledgement lost/);
  const before = await f.hold.get(); assert.equal(before.get("state"), "held");
  await f.issuer.admit(f.scope, g);
  const after = await f.hold.get(); assert.ok(before.updateTime.isEqual(after.updateTime));
  await f.commit(); assert.equal(await f.issuer.settle(f.scope, g, "afterCommit"), "committed");
});

run("controller refuses other projects, databases and books before reserving a record", async () => {
  for (const overrides of [{projectId: "foreign-project"}, {databaseId: "foreign-db"},
    {projectId: "reguerta-9f27f"}]) {
    const f = await fixture(overrides);
    await assert.rejects(f.issuer.reserve(f.scope), /coverage_workbook_controller_conflict/);
    assert.equal((await f.hold.get()).exists, false);
  }
});
