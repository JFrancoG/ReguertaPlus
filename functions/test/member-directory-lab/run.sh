#!/bin/bash
set -euo pipefail
umask 077
cd "$(dirname "$0")/../.."
base="$PWD"
unset GOOGLE_APPLICATION_CREDENTIALS FIREBASE_TOKEN FIREBASE_CONFIG
export METADATA_SERVER_DETECTION=none
npm run build
stage="$(mktemp -d)"
trap 'rm -rf "$stage"' EXIT
mkdir "$stage/worker" "$stage/home"
export FIREBASE_EMULATORS_PATH="${FIREBASE_EMULATORS_PATH:-$HOME/.cache/firebase/emulators}"
export HOME="$stage/home" CLOUDSDK_CONFIG="$stage/home/gcloud" XDG_CONFIG_HOME="$stage/home/config"
cp test/w53-recovery-lab/deny.rules "$stage/"
cp -R lib "$stage/worker/"
ln -s "$base/node_modules" "$stage/worker/node_modules"
node - > "$stage/worker/package.json" <<'JS'
const {dependencies, engines} = require("./package.json");
console.log(JSON.stringify({main: "index.cjs", engines, private: true, dependencies}));
JS
cd "$stage"
cat > worker/index.cjs <<'JS'
exports.onMemberDirectorySourceWritten = require("./lib/index.js").onMemberDirectorySourceWritten;
JS
cat > firebase.json <<'JSON'
{
  "functions": {"source":"worker","runtime":"nodejs22"},
  "firestore": {"rules":"deny.rules"},
  "emulators": {
    "functions":{"host":"127.0.0.1","port":53294},
    "firestore":{"host":"127.0.0.1","port":52938},
    "ui":{"enabled":false}
  }
}
JSON
"$base/node_modules/.bin/firebase" emulators:exec --only firestore,functions \
  --project demo-reguerta-directory "node '$base/test/member-directory-lab/verify.cjs'"
