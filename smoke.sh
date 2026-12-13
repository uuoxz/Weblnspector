#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
tmp=$(mktemp -d);trap 'rm -rf "$tmp"' EXIT
kotlinc app/src/main/java/com/uuoxz/webinspector/HttpEngine.kt tests/HttpSmoke.kt -include-runtime -d "$tmp/smoke.jar"
java --add-modules jdk.httpserver -jar "$tmp/smoke.jar"
