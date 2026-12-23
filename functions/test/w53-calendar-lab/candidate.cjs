"use strict";
const fs = require("node:fs");
const assert = require("node:assert/strict");
const path = require("node:path");

// Fail on source drift rather than leaving an overlapping write grant.
function candidate(profile, simulated = false) {
  assert.ok(["strict", "phase1"].includes(profile));
  let source = fs.readFileSync(path.join(__dirname, "../../../firestore." + profile + ".rules"), "utf8");
  function change(from, to) {
    assert.equal(source.split(from).length, 2, String(from));
    source = source.replace(from, to);
  }
  change('env in ["develop", "production"]', 'env == "develop"');
  let fragment = fs.readFileSync(path.join(__dirname, "window.rules"), "utf8")
    .replace(/@JAN(\d\d)/g, (_, day) => Date.parse("2027-01-" + day + "T00:00:00+01:00"));
  if (simulated) fragment = fragment.replace("request.time", "get(/databases/$(database)/documents/develop/labClock).data.now");
  const legacy = source.match(/match \/\{env\}\/collections\/\{collectionId\}\/\{document=\*\*\} \{\s+allow read, write: if ([^;]+);\s+\}/);
  assert.ok(legacy);
  change(legacy[0], fragment + `
    match /{env}/collections/{collectionId}/{document=**} {
      allow read: if ${legacy[1]};
    }
    match /{env}/collections/{collectionId}/{id} {
      allow write: if (${legacy[1]}) && legacyWrite(collectionId, id);
    }`);
  const order = "orderWrite('plus-collections', orderId, false)";
  const line = "orderWrite('plus-collections', orderLineId, true)";
  if (profile === "strict") {
    for (const kind of ["Create","Update"]) {
      for (const part of ["", "Line"]) {
        const original = "isValidOwnedOrder" + part + kind + "(env)";
        change("if " + original, "if (" + original + " && " + (part ? line : order) + ")");
      }
    }
    for (const part of ["", "Line"]) {
      const owner = "isOrder" + part + "Owner(env, resource.data) || isAdmin(env)";
      change("allow delete: if " + owner + ";", "allow delete: if (" + owner + ") && " + (part ? line : order) + ";");
    }
  } else {
    // A native checkout omits producer fields until the first status transition.
    change("resource.data.producerStatusesByVendor is map ? resource.data.producerStatusesByVendor : {}",
      'resource.data.get("producerStatusesByVendor", {})');
    change("beforeByVendor[actorId] is string ?", 'beforeByVendor.get(actorId, null) is string ?');
    change('resource.data.producerStatus is string ? resource.data.producerStatus : "unread"',
      'resource.data.get("producerStatus", "unread")');
    change("hasValidInitialProducerStatusPayload();", "hasValidInitialProducerStatusPayload() && " + order + ";");
    change("!isProducerStatusMutation() ||", "(!isProducerStatusMutation() && " + order + ") ||");
    change("allow delete: if isSignedIn() && isSupportedEnv(env) && isSupportedDataset(dataset);",
      "allow delete: if isSignedIn() && isSupportedEnv(env) && isSupportedDataset(dataset) && " + order + ";");
    const broad = "match /{env}/{dataset}/{collectionId}/{document=**} {";
    change(broad, `match /{env}/plus-collections/products/{productId} {
      allow update: if isSignedIn() && isSupportedEnv(env) && catalogOwner('vendorId');
    }
    match /{env}/plus-collections/orderlines/{orderLineId} {
      allow write: if isSignedIn() && isSupportedEnv(env) && ${line};
    }
    ${broad}`);
    change('collectionId != "orders" &&', `collectionId != "orders" &&
        (request.method in ['get','list'] || !(collectionId in ['orderlines','config','products'])) &&`);
  }
  return source;
}
module.exports = {candidate};
