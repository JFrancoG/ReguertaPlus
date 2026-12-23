#!/bin/bash
set -eu
cd "$(dirname "$0")"
dest=${1:?Provide a new absolute staging directory}
case "$dest" in /*) ;; *) exit 2 ;; esac
mkdir "$dest"
mkdir "$dest/functions"
cp firebase.json "$dest/"
cp ../w53-watch/package{,-lock}.json index.cjs backup.cjs "$dest/functions/"
cd "$dest/functions"
npm ci --ignore-scripts --no-audit --no-fund
