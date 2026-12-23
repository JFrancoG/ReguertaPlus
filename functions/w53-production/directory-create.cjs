"use strict";
const {inspect, directory} = require("./directory-preview.cjs");

// Caller owns the transaction. No upsert, partial fill or replay.
async function stageCreates(tx, db, reviewedFingerprint) {
  const {desired, summary} = await inspect(tx, db);
  if (summary.existing !== 0 || summary.create !== 33 || desired.size !== 33) throw Error("NOT_EMPTY");
  if (summary.fingerprint !== reviewedFingerprint) throw Error("DRIFT");
  const target = db.collection(directory);
  for (const [id, profile] of desired) tx.create(target.doc(id), profile);
  return summary;
}
module.exports = {stageCreates};
