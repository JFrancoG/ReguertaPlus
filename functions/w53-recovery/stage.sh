#!/bin/bash
set -eu
cd "$(dirname "$0")/.."
dest=${1:?Provide a new private staging directory}
case "$dest" in /*) ;; *) exit 2 ;; esac
mkdir "$dest"
mkdir -p "$dest"/functions/{w53-recovery,w53-watch,w53-develop}
cp w53-develop/{audit,close}.cjs "$dest/functions/w53-develop/"
cp w53-watch/validate.cjs "$dest/functions/w53-watch/"
cp w53-recovery/{index,recovery,runner}.cjs "$dest/functions/w53-recovery/"
cp w53-develop/package{,-lock}.json "$dest/functions/"
cp w53-recovery/firebase.json "$dest/"
cd "$dest/functions"
node -e 'const fs=require("fs"),p=require("./package.json");p.main="w53-recovery/index.cjs";fs.writeFileSync("package.json",JSON.stringify(p,null,2))'
npm ci --ignore-scripts --no-audit --no-fund
