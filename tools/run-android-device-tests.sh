#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"; cd "$ROOT"
command -v adb >/dev/null || { echo 'adb is required (Termux: pkg install android-tools)' >&2; exit 2; }
adb get-state >/dev/null 2>&1 || { echo 'No authorized Android device. Enable USB/wireless debugging and verify: adb devices' >&2; exit 2; }
# This builds only the app/test artifacts required by Android instrumentation; it does not create a release APK.
./gradlew --no-daemon --stacktrace :app:connectedDebugAndroidTest
