#!/bin/bash
set -euo pipefail
umask 077
cd "$(dirname "$0")"
dest=${1:?new absolute path}
[[ "$dest" == /* ]]
mkdir "$dest" "$dest/functions"
cp firebase.json "$dest/"
cp ../w53-watch/package{,-lock}.json ../lib/member-directory.js index.cjs check.cjs "$dest/functions/"
cd "$dest/functions"
node -e 'console.log(JSON.stringify({start: Date.now()}))' > window.json
npm ci --ignore-scripts --no-audit --no-fund
mkdir "$dest/tests"
cp check.cjs member-directory.js "$dest/tests/"
cp "$OLDPWD"/{check.test,alerts}.cjs "$dest/tests/"
node --test "$dest/tests/check.test.cjs"
