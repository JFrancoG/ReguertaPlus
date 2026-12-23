"use strict";
const {Firestore} = require("@google-cloud/firestore");
const {createHash} = require("node:crypto");
const {isDeepStrictEqual: same} = require("node:util");
const {plan, legacy, plus} = require("../scripts/w53-parity.cjs");
const {buildMemberDirectoryDocument: projectMember} = require("../lib/member-directory.js");

const project = "reguerta-9f27f";
const directory = "production/plus-collections/memberDirectory";
const fields = ["displayName", "name", "surname", "companyName", "company_name", "company",
  "roles", "isActive", "isAdmin", "isProducer", "producerCatalogEnabled", "isCommonPurchaseManager",
  "producerParity", "ecoCommitment.mode", "ecoCommitment.parity"];
const check = (ok, code) => { if (!ok) throw Error(code); };
const parity = new Map([["par", "even"], ["impar", "odd"]]);

function simulate(left, users, existing) {
  // Use the pre-rotation guard, never its proposed changes.
  const cohort = plan(left, users);
  const desired = new Map(), missing = [];
  const consumers = {even: 0, odd: 0}, producers = {even: 0, odd: 0};
  let managers = 0, biweeklyManagers = 0, producerRoles = 0, inactive = 0;
  for (const id of [...users.keys()].sort()) {
    const source = users.get(id), row = projectMember(id, source);
    if (!source.isActive) {
      check(!row && !existing.has(id), "INACTIVE_IN_DIRECTORY");
      inactive++;
      continue;
    }
    const original = left.get(id);
    check(row && row.userId === id && row.displayName && row.isActive && original, "PROFILE");
    const consumer = parity.get(original.typeConsumer) ?? null;
    const producer = parity.get(original.typeProducer) ?? null;
    check(row.ecoCommitment.mode === (consumer ? "biweekly" : "weekly") &&
      row.ecoCommitment.parity === consumer && row.producerParity === producer, "PARITY");
    check(row.roles.includes("member") && row.roles.includes("producer") === original.isProducer &&
      row.isCommonPurchaseManager === (original.typeProducer === "compras"), "ROLES");
    if (consumer) consumers[consumer]++;
    if (producer) producers[producer]++;
    if (row.roles.includes("producer")) producerRoles++;
    if (row.isCommonPurchaseManager) {
      managers++;
      if (consumer) biweeklyManagers++;
    }
    if (existing.has(id)) check(same(existing.get(id), row), "DIRECTORY_DRIFT");
    else missing.push(id);
    desired.set(id, row);
  }
  check(existing.size + missing.length === desired.size, "ORPHAN");
  check(desired.size === 33 && inactive === 1 && biweeklyManagers === 2, "COHORT");
  return {desired, missing, summary: {legacy: left.size, plus: users.size, active: desired.size,
    inactive, legacyOnly: cohort.counts.legacyOnly, existing: existing.size, create: missing.length,
    updates: 0, deletes: 0, consumers, producers, managers, biweeklyManagers, producerRoles,
    parityFingerprint: cohort.digest}};
}

async function preview(db) {
  check(db.projectId === project, "PROJECT");
  return db.runTransaction(async tx => (await inspect(tx, db)).summary, {readOnly: true});
}

async function inspect(tx, db) {
  const versions = [];
  async function read(path, mask) {
    const col = db.collection(path);
    const snap = await tx.get((mask ? col.select(...mask) : col).limit(101));
    check(snap.size <= 100, "LIMIT");
    return new Map(snap.docs.map(d => {
      versions.push([d.ref.path, d.updateTime.seconds, d.updateTime.nanoseconds]);
      return [d.id, d.data()];
    }));
  }
  const left = await read(legacy, ["typeConsumer", "typeProducer", "isProducer", "isActive"]);
  const users = await read(plus, fields);
  const sourceCount = versions.length;
  const existing = await read(directory);
  const {desired, summary} = simulate(left, users, existing);
  const replay = simulate(left, users, desired);
  check(!replay.missing.length, "REPLAY");
  const digest = rows => createHash("sha256").update(JSON.stringify([rows, [...desired]])).digest("hex");
  return {desired, summary: {...summary, replayCreates: replay.missing.length,
    sourceFingerprint: digest(versions.slice(0, sourceCount)), fingerprint: digest(versions)}};
}
if (require.main === module) {
  check(!process.env.FIRESTORE_EMULATOR_HOST && process.argv.length === 3 &&
    process.argv[2] === "--read-production", "SCOPE");
  const db = new Firestore({projectId: project, databaseId: "(default)"});
  preview(db).then(console.log).catch(e => {
    console.error("Directory preview blocked", /^[A-Z_]+$/.test(e.message) ? e.message : "CHECK_INPUTS");
    process.exitCode = 1;
  }).finally(() => db.terminate());
}
module.exports = {preview, simulate, inspect, directory, fields};
