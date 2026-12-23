#!/bin/bash
set -euo pipefail
umask 077
cd "$(dirname "$0")"
base="$(cd ../.. && pwd)"
stage="$(mktemp -d)"
trap 'rm -rf "$stage"' EXIT
# Resolve the same Firestore SDK for both transaction and reader.
mkdir -p "$stage/test/w53-stock-lab" "$stage/w53-develop"
cp ./{issue-trial.test,last-unit,inspection,settlement,ledger-plan,cycle,rejected,rejection,checkout-rejection}.cjs "$stage/test/w53-stock-lab/"
cp ../../w53-develop/{audit,close,notices,checkout-rejection,reserve,ledger-plan}.cjs "$stage/w53-develop/"
cp -R ../../w53-develop/report "$stage/w53-develop/"
ln -s "$base/w53-develop/node_modules" "$stage/node_modules"
cd "$stage"
case "${1:-local}" in
  local)
    unset GOOGLE_APPLICATION_CREDENTIALS FIREBASE_CONFIG FIREBASE_TOKEN W01_PRIVATE_TRIAL
    export FIREBASE_EMULATORS_PATH="$HOME/.cache/firebase/emulators"
    export HOME="$stage" CLOUDSDK_CONFIG="$stage/gcloud" METADATA_SERVER_DETECTION=none
    echo '{"emulators":{"firestore":{"host":"127.0.0.1","port":53276},"ui":{"enabled":false}}}' > firebase.json
    "$base/node_modules/.bin/firebase" emulators:exec --only firestore --project demo-w53-review "node --test test/w53-stock-lab/issue-trial.test.cjs"
    ;;
  develop)
    [[ "${W01_PRIVATE_TRIAL:-}" == reguerta-9f27f && -z "${FIRESTORE_EMULATOR_HOST:-}" ]]
    node --test test/w53-stock-lab/issue-trial.test.cjs
    ;;
  *) exit 2 ;;
esac
