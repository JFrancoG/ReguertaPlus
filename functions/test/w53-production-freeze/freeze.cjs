"use strict";
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");

// An indefinite hold. No automatic W01 stock release: the legacy decrement has no cycle.
const cutoff = Date.parse("2027-01-04T00:00:00+01:00");
function beforeClose(simulated) {
  const clock = simulated ? "get(/databases/$(database)/documents/production/labClock).data.now" : "request.time";
  return clock + " < timestamp.value(" + cutoff + ")";
}

function candidate(profile, simulated = false) {
  assert.ok(["phase1", "strict"].includes(profile));
  const source = fs.readFileSync(path.join(__dirname, "../../../firestore." + profile + ".rules"), "utf8");
  const block = /match \/\{env\}\/collections\/\{collectionId\}\/\{document=\*\*\} \{\s+allow read, write: if ([^;]+);\s+\}/g;
  const matches = [...source.matchAll(block)];
  assert.equal(matches.length, 1);
  const grant = matches[0][1];
  assert.ok(grant.includes("isLegacyCollection(collectionId)") && grant.includes("isSignedIn()"));
  // Replace the broad grant. A second, narrower match cannot revoke it.
  return source.replace(block, () => `match /{env}/collections/{collectionId}/{document=**} {
      allow read: if ${grant};
      allow write: if (${grant}) && (
        env != 'production' ||
        !(collectionId in ['orders', 'orderLines', 'products']) ||
        ${beforeClose(simulated)}
      );
    }
    // Preserve existing catalog edits without allowing a stock change or replacement by deletion.
    match /{env}/collections/products/{productId} {
      allow update: if env == 'production' && (${grant.replaceAll("collectionId", "'products'")}) &&
        !request.resource.data.diff(resource.data).affectedKeys().hasAny(['stock']);
    }`);
}
module.exports = {candidate, cutoff, beforeClose};
