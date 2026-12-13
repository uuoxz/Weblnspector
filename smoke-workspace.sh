#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT
src=app/src/main/java/com/uuoxz/webinspector
kotlinc "$src/ProCore.kt" "$src/CodeProCore.kt" "$src/WorkspaceStore.kt" tests/WorkspaceSmoke.kt -include-runtime -d "$tmp/test.jar"
java -jar "$tmp/test.jar"
