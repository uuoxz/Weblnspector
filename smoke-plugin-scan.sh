#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT
src=app/src/main/java/com/uuoxz/webinspector
kotlinc "$src/UltimateCore.kt" "$src/PluginUpdateCore.kt" "$src/PluginUpdateScan.kt" tests/PluginUpdateScanSmoke.kt -include-runtime -d "$tmp/test.jar"
java -jar "$tmp/test.jar"
