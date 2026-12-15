const {generateKeyPairSync, sign} = require("node:crypto");
const {canonicalShiftPlanningJson, createShiftPlanningDigest: digest} =
  require("../lib/shift-planning-digest.js");
const {createShiftPlanningOwnerMaintenanceAgreement} =
  require("../lib/shift-planning-owner-maintenance.js");
const {coverageWorkbookCensusSources, coverageWorkbookControlManifest, coverageWorkbookOwnerSourceDigest,
  coverageWorkbookFencePath, coverageWorkbookWriterInventory, createCoverageWorkbookFence} =
  require("../lib/shift-coverage-workbook-fence.js");

// Synthetic controller. The ephemeral key never enters the consumer or the database.
// An emulator fixture can supply its actual Firestore and seed the immutable held record.
function controllerFixture({scope, firestore, clock = Date.now, revision = "317",
  activeRevision = "bundle-1", activeDigest = digest("bundle-1"), hook = () => {},
  duration = 900_000, generation = "fixture-generation"}) {
  const {privateKey, publicKey} = generateKeyPairSync("ed25519");
  const started = clock(), scopeDigest = digest(scope);
  const ref = firestore.doc(coverageWorkbookFencePath(scope.workbookId));
  const controls = coverageWorkbookWriterInventory.map(({writerId, requiredState}) => {
    const id = digest([writerId, "control"]);
    return {writerId, state: requiredState, controlRevision: "fixture-1", controlDigest: id,
      initialReadBackRevision: "fixture-1", initialReadBackDigest: id, finalReadBackRevision: "fixture-1",
      finalReadBackDigest: id, closedAtMillis: started - 5, initialReadBackAtMillis: started - 4,
      finalReadBackAtMillis: started, pendingWorkCount: 0, inFlightWorkCount: 0,
      census: coverageWorkbookCensusSources(writerId).map((source) => ({
        source, revision: "r1", resourceSetDigest: digest([source, writerId]), unresolved: 0})),
      drain: {admittedWritesDigest: digest([writerId]), settledWritesDigest: digest([writerId]),
        providerReceiptsDigest: digest(["terminal", writerId]), unresolved: 0}};
  });
  const manifest = coverageWorkbookControlManifest(scopeDigest, generation, controls);
  const participants = [{principalId: "human-owner", role: "owner"}, {principalId: "operator", role: "operator"}];
  const ownerSource = coverageWorkbookOwnerSourceDigest(scope.workbookId, scope.projectionDigest);
  const intent = {agreementId: "agree-" + scope.recoveryId, environment: "develop",
    workbookFileId: scope.workbookId, ownerPrincipalId: "human-owner", participants,
    participantsRevision: "r1", effectiveAuthorityDigest: digest("authority"), sourceRevision: revision,
    sourceDigest: ownerSource, expectedWriteEpoch: scope.writeEpoch,
    expectedActiveRevision: activeRevision, expectedActiveDigest: activeDigest, affectedScopeDigest: scopeDigest,
    operations: [{operationId: scope.recoveryId, kind: "maintenance-entry", manifestDigest: manifest}],
    startsAtMillis: started - 9, endsAtMillis: started + duration, recoveryDeadlineMillis: started + duration,
    permissionControl: null};
  const ownerAgreement = createShiftPlanningOwnerMaintenanceAgreement(intent, participants.map((who) => ({
    ...who, intentDigest: digest(intent), confirmationId: "confirm-" + who.role, confirmedAtMillis: started - 6,
    onlineClosedNoOfflineEdits: true, noManualOrAutomationWrites: true})));
  const owner = {workbookFileId: scope.workbookId, ownerPrincipalId: intent.ownerPrincipalId,
    participantsDigest: digest({revision: intent.participantsRevision, participants}),
    effectiveAuthorityDigest: intent.effectiveAuthorityDigest, sourceRevision: revision,
    sourceDigest: ownerSource, technicalCapability: "retained", permissionWorkflowClosed: true,
    permissionControlEvidenceDigest: null, agreementStatus: "confirmed", ownerActivity: "none-reported",
    unresolvedWriteCount: 0};
  const record = {protocol: "coverage-workbook-exclusive-v1", state: "held", scopeDigest, generation,
    manifestDigest: manifest, ownerAgreementDigest: ownerAgreement.digest};
  let observations = 0;
  const observe = async (_, challenge) => {
    const observedAtMillis = clock();
    const proof = {protocol: record.protocol, challenge, scopeDigest, generation, observedAtMillis,
      workbookRevision: revision, workbookDigest: scope.projectionDigest, ownerAgreement,
      ownerObservation: {...owner, observedAtMillis},
      controls: structuredClone(controls).map((c) => ({...c, finalReadBackAtMillis: observedAtMillis}))};
    const alter = await hook(proof, ++observations);
    const signature = sign(null, Buffer.from(canonicalShiftPlanningJson(proof)), privateKey).toString("base64");
    return {observation: proof, signature: alter?.signature ?? signature};
  };
  const controller = {controllerPublicKey: publicKey, observe};
  return {record, ref, controller, acquire: () => ref.create(record),
    fence: createCoverageWorkbookFence({firestore, ...controller, nowMillis: clock})};
}

module.exports = {controllerFixture};
