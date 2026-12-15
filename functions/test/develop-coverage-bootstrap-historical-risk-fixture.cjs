"use strict";
const {administratorFixture} = require("./shift-planning-administrator-maintenance-fixture.cjs");
const {createShiftPlanningDigest: digest} = require("../lib/shift-planning-digest.js");
const contract = require("../lib/shift-coverage-bootstrap-historical-risk.js");

function coverageBootstrapHistoricalFixture(overrides = {}, target = contract.DEVELOP_COVERAGE_BOOTSTRAP_RISK_TARGET, actorUid = "test-admin") {
  const f = administratorFixture({transitionId: target.operationId,
    expectedAuthoritativeDigest: target.authorityDigest, expectedWorkbookFileId: target.workbookFileId,
    expectedWorkbookRevision: target.workbookRevision, expectedWorkbookDigest: target.workbookDigest,
    expectedStateRevision: 1, expectedWriteEpoch: 1, expectedActiveRevision: "active-rotation",
    expectedActiveDigest: digest("active-rotation"), ...overrides}, {captureControl: true, containedDelivery: true});
  const p = f.evidence.payload, d = p.causalDrain, admin = p.administratorAgreement.payload.intent;
  const predecessors = p.writerControls.filter(c => c.developCapture).map(c => {
    c.pendingWorkCount = null; c.inFlightWorkCount = null;
    return {writerId: c.writerId, sourceDigest: digest({fixtureSource: c.writerId}),
      closureEvidenceDigest: digest({fixtureEvidence: c.writerId}), closedAtMillis: c.closedAtMillis};
  }).sort((a,b) => a.writerId < b.writerId ? -1 : 1);
  f.riskTarget = Object.freeze({...target, historicalPredecessorDigest: digest(predecessors)});
  const risk = {...target, schemaVersion: 1, kind: contract.DEVELOP_COVERAGE_BOOTSTRAP_HISTORICAL_RISK,
    acceptedAtMillis: 315, assessedAtMillis: d.initialQueueReadBackAtMillis, expiresAtMillis: 580,
    operatorPrincipalId: admin.administratorPrincipalIds[0], firebaseActorUidDigest: digest(actorUid),
    confirmationId: "test-bootstrap-risk-ack", causalSetDigest: d.acceptedSetDigest,
    currentSourceDigest: admin.sourceDigest, technicalControlManifestDigest: admin.technicalControlManifestDigest,
    predecessors, legacyUntracked: true, replayAllowed: false, continuingWorkObserved: false};
  delete risk.historicalPredecessorDigest;
  Object.assign(d,{bootstrapHistoricalRisk: risk,drainedAtMillis:null,initialPendingWorkCount:null,
    initialInFlightWorkCount:null,finalPendingWorkCount:null,finalInFlightWorkCount:null});
  f.command.expectedHistoricalRiskDigest = f.scope.expectedHistoricalRiskDigest = digest(risk);
  f.evidence.digest = digest(p);
  return f;
}

// Tests run in an isolated Node test process. Deployment exports no setter or
// alternate target parameter. Only this process substitutes the fixture pin.
async function withCoverageBootstrapFixtureTarget(f, test) {
  const original = contract.DEVELOP_COVERAGE_BOOTSTRAP_RISK_TARGET;
  try {
    contract.DEVELOP_COVERAGE_BOOTSTRAP_RISK_TARGET = f.riskTarget;
    return await test(f);
  } finally { contract.DEVELOP_COVERAGE_BOOTSTRAP_RISK_TARGET = original; }
}
module.exports = {coverageBootstrapHistoricalFixture,withCoverageBootstrapFixtureTarget};
