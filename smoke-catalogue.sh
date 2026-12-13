#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
: "${RHINO_JAR:=/usr/share/java/rhino.jar}"
tmp=$(mktemp -d);trap 'rm -rf "$tmp"' EXIT
src=app/src/main/java/com/uuoxz/webinspector
kotlinc -cp "$RHINO_JAR" "$src/ScriptEngine.kt" "$src/BuiltinPlugins.kt" tests/BuiltinPluginSmoke.kt -include-runtime -d "$tmp/test.jar"
java -cp "$tmp/test.jar:$RHINO_JAR" com.uuoxz.webinspector.BuiltinPluginSmokeKt
