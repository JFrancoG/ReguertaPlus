"use strict";
const {FieldValue} = require("@google-cloud/firestore");
const {digest, project, snapshot, start, end} = require("../audit.cjs");
const {path, unpack} = require("../close.cjs");
const {collect, proposal, rehearsal} = require("./report.cjs");
const ledger = path + "/adjustments";
const reasons = new Map([
  ["count", "Recuento físico confirmado"],
  ["producer", "Saldo confirmado por el productor"],
  ["movement", "Movimiento duplicado u omitido comprobado"],
]);

function valid(body, mode) {
  return body && Object.keys(body).sort().join() === "confirm,mode,product,reason,revision,target" &&
    body.mode === mode && body.confirm === true && reasons.has(body.reason) &&
    Number.isSafeInteger(body.target) && body.target >= 0 &&
    typeof body.product === "string" && /^[a-f0-9]{20}$/.test(body.product) &&
    typeof body.revision === "string" && /^[a-f0-9]{64}$/.test(body.revision);
}

function receipt(item, body, uid, name, now) {
  return {product: item.product, name, before: item.observed, after: item.expected,
    delta: item.expected - item.observed, opening: item.initial, units: item.netUnits,
    actor: digest(uid).slice(0, 12), reason: reasons.get(body.reason), revision: body.revision,
    at: now, cutoff: start};
}

function simulate(body) {
  const item = rehearsal().comparison.stock.find((s) => s.product === body.product);
  if (!item || item.revision !== body.revision || item.expected !== body.target) return;
  return {...receipt(item, body, "demo", item.label.name, Date.now()), actor: "Ensayo"};
}

async function apply(db, actor, checkRole, body, expected, clock = Date.now) {
  if (db.projectId !== project || !valid(body, "live")) throw Error("Invalid adjustment");
  return db.runTransaction(async (tx) => {
    if (!await checkRole(tx)) return {code: 403};
    const log = db.doc(ledger + "/" + body.revision);
    const previous = await tx.get(log);
    if (previous.exists) {
      const row = previous.data();
      if (row.uid !== actor.uid || row.product !== body.product || row.after !== body.target ||
          row.reason !== reasons.get(body.reason)) return {code: 409};
      return {code: 200, record: row, repeated: true};
    }
    const now = clock();
    if (now < start || now >= end + 86400000) return {code: 409};
    const saved = (await tx.get(db.doc(path))).data();
    try {
      unpack(saved);
    } catch {
      return {code: 409};
    }
    return snapshot(db, async (data) => {
      const selected = collect(data, now, expected, saved);
      const item = selected.summary.stock.find((s) => s.product === body.product);
      if (!item || item.expected !== body.target ||
          proposal(data, selected, item, now) !== body.revision) return {code: 409};
      const id = selected.products.get(item.product);
      const product = db.doc("develop/collections/products/" + id);
      const current = await tx.get(product);
      if (current.get("stock") !== item.observed || !current.get("name")) return {code: 409};
      const record = receipt(item, body, actor.uid, current.get("name"), now);
      tx.update(product, {stock: item.expected});
      tx.create(log, {...record, uid: actor.uid, baseline: saved.sha256,
        committedAt: FieldValue.serverTimestamp()});
      return {code: 200, record};
    }, {includeClose: true, transaction: tx});
  });
}
async function history(db) {
  if (db.projectId !== project) throw Error("Unexpected project");
  const docs = await db.collection(ledger).orderBy("committedAt", "desc").limit(30).get();
  return docs.docs.map((d) => ({...d.data(), at: d.get("committedAt").toMillis()}));
}
module.exports = {valid, simulate, apply, history, reasons, ledger};
