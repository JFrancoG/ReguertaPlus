const test = require("node:test");
const assert = require("node:assert/strict");
const {createShiftPlanningDigest: digest} = require("../lib/shift-planning-digest.js");
const {controllerFixture} = require("./shift-coverage-workbook-fence-fixture.cjs");

const sheetDigest = (label) => "shift-sheets:v1:sha256:" + digest(label).slice(-64);
const scope = {environment: "develop", workbookId: "sample-book", operationId: "accept-1", recoveryId: "recover-1",
  actorId: "admin", caseId: "case-1", caseRevision: 4, effectsDigest: digest("effect"),
  submissionDigest: digest("submission"), sourceDigest: digest("source"), projectionDigest: sheetDigest("rows"),
  requestDigest: sheetDigest("request"), evidenceDigest: digest("evidence"), stateRevision: 2, writeEpoch: 2,
  authorityDigest: digest({schemaVersion: 1, stateRevision: 2, writeEpoch: 2,
    activeRevision: "bundle-1", activeDigest: digest("bundle-1")})};
const image = {workbookRevision: "317", workbookDigest: scope.projectionDigest};
function fixture(options = {}) {
  let sequence = 0, data, now = 1000000;
  const stamp = (id) => ({id, isEqual: (other) => other.id === id});
  const snapshot = () => ({exists: data !== undefined, data: () => structuredClone(data),
    updateTime: stamp(sequence), readTime: {toMillis: () => now}});
  const ref = {get: snapshot, create: (d) => {assert.equal(data, undefined); data = d; sequence++;}};
  const firestore = {doc: (path) => {assert.match(path, /^develop\/plus-collections\//); return ref;}};
  const controller = controllerFixture({scope, firestore, clock: () => now, ...options});
  return {...controller, tx: {get: (document) => {assert.equal(document, ref); return snapshot();}},
    revoke: () => {data = {...data, state: "revoked"}; sequence++;},
    replace: () => {data = controller.record; sequence++;}, advance: (n) => {now += n;},
    run: async (action) => {await controller.acquire();
      return controller.fence.withFence(scope, action);}
  };
}

test("fresh signed technical drain and current owner agreement admit the same transaction", async () => {
  const f = fixture();
  let signaturesChecked;
  const value = await f.run(async (held) => {
    await held.recheck(image);
    await held.assertHeldInTransaction(f.tx);
    signaturesChecked = held;
    return "committed";
  });
  assert.equal(value, "committed");
  await assert.rejects(signaturesChecked.assertHeldInTransaction(f.tx));
});

const failures = [
  ["untrusted signature", () => ({signature: Buffer.alloc(64).toString("base64")})],
  ["stale challenge", (p) => {p.challenge = "previous";}],
  ["missing runtime", (p) => {p.controls = p.controls.filter((c) => c.writerId !== "worker-shift-coverage-effects");}],
  ["previous owner agreement", (p) => {p.ownerAgreement.payload.intent.operations[0].operationId = "previous";}],
  ["owner withdrawal", (p) => {p.ownerObservation.agreementStatus = "withdrawn";}],
  ["human's automated OAuth omitted", (p) => {p.controls.find((c) => c.writerId ===
    "workbook-api-oauth-and-service-accounts").census.pop();}],
  ["unknown writer", (p) => {p.controls[0].census[0].unresolved = 1;}],
  ["in-flight historical write", (p) => {p.controls[0].inFlightWorkCount = 1;}],
  ["unsettled submission", (p) => {p.controls[0].drain.unresolved = 1;}],
  ["mismatched settled writing set", (p) => {p.controls[0].drain.settledWritesDigest = digest("changed");}],
  ["stale provider readback", (p) => {p.controls[0].finalReadBackAtMillis--;}],
];
for (const [name, hook] of failures) {
  test(name + " refuses the guarded action", async () => {
    const f = fixture({hook});
    let called = false;
    await assert.rejects(f.run(async () => {called = true;}));
    assert.equal(called, false);
  });
}

test("a source lost after Sheets read stops release of the inbox", async () => {
  const f = fixture({hook: (p, n) => {if (n === 2) p.ownerObservation.unresolvedWriteCount = 1;}});
  await assert.rejects(f.run(async (held) => {await held.recheck(image); await held.assertHeldInTransaction(f.tx);}));
});
for (const changed of [{...image, workbookRevision: "318"}, {...image, workbookDigest: sheetDigest("other-rows")}]) {
  test("signed control must bind the actual Sheets read " + changed.workbookRevision, async () => {
    const f = fixture();
    await assert.rejects(f.run(async (held) => {await held.recheck(changed);}));
  });
}
test("durable revocation cannot be hidden by restoring the same record fields", async () => {
  const f = fixture();
  await assert.rejects(f.run(async (held) => {
    await held.recheck(image); f.revoke(); f.replace(); await held.assertHeldInTransaction(f.tx);
  }));
});
test("proof expires before a delayed transaction", async () => {
  const f = fixture();
  await assert.rejects(f.run(async (held) => {
    await held.recheck(image); f.advance(61000); await held.assertHeldInTransaction(f.tx);
  }));
});
test("reserve the owner's time for the whole server transaction lifetime", async () => {
  const f = fixture({duration: 269999});
  await assert.rejects(f.run(async (held) => {await held.recheck(image); await held.assertHeldInTransaction(f.tx);}));
});
test("both a fresh recheck and transactional control read are mandatory", async () => {
  for (const check of [async (held, tx) => held.assertHeldInTransaction(tx), async (held) => held.recheck(image)]) {
    const f = fixture();
    await assert.rejects(f.run((held) => check(held, f.tx)));
  }
});
