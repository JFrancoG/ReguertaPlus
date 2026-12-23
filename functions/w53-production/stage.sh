#!/bin/bash
set -euo pipefail
umask 077
cd "$(dirname "$0")/.."
dest=${1:?Provide a new absolute staging directory}
[[ "$dest" == /* ]]
mkdir "$dest"
mkdir -p "$dest"/functions/{lib,scripts,w53-develop,w53-watch,w53-production}
cp lib/member-directory.js "$dest/functions/lib/"
cp scripts/{legacy-weight,w53-parity}.cjs "$dest/functions/scripts/"
cp w53-develop/{audit,close}.cjs "$dest/functions/w53-develop/"
cp w53-watch/validate.cjs "$dest/functions/w53-watch/"
cp w53-production/{archive,pin,preview,directory-preview,rotation,workflow,notices,index}.cjs "$dest/functions/w53-production/"
cp w53-watch/package{,-lock}.json "$dest/functions/"
cp w53-production/firebase.json "$dest/"
cd "$dest/functions"
echo 'module.exports = require("./w53-production/index.cjs");' > index.cjs
npm ci --ignore-scripts --no-audit --no-fund
node - <<'JS'
const assert = require("node:assert/strict");
const jobs = require("./index.cjs");
const minutes = {watchW53RotationProduction:"0",closeW53Production:"15",verifyW53CloseProduction:"20",recoverW53Production:"25,35,45",
  rotateW53Production:"22,30,40,50",verifyW53RotationProduction:"55"};
assert.deepEqual(Object.keys(jobs).sort(),Object.keys(minutes).sort());
for (const [name, job] of Object.entries(jobs)) {
  const trigger = job.__endpoint.scheduleTrigger;
  assert.equal(trigger.schedule, minutes[name] + (name==="watchW53RotationProduction" ? " 1" : " 0") + " 4 1 *");
  assert.equal(trigger.timeZone, "Europe/Madrid");
}
console.log("Verified six W53 schedules");
JS
