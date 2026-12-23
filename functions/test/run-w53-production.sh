#!/bin/bash
set -euo pipefail
umask 077
cd "$(dirname "$0")/.."
base="$PWD"
unset GOOGLE_APPLICATION_CREDENTIALS FIREBASE_CONFIG FIREBASE_TOKEN
export METADATA_SERVER_DETECTION=none
stage="$(mktemp -d)"
trap 'rm -rf "$stage"' EXIT
npm run build
bash w53-production/stage.sh "$stage/bundle"
bash w53-production-portal/stage.sh "$stage/portal"
cp -R "$stage/portal/functions/"{w53-production-portal,w53-develop,w53-review-backup} "$stage/bundle/functions/"
cp w53-production-portal/policies.cjs "$stage/bundle/functions/w53-production-portal/"
mkdir "$stage/bundle/functions/test" "$stage/home"
cp w53-production/policies.cjs "$stage/bundle/functions/w53-production/"
cp test/w53-mailbox.py test/w53-production*.cjs "$stage/bundle/functions/test/"
cp test/w53-recovery-lab/{deny.rules,emulator.json} "$stage/"
export FIREBASE_EMULATORS_PATH="${FIREBASE_EMULATORS_PATH:-$HOME/.cache/firebase/emulators}"
export HOME="$stage/home" CLOUDSDK_CONFIG="$stage/home/gcloud" XDG_CONFIG_HOME="$stage/home/config"
cd "$stage"
"$base/node_modules/.bin/firebase" emulators:exec --config emulator.json --only firestore \
  --project demo-reguerta-w53 'node --test bundle/functions/test/w53-production*.test.cjs'
