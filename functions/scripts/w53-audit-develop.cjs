"use strict";
const assert = require("node:assert/strict");
const {readDevelop} = require("../w53-develop/close.cjs");

async function main() {
  assert.deepEqual(process.argv.slice(2), ["--read-develop"]);
  assert.ok(!process.env.FIRESTORE_EMULATOR_HOST);
  console.log(JSON.stringify(await readDevelop(), null, 2));
}

main().catch(() => {
  console.error("Develop audit incomplete. Verify credentials, cohort and input limits.");
  process.exitCode = 1;
});
