#!/bin/bash
set -euo pipefail
umask 077
cd "$(dirname "$0")"
base="$(cd ../.. && pwd)"
stage="$(mktemp -d)"
trap 'rm -rf "$stage"' EXIT
cp ../w53-recovery-lab/{deny.rules,emulator.json} "$stage/"
unset GOOGLE_APPLICATION_CREDENTIALS FIREBASE_CONFIG FIREBASE_TOKEN
export FIREBASE_EMULATORS_PATH="${FIREBASE_EMULATORS_PATH:-$HOME/.cache/firebase/emulators}"
export HOME="$stage" CLOUDSDK_CONFIG="$stage/gcloud" XDG_CONFIG_HOME="$stage/config" METADATA_SERVER_DETECTION=none
cd "$stage"
"$base/node_modules/.bin/firebase" emulators:exec --config emulator.json --only firestore \
  --project demo-w53-freeze "node '$base/test/w53-production-freeze/verify.cjs'"
