"use strict";
const assert = require("node:assert/strict");

// Replace the broad grant in memory. An additional restrictive match cannot veto it.
function candidate(source) {
  const block = /match \/\{env\}\/collections\/\{collectionId\}\/\{document=\*\*\} \{\s+allow read, write: if ([^;]+);\s+\}/g;
  assert.equal([...source.matchAll(block)].length, 1);
  return source.replace(block, (_, original) => `
    function acceptsLegacySession() {
      let gate = /databases/$(database)/documents/develop/w53Gate;
      return !exists(gate) || (get(gate).data.open == true &&
        request.auth.token.auth_time > get(gate).data.cutoff);
    }
    match /{env}/collections/{collectionId}/{document=**} {
      allow read: if ${original};
      allow write: if (${original}) && (env != 'develop' ||
        !(collectionId in ['orders', 'orderLines', 'products']) || acceptsLegacySession());
    }`);
}

module.exports = {candidate};
