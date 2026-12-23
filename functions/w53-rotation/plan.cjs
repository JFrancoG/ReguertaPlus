"use strict";
const {fingerprint, evaluate, start, digest} = require("../w53-develop/audit.cjs");
const {buildMemberDirectoryDocument: projectMember} = require("../lib/member-directory.js");
const {isDeepStrictEqual} = require("node:util");

const roots = ["develop/collections/users", "develop/plus-collections/users",
  "develop/plus-collections/memberDirectory"];
const opposite = new Map([["par", "impar"], ["impar", "par"]]);
const canonical = new Map([["par", "even"], ["impar", "odd"]]);
const check = (ok, code) => { if (!ok) throw Error(code); };
const value = (row, key) => key === "ecoCommitment.parity" ? row.ecoCommitment?.parity : row[key];
const fingerprintRows = rows => digest(JSON.stringify(rows));

function plan([legacy, plus, directory], expected) {
  // The audit pins the original Develop identities and roles, not just totals.
  const {swapped} = evaluate({users: legacy, products: new Map(), orders: new Map(),
    lines: new Map()}, start, expected);
  const patches = [], before = [], after = [];
  let active = 0, managers = 0, consumers = 0, producers = 0;
  const ids = [...new Set([...legacy.keys(), ...plus.keys(), ...directory.keys()])].sort();
  for (const id of ids) {
    const a = legacy.get(id), b = plus.get(id), dir = directory.get(id);
    const consumer = opposite.has(a?.typeConsumer), producer = opposite.has(a?.typeProducer);
    if (!b?.isActive) {
      check(!consumer && !producer && !dir, "INACTIVE_OR_ORPHAN");
      continue;
    }
    active++;
    check(dir && isDeepStrictEqual(projectMember(id, b), dir), "DIRECTORY_DRIFT");
    check(consumer === (b.ecoCommitment?.mode === "biweekly") &&
      producer === (b.producerParity != null) && !(consumer && producer), "ROLE_DRIFT");
    if (!consumer && !producer) continue;
    const manager = a.typeProducer === "compras";
    check(b.isCommonPurchaseManager === manager && a.isProducer === (manager || producer) &&
      dir.roles.includes("producer") === a.isProducer, "ROLE_DRIFT");
    if (manager) managers++;
    if (consumer) consumers++;
    else producers++;
    const key = consumer ? "typeConsumer" : "typeProducer";
    const field = consumer ? "ecoCommitment.parity" : "producerParity";
    const old = a[key], next = opposite.get(old);
    check(value(dir, field) === canonical.get(old) &&
      (value(b, field) === canonical.get(old) || (!swapped && consumer && value(b, field) === old)),
    "PARITY_DRIFT");
    for (const [i, k, row, to] of [[0, key, a, next], [1, field, b, canonical.get(next)],
      [2, field, dir, canonical.get(next)]]) {
      const from = value(row, k);
      before.push([i, id, k, from]);
      after.push([i, id, k, to]);
      if (!swapped) patches.push({i, id, key: k, from, to});
    }
  }
  check(active === 43 && consumers === 8 && producers === 2 && managers === 2, "COHORT_DRIFT");
  return {swapped, patches, active, consumers, producers, managers, before: fingerprintRows(before),
    after: fingerprintRows(after), cohort: fingerprint(legacy)};
}

async function inventory(tx, db) {
  const maps = [];
  const fields = [["typeConsumer", "typeProducer", "isProducer"],
    ["displayName", "name", "surname", "roles", "isActive", "isCommonPurchaseManager",
      "producerParity", "producerCatalogEnabled", "ecoCommitment.mode", "ecoCommitment.parity",
      "companyName", "company_name", "company", "isProducer", "isAdmin"]];
  for (const [i, root] of roots.entries()) {
    let q = db.collection(root);
    if (fields[i]) q = q.select(...fields[i]);
    const snap = await tx.get(q.limit(101));
    check(snap.size <= 100, "INVENTORY_LIMIT");
    maps.push(new Map(snap.docs.map(d => [d.id, d.data()])));
  }
  return maps;
}

function simulate(maps, expected) {
  const result = plan(maps, expected);
  check(!result.swapped && result.patches.length === 30, "NOT_ORIGINAL");
  const next = structuredClone(maps);
  for (const {i, id, key, to} of result.patches) {
    const row = next[i].get(id);
    if (key === "ecoCommitment.parity") row.ecoCommitment.parity = to;
    else row[key] = to;
  }
  const post = plan(next, expected);
  check(post.swapped && result.after === post.before && !post.patches.length, "POSTCONDITION");
  return {result, next};
}
module.exports = {roots, plan, inventory, simulate, check};
