"use strict";
const assert = require("node:assert/strict");
const test = require("node:test");
const {createShiftPlanningDigest: digest} = require("../lib/shift-planning-digest.js");
const verification = require("../lib/shift-planning-intake-barrier.js");
const {createDevelopCoverageBootstrapHistoricalBarrierCheckpoint: buildCheckpoint,
  createShiftPlanningAdministratorBarrierCheckpoint: originalCheckpoint} =
  require("../lib/shift-planning-trusted-intake-barrier-adapter.js");
const {coverageBootstrapHistoricalFixture,withCoverageBootstrapFixtureTarget} =
  require("./develop-coverage-bootstrap-historical-risk-fixture.cjs");
const {historicalFixture} = require("./develop-historical-risk-fixture.cjs");
const contract = require("../lib/shift-coverage-bootstrap-historical-risk.js");
const verify = (f,now = 520) => verification.verifyDevelopCoverageBootstrapHistoricalBarrierEvidence(f.evidence, f.command, now);
const risk = f => f.evidence.payload.causalDrain.bootstrapHistoricalRisk;
const reseal = f => {
  f.evidence.digest = digest(f.evidence.payload);
  f.command.expectedHistoricalRiskDigest = f.scope.expectedHistoricalRiskDigest = digest(risk(f));
};

test("only the dedicated verifier bounds the confirmed risk to the exact initializer", async () => {
  const f = coverageBootstrapHistoricalFixture();
  assert.throws(() => verify(f), "synthetic past cannot satisfy actual Develop provenance");
  await withCoverageBootstrapFixtureTarget(f, () => {
    const accepted = verify(f);
    assert.equal(accepted.expiresAtMillis,580);
    assert.equal(accepted.evidence.payload.causalDrain.drainedAtMillis,null);
    assert.equal(contract.developCoverageBootstrapHistoricalRiskDigest(risk(f)), f.command.expectedHistoricalRiskDigest);
    assert.equal(accepted.evidence.payload.causalDrain.bootstrapHistoricalRisk.firebaseActorUidDigest,digest("test-admin"));
    const input = {scope:f.scope,holdRevision:"fixture",evidence:f.evidence};
    assert.equal(buildCheckpoint(input).evidenceDigest,f.evidence.digest);
    assert.throws(() => originalCheckpoint(input));
    for (const fn of [verification.parseShiftPlanningMaintenanceBarrierEvidenceEnvelope,
      verification.parseShiftPlanningAdministratorAgreementIntakeBarrierEvidence]) assert.throws(() => fn(f.evidence));
    for (const fn of [verification.verifyShiftPlanningIntakeBarrierEvidence,
      verification.verifyShiftPlanningAdministratorAgreementIntakeBarrierEvidence]) assert.throws(() => fn(f.evidence,f.command,520));
    assert.throws(() => verify(f,580));
  });
  const old = historicalFixture();
  assert.doesNotThrow(() => verification.verifyShiftPlanningAdministratorAgreementIntakeBarrierEvidence(old.evidence,old.command,520));
  assert.throws(() => verify(old));
});

for (const [name,change] of [
  ["different environment", f => {risk(f).namespace = "production/plus-collections";}],
  ["different operation", f => {risk(f).operationId = "other";}],
  ["different source", f => {risk(f).sourceDigest = digest("other");}],
  ["different decision", f => {risk(f).decisionDigest = digest("other");}],
  ["different plan", f => {risk(f).planDigest = digest("other");}],
  ["extra membership create", f => {risk(f).membershipCreates++;}],
  ["missing receipt", f => {risk(f).receiptCreates = 0;}],
  ["foreign workbook", f => {risk(f).workbookFileId = "other";}],
  ["revision after 313", f => {risk(f).workbookRevision = "314";}],
  ["changed owner frame", f => {risk(f).workbookDigest = digest("other");}],
  ["altered predecessor", f => {risk(f).predecessors[0].closureEvidenceDigest = digest("other");}],
  ["missing predecessor", f => {risk(f).predecessors.pop();}],
  ["changed current evidence", f => {risk(f).currentSourceDigest = digest("other");}],
  ["changed technical manifest", f => {risk(f).technicalControlManifestDigest = digest("other");}],
  ["unconfirmed IAM principal", f => {risk(f).operatorPrincipalId = "user:unknown@example.test";}],
  ["missing application actor", f => {delete risk(f).firebaseActorUidDigest;}],
  ["missing consent", f => {risk(f).confirmationId = "";}],
  ["accepted after assessment", f => {risk(f).acceptedAtMillis = risk(f).assessedAtMillis + 1;}],
  ["consent exceeds administrator window", f => {risk(f).expiresAtMillis = 591;}],
  ["invented inverse", f => {risk(f).inversePlanDigest = digest("none");}],
  ["replay authorized", f => {risk(f).replayAllowed = true;}],
  ["untracked history cleared", f => {risk(f).legacyUntracked = false;}],
  ["continuing work", f => {risk(f).continuingWorkObserved = true;}],
  ["invented drain", f => {f.evidence.payload.causalDrain.drainedAtMillis = 300;}],
  ["invented zero pending work", f => {f.evidence.payload.causalDrain.finalPendingWorkCount = 0;}],
  ["mixed historical variants", f => {f.evidence.payload.causalDrain.historicalRisk = historicalFixture().evidence.payload.causalDrain.historicalRisk;}],
  ["current writer still active", f => {f.evidence.payload.writerControls[0].pendingWorkCount = 1;}],
  ["current technical readback drift", f => {f.evidence.payload.writerControls[0].finalReadBackDigest = digest("changed");}],
]) test("bootstrap risk rejects " + name + " with recomputed envelope", async () => {
  const f = coverageBootstrapHistoricalFixture();
  await withCoverageBootstrapFixtureTarget(f, () => {change(f);reseal(f);assert.throws(() => verify(f));});
});

test("the independently pinned command detects substituted risk consent and actor", async () => {
  const f = coverageBootstrapHistoricalFixture();
  await withCoverageBootstrapFixtureTarget(f, () => {
    risk(f).confirmationId = "other-consent"; risk(f).firebaseActorUidDigest = digest("other-actor");
    f.evidence.digest = digest(f.evidence.payload);
    assert.throws(() => verify(f));
  });
});
