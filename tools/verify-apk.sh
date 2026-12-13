#!/usr/bin/env bash
# Only succeeds for a signed, correctly identified APK.
set -euo pipefail
[[ $# == 1 || $# == 2 && $2 == --release ]] || { echo 'Usage: tools/verify-apk.sh APK [--release]' >&2; exit 2; }
apk=$1
mode=${2:-}
[[ "$apk" == /* ]] || apk="$PWD/$apk"
cd "$(dirname "$0")/.."
[[ -s "$apk" ]] || { echo "Missing or empty APK: $apk" >&2; exit 1; }
command -v unzip >/dev/null && unzip -tq "$apk"
sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}
find_tool(){ local name=$1 p; p=$(command -v "$name" || true); if [[ -z "$p" && -n "$sdk" && -d "$sdk/build-tools" ]]; then p=$(find "$sdk/build-tools" -type f -name "$name" | sort -V | tail -1); fi; [[ -n "$p" && -x "$p" ]] || { echo "Missing $name (install Android build-tools)" >&2; return 1; }; printf '%s\n' "$p"; }
signer=$(find_tool apksigner)
aapt=$(find_tool aapt2)
"$signer" verify --min-sdk-version 26 --verbose --print-certs "$apk"
info=$("$aapt" dump badging "$apk")
version=$(sed -n "s/.*versionName '\([^']*\)'.*/\1/p" app/build.gradle | head -1)
code=$(sed -n 's/.*versionCode \([0-9]*\);.*/\1/p' app/build.gradle | head -1)
if [[ "$mode" == --release ]] && grep -q "^application-debuggable" <<< "$info"; then echo "Release APK is debuggable" >&2; exit 1; fi
package_line=$(printf '%s\n' "$info" | grep '^package: ')
[[ -n "$version" && -n "$code" && "$package_line" == *"name='com.uuoxz.webinspector'"* && "$package_line" == *"versionCode='$code'"* && "$package_line" == *"versionName='$version'"* ]] || { echo "Unexpected APK metadata: $package_line" >&2; exit 1; }
printf '%s\n' "$package_line"
sha256sum "$apk"
