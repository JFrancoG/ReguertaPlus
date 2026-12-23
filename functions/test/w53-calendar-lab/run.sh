#!/bin/bash
set -euo pipefail
umask 077
cd "$(dirname "$0")/../.."
base="$PWD"
export LEGACY_IOS="${LEGACY_IOS:-$HOME/Projects/Bitbucket/ios/Reguerta/Reguerta}"
export LEGACY_ANDROID="${LEGACY_ANDROID:-$HOME/Projects/GitHub/android/Reguerta}"
export GRADLE_CACHE="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
unset GOOGLE_APPLICATION_CREDENTIALS FIREBASE_CONFIG FIREBASE_TOKEN
export METADATA_SERVER_DETECTION=none TZ=Europe/Madrid
export LAB="$(mktemp -d)"
trap 'rm -rf "$LAB"' EXIT
npm run build
cp test/w53-recovery-lab/{deny.rules,emulator.json} "$LAB/"
for REYES in TUE THU; do
export REYES
(
  mkdir -p "$LAB/home"
  export FIREBASE_EMULATORS_PATH="${FIREBASE_EMULATORS_PATH:-$HOME/.cache/firebase/emulators}"
  export HOME="$LAB/home" CLOUDSDK_CONFIG="$LAB/home/gcloud" XDG_CONFIG_HOME="$LAB/home/config"
  cd "$LAB"
  "$base/node_modules/.bin/firebase" emulators:exec --config emulator.json --only firestore \
    --project demo-w53-calendar "node '$base/test/w53-calendar-lab/calendar.cjs' && node '$base/test/w53-calendar-lab/guard.cjs' && node '$base/test/w53-calendar-lab/protection.cjs'"
)
python3 test/w53-calendar-lab/native.py
done
