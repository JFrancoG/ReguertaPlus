"use strict";

const assert = require("node:assert/strict");
const {test} = require("node:test");
const {runDevelopCoverageAcceptanceOperator: run} =
  require("../lib/shift-coverage-acceptance-operator.js");

const command = {mode: "prepare", operationId: "accept-id", recoveryId: "inspect-id"};
const settings = {SHIFT_COVERAGE_DEVELOP_ENABLED: "true",
  SHIFT_COVERAGE_DEVELOP_MEMBERS: JSON.stringify(["admin"]),
  SHEETS_SPREADSHEET_ID_DEVELOP: "develop-test-book",
  SHEETS_SPREADSHEET_ID_PRODUCTION: "another-test-book",
  SHIFT_SHEETS_ALIASES_DEVELOP: JSON.stringify([{seasonStartYear: 2026, title: "Delivery", type: "delivery"}])};
const fixture = (options = {}) => {
  const projectId = options.projectId ?? "reguerta-9f27f";
  const calls = [];
  const input = {settings: {...settings, ...options.settings},
    firestore: {projectId, databaseId: options.databaseId ?? "(default)",
      async runTransaction() { throw new Error("unexpected_firestore"); }},
    files: {async get() { throw new Error("unexpected_drive"); }},
    sheets: {async get() { throw new Error("unexpected_sheets"); }},
    auth: {async verifyIdToken(token, checkRevoked) {
      calls.push({token, checkRevoked});
      if (options.authError) throw new Error("revoked");
      return {uid: "admin-uid", aud: options.audience ?? projectId,
        email_verified: options.emailVerified ?? true};
    }}};
  return {input, calls};
};

test("operator rejects a different project, database, or unknown command before any authenticated read", async () => {
  for (const opts of [{databaseId: "other"}, {projectId: "different"}]) {
    const {input, calls} = fixture(opts);
    await assert.rejects(run(input, "Bearer local-test", command), {code: "coverage_reconciliation_develop_required"});
    assert.equal(calls.length, 0);
  }
  const {input} = fixture();
  await assert.rejects(run(input, "Bearer local-test", {...command, mode: "send"}), {code: "coverage_reconciliation_invalid_command"});
});

test("operator keeps an unpublished participant set closed before resolving the session", async () => {
  const {input, calls} = fixture({settings: {SHIFT_COVERAGE_DEVELOP_ENABLED: "false"}});
  await assert.rejects(run(input, "Bearer local-test", command), {code: "coverage_unavailable"});
  assert.equal(calls.length, 0);
});

test("operator checks revocation, token audience and verified email before resolving a member", async () => {
  for (const [options, code] of [[{authError: true}, "unauthenticated"],
    [{audience: "different"}, "unauthenticated"], [{emailVerified: false}, "coverage_admin_required"]]) {
    const {input, calls} = fixture(options);
    await assert.rejects(run(input, "Bearer local-test", command), {code});
    assert.deepEqual(calls, [{token: "local-test", checkRevoked: true}]);
  }
});
