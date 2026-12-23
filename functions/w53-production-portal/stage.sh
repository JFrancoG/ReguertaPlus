#!/bin/bash
set -euo pipefail
umask 077
cd "$(dirname "$0")/.."
dest=${1:?Provide a new absolute staging directory}
[[ "$dest" == /* ]]
mkdir "$dest"
root="$dest/functions"
mkdir -p "$root"/{scripts,w53-develop/report,w53-production,w53-watch,w53-production-portal,w53-review-backup}
cp scripts/legacy-weight.cjs "$root/scripts/"
cp w53-develop/{audit,close,notices,portal}.cjs "$root/w53-develop/"
cp w53-develop/report/{adjust,followup,render,report,review}.cjs w53-develop/report/{controls.js,review.js,portal.js,style.css} "$root/w53-develop/report/"
cp w53-watch/validate.cjs "$root/w53-watch/"
cp w53-review-backup/backup.cjs "$root/w53-review-backup/"
cp w53-production/{archive,preview,pin}.cjs "$root/w53-production/"
cp w53-production-portal/{index,service}.cjs "$root/w53-production-portal/"
cp w53-watch/package{,-lock}.json "$root/"
cp w53-production-portal/firebase.json "$dest/"
cd "$root"
echo 'module.exports = require("./w53-production-portal/index.cjs");' > index.cjs
npm ci --ignore-scripts --no-audit --no-fund
node - <<'JS'
const assert=require("node:assert/strict");
const jobs=require("./index.cjs");
assert.deepEqual(Object.keys(jobs).sort(),["notifyW53EscalationProduction","remindW53ReviewsProduction","w53ReportProduction","watchW53ReviewsProduction"]);
assert.ok(jobs.w53ReportProduction.__endpoint.httpsTrigger);
assert.equal(jobs.notifyW53EscalationProduction.__endpoint.eventTrigger.eventFilterPathPatterns.document,"production/w53Audit2026/reviews/{reviewId}");
for(const [name,minute] of [["remindW53ReviewsProduction",0],["watchW53ReviewsProduction",5]]) {
  const trigger=jobs[name].__endpoint.scheduleTrigger;
  assert.equal(trigger.schedule,minute+" 10 4,11,18 1 *");
  assert.equal(trigger.timeZone,"Europe/Madrid");
}
console.log("Verified private report handler, escalation trigger and two schedules");
JS
