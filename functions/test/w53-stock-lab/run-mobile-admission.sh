#!/bin/bash
set -euo pipefail
umask 077
cd "$(dirname "$0")"
suite=$PWD
base="$(cd ../.. && pwd)"
stage="$(mktemp -d)"
trap 'rm -rf "$stage"' EXIT
cd "$stage"
unset GOOGLE_APPLICATION_CREDENTIALS FIREBASE_CONFIG FIREBASE_TOKEN W01_PRIVATE_TRIAL
export FIREBASE_EMULATORS_PATH="${FIREBASE_EMULATORS_PATH:-$HOME/.cache/firebase/emulators}"
export HOME="$stage" CLOUDSDK_CONFIG="$stage/gcloud" METADATA_SERVER_DETECTION=none
cat >firebase.json <<'JSON'
{"emulators":{"auth":{"host":"127.0.0.1","port":53277},"firestore":{"host":"127.0.0.1","port":53276},"ui":{"enabled":false},"hub":{"port":4414},"logging":{"port":4514}}}
JSON
"$base/node_modules/.bin/firebase" emulators:exec --only firestore,auth --project demo-w53-review "cd '$suite' && node --test mobile-admission.test.cjs"
