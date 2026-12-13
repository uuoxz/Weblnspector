#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
tmp=$(mktemp -d);trap 'rm -rf "$tmp"' EXIT
src=app/src/main/java/com/uuoxz/webinspector
kotlinc "$src/ProCore.kt" "$src/CodeProCore.kt" tests/CodeProSmoke.kt -include-runtime -d "$tmp/smoke.jar"
java -jar "$tmp/smoke.jar"
