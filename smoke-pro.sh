#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
: "${RHINO_JAR:=/usr/share/java/rhino.jar}"
tmp=$(mktemp -d);trap 'rm -rf "$tmp"' EXIT
src=app/src/main/java/com/uuoxz/webinspector
kotlinc -cp "$RHINO_JAR" "$src/ProCore.kt" "$src/ScriptEngine.kt" tests/ProSmoke.kt -include-runtime -d "$tmp/smoke.jar"
java -cp "$tmp/smoke.jar:$RHINO_JAR" com.uuoxz.webinspector.ProSmokeKt
