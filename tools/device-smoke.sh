#!/usr/bin/env bash
set -euo pipefail
if [[ $# != 2 ]]; then echo 'Usage: bash tools/device-smoke.sh SERIAL APK' >&2; exit 2; fi
serial=$1; apk=$2; [[ -s "$apk" ]]; pkg=com.uuoxz.webinspector
adb -s "$serial" get-state
sdk=$(adb -s "$serial" shell getprop ro.build.version.sdk | tr -d '\r')
echo "API $sdk; installing APK on explicitly selected device"
adb -s "$serial" install -r "$apk"
adb -s "$serial" shell am force-stop "$pkg"
start=$(adb -s "$serial" shell am start -W -n "$pkg/.MainActivity" | tr -d '\r')
printf '%s\n' "$start"
grep -q '^Status: ok$' <<< "$start" || { echo 'Activity failed to start' >&2; exit 1; }
if grep -qiE 'Error:|Exception:|Status: timeout' <<< "$start"; then exit 1; fi
pid=$(adb -s "$serial" shell pidof "$pkg" | tr -d '\r'); [[ -n "$pid" ]]
sleep 8
current=$(adb -s "$serial" shell pidof "$pkg" | tr -d '\r'); [[ "$pid" == "$current" ]] || { echo 'App process exited or restarted' >&2; exit 1; }
# Check current resumed activity, not an arbitrary process with the same UID.
activities=$(adb -s "$serial" shell dumpsys activity activities)
if ! grep -E 'mResumedActivity|topResumedActivity|ResumedActivity' <<< "$activities" | grep -Fq "$pkg/.MainActivity"; then
  echo 'MainActivity is not the resumed activity' >&2; exit 1
fi
echo 'Activity launch and process survival verified. Feature integration tests still required.'
