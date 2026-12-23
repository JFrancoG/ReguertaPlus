"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const {applicationDefault} = require("firebase-admin/app");
const {candidate} = require("./w53-legacy-gate.cjs");

// Simulator only. Pass inline rules and synthetic requests, never a release name.
const url = "https://firebaserules.googleapis.com/v1/projects/reguerta-9f27f:test";
const cutoff = 1799000000;
function scenario(offset, open, expectation) {
  return {
    expectation,
    request: {
      path: "/databases/(default)/documents/develop/collections/orderLines/line",
      method: "create",
      auth: {uid: "example", token: {auth_time: cutoff + offset}},
      resource: {data: {week: 1, userId: "member", orderId: "order", productId: "example", quantity: 1}},
    },
    functionMocks: [
      {function: "exists", args: [{anyValue: {}}], result: {value: true}},
      {function: "get", args: [{anyValue: {}}], result: {value: {data: {open, cutoff}}}},
    ],
  };
}

for (const mode of ["phase1", "strict"]) {
  test(mode + " inline Develop rules simulation", {skip: process.env.W53_INLINE_TEST !== "1"}, async () => {
    const content = candidate(fs.readFileSync(path.join(__dirname, "../../firestore." + mode + ".rules"), "utf8"));
    const testCases = [scenario(-1, true, "DENY"), scenario(1, true, "ALLOW"),
      scenario(1, false, "DENY"), scenario(0, true, "DENY")];
    const token = await applicationDefault().getAccessToken();
    const response = await fetch(url, {
      method: "POST",
      headers: {Authorization: "Bearer " + token.access_token, "Content-Type": "application/json"},
      redirect: "error",
      signal: AbortSignal.timeout(30000),
      body: JSON.stringify({source: {files: [{name: "firestore.rules", content}]}, testSuite: {testCases}}),
    });
    assert.equal(response.status, 200);
    const data = await response.json();
    assert.equal(data.testResults?.length, testCases.length);
    for (const result of data.testResults) {
      assert.equal(result.state, "SUCCESS");
      assert.ok(!result.errorPosition);
      assert.ok(result.functionCalls.some((call) => call.function === "get"));
    }
  });
}
