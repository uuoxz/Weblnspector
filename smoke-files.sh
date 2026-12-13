#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
TMP=$(mktemp -d); trap 'rm -rf "$TMP"' EXIT
kotlinc app/src/main/java/com/uuoxz/webinspector/FileOperations.kt tests/FileOperationsSmoke.kt -include-runtime -d "$TMP/files.jar"
java -jar "$TMP/files.jar"
