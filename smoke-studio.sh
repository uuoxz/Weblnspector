#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
: "${RHINO_JAR:=/usr/share/java/rhino.jar}"
[[ -f "$RHINO_JAR" ]] || { echo 'Set RHINO_JAR to Rhino jar' >&2; exit 1; }
tmp=$(mktemp -d);trap 'rm -rf "$tmp"' EXIT
src=app/src/main/java/com/uuoxz/webinspector
kotlinc -cp "$RHINO_JAR" "$src/HttpEngine.kt" "$src/StudioCore.kt" "$src/ScriptEngine.kt" tests/StudioSmoke.kt -include-runtime -d "$tmp/smoke.jar"
java -cp "$tmp/smoke.jar:$RHINO_JAR" com.uuoxz.webinspector.StudioSmokeKt
