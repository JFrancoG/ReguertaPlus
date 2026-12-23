#!/bin/bash
set -eu
cd "$(dirname "$0")/.."
dest=${1:?Provide a new absolute staging directory}
case "$dest" in /*) ;; *) exit 2 ;; esac
mkdir "$dest"
mkdir -p "$dest"/functions/{lib,w53-develop,w53-watch,w53-rotation,w53-rotation-check}
cp lib/member-directory.js "$dest/functions/lib/"
cp w53-develop/{audit,close}.cjs "$dest/functions/w53-develop/"
cp w53-watch/validate.cjs "$dest/functions/w53-watch/"
cp w53-rotation/{plan,rotate,preview}.cjs "$dest/functions/w53-rotation/"
cp w53-rotation-check/{verify,index}.cjs "$dest/functions/w53-rotation-check/"
cp w53-develop/package{,-lock}.json "$dest/functions/"
cp w53-rotation-check/firebase.json "$dest/"
cd "$dest/functions"
echo 'exports.verifyW53RotationDevelop = require("./w53-rotation-check/index.cjs").verifyW53RotationDevelop;' > index.cjs
npm ci --ignore-scripts --no-audit --no-fund
