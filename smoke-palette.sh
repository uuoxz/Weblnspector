#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
tmp=$(mktemp -d);trap 'rm -rf "$tmp"' EXIT
kotlinc app/src/main/java/com/uuoxz/webinspector/PaletteInput.kt tests/PaletteSmoke.kt -include-runtime -d "$tmp/palette.jar"
java -jar "$tmp/palette.jar"
