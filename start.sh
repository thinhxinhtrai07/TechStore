#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
if [ ! -f dist/TechStore.jar ]; then bash scripts/build.sh; fi
exec java -cp 'dist/TechStore.jar:lib/*:target/lib/*' vn.techstore.Main "$@"
