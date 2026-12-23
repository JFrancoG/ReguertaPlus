"use strict";
const {isDeepStrictEqual: same} = require("node:util");
const {plan, legacy, plus} = require("../scripts/w53-parity.cjs");
const {fields, directory} = require("./directory-preview.cjs");
const {buildMemberDirectoryDocument: projectMember} = require("../lib/member-directory.js");

const {reviewed} = require("./pin.cjs");
const roots = [legacy, plus, directory];
const check = (condition, reason) => {
  if (!condition) throw Error(reason);
};
async function inventory(tx, db) {
  const maps = [];
  for (const [i, root] of roots.entries()) {
    const mask = [["typeConsumer", "typeProducer", "isProducer", "isActive"], fields][i];
    const col = db.collection(root);
    const snap = await tx.get((mask ? col.select(...mask) : col).limit(101));
    check(snap.size <= 100, "LIMIT");
    maps.push(new Map(snap.docs.map((d) => [d.id, d.data()])));
  }
  return maps;
}

function verifyProfiles([left, users, profiles], reverse) {
  const state = plan(left, users, reverse);
  let active = 0;
  for (const [id, user] of users) {
    if (!user.isActive) continue;
    active++;
    const expected = projectMember(id, user);
    check(expected && same(profiles.get(id), expected), "DIRECTORY_DRIFT");
  }
  check(active === 33 && profiles.size === active && state.changes.length === 9, "COHORT");
  return state;
}

function projectSwap(maps, expected = reviewed) {
  const before = verifyProfiles(maps, false);
  check(before.digest === expected, "NOT_APPROVED");
  const next = structuredClone(maps);
  const patches = [];
  for (const [id, a, b] of before.changes) {
    const field = Object.keys(b)[0];
    const value = b[field];
    Object.assign(next[0].get(id), a);
    for (const collection of next.slice(1)) {
      const row = collection.get(id);
      if (field === "ecoCommitment.parity") row.ecoCommitment.parity = value;
      else row.producerParity = value;
    }
    for (const [i, patch] of [a, b, b].entries()) patches.push({path: roots[i] + "/" + id, patch});
  }
  const after = verifyProfiles(next, true);
  return {patches, before: before.digest, after: after.digest};
}
module.exports = {reviewed, inventory, verifyProfiles, projectSwap, check};
