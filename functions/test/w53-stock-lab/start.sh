#!/bin/bash
set -eu
umask 077
cd "$(dirname "$0")"
base="$(cd ../.. && pwd)"
stage="$(mktemp -d)"
trap 'rm -rf "$stage"' EXIT
mkdir "$stage/worker"
cp emulator.json "$stage/firebase.json"
cp lab.rules "$stage/"
only=firestore,functions
entry=index
reopen=false
cp ../../w53-develop/report/rejection.cjs rejected.cjs inspection.cjs settlement.cjs ../../w53-develop/ledger-plan.cjs "$stage/worker/"
mode="${1:-}"
case "$mode" in
  producer|portal|portal-stock|last-unit|lease|atomic)
    entry=ledger
    if [[ "$mode" == atomic ]]; then entry=atomic; cp ../../w53-develop/checkout-rejection.cjs ledger.cjs last-unit.cjs cycle.cjs "$stage/worker/"; fi
    if [[ "$mode" == lease ]]; then entry=lease; cp ledger.cjs "$stage/worker/"; fi
    only=firestore,functions,auth
    node -e 'const f=require("./emulator.json"); f.emulators.auth={host:"127.0.0.1",port:52944}; console.log(JSON.stringify(f))' > "$stage/firebase.json"
    node integrated-rules.cjs "$1" > "$stage/lab.rules"
    shift
    ;;
  ledger)
    entry=ledger
    node integrated-rules.cjs ledger > "$stage/lab.rules"
    shift
    ;;
  integrated|reopen)
    entry=integrated
    if [[ "$1" == reopen ]]; then reopen=true; fi
    node integrated-rules.cjs "$1" > "$stage/lab.rules"
    shift
    ;;
  balance)
    entry=balance
    cp balance.rules "$stage/lab.rules"
    shift
    ;;
esac
cp "$entry.cjs" "$stage/worker/index.cjs"
ln -s "$base/node_modules" "$stage/worker/node_modules"
node - "$base" > "$stage/worker/package.json" <<'JS'
const {dependencies} = require(process.argv[2] + "/package.json");
console.log(JSON.stringify({main: "index.cjs", engines: {node: "22"}, private: true, dependencies}));
JS
cd "$stage"
unset GOOGLE_APPLICATION_CREDENTIALS FIREBASE_CONFIG FIREBASE_TOKEN
export FIREBASE_EMULATORS_PATH="${FIREBASE_EMULATORS_PATH:-$HOME/.cache/firebase/emulators}"
export HOME="$stage" CLOUDSDK_CONFIG="$stage/gcloud" METADATA_SERVER_DETECTION=none
cli="$base/node_modules/.bin/firebase"
suite=verify
if [[ "$entry" == ledger ]]; then suite=verify-ledger; fi
if [[ "$entry" == integrated ]]; then suite=verify-integrated; fi
if [[ "$only" == firestore,functions,auth ]]; then suite=verify-producer; fi
if [[ "$mode" == portal || "$mode" == portal-stock ]]; then suite=verify-portal; fi
if [[ "$mode" == portal-stock ]]; then export W01_PORTAL_CHECKOUT=1; else unset W01_PORTAL_CHECKOUT; fi
if [[ "$mode" == atomic ]]; then suite=verify-atomic; fi
if [[ "$mode" == last-unit ]]; then suite=verify-last-unit; fi
if [[ "$mode" == lease ]]; then suite=verify-lease; fi
if [[ "$entry" == balance ]]; then suite=verify-balance; fi
if [[ "$reopen" == false && "$entry" == integrated && "${1:-}" == report ]]; then
  suite=verify-report
  set -- verify
fi
if [[ "$reopen" == true && "${1:-verify}" != verify ]]; then exit 2; fi
if [[ "$mode" == portal && "${1:-}" == serve ]]; then
  "$cli" emulators:exec --only "$only" --project demo-w53-lab \
    "node '$base/test/w53-stock-lab/$suite.cjs' serve"
elif [[ "${1:-}" == verify ]]; then
  "$cli" emulators:exec --only "$only" --project demo-w53-lab \
    "node '$base/test/w53-stock-lab/$suite.cjs' $reopen"
else
  "$cli" emulators:start --only "$only" --project demo-w53-lab
fi
