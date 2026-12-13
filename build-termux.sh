#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
: "${PREFIX:?Run this script in native Termux}"
export JAVA_HOME="${JAVA_HOME:-$PREFIX/lib/jvm/java-21-openjdk}"
export ANDROID_HOME="${ANDROID_HOME:-$PREFIX/opt/android-sdk}"
export ANDROID_SDK_ROOT="${ANDROID_SDK_ROOT:-$ANDROID_HOME}"
[[ -x "$JAVA_HOME/bin/java" ]] || { echo "Set JAVA_HOME to JDK 17 or 21" >&2; exit 1; }
[[ -f "$ANDROID_HOME/platforms/android-36/android.jar" ]] || { echo "SDK 36 missing: $ANDROID_HOME" >&2; exit 1; }
AAPT=$(command -v aapt2) || { echo 'Install native aapt2 in Termux' >&2; exit 1; }
G=(bash ./gradlew)
if command -v gradle >/dev/null && gradle --version | grep -q '^Gradle 8\.11\.1$'; then G=(gradle); fi
VERSION=$(sed -n "s/.*versionName '\([^']*\)'.*/\1/p" app/build.gradle | head -1)
[[ -n "$VERSION" ]] || { echo "Cannot determine versionName" >&2; exit 1; }
MODE="${1:-debug}"
case "$MODE" in
 debug) TASK=:app:assembleDebug; APK=app/build/outputs/apk/debug/app-debug.apk; SUFFIX=;;
 release) : "${WI_RELEASE_KEYSTORE:?Set absolute keystore path}"; : "${WI_RELEASE_STORE_PASSWORD:?Set store password}"; : "${WI_RELEASE_ALIAS:?Set alias}"; : "${WI_RELEASE_KEY_PASSWORD:?Set key password}"; [[ "$WI_RELEASE_KEYSTORE" == /* && -f "$WI_RELEASE_KEYSTORE" ]] || { echo "Release keystore must be an existing absolute path" >&2; exit 1; }; TASK=:app:assembleRelease; APK=app/build/outputs/apk/release/app-release.apk; SUFFIX=-release;;
 *) echo 'Usage: bash build-termux.sh [debug|release]' >&2; exit 2;;
esac
# Release never silently omits editor engines. Debug can opt out explicitly.
if [[ "$MODE" == release || "${WI_EMBED_EDITOR:-1}" == 1 ]]; then
    bash tools/prepare-embedded.sh
    python3 tools/verify-engine-assets.py --full
fi
python3 tools/verify-lighthouse.py
"${G[@]}" --no-daemon --max-workers=4 -Dorg.gradle.native=false "-Pandroid.aapt2FromMavenOverride=$AAPT" "$TASK"
[[ -s "$APK" ]] || { echo "APK missing after build" >&2; exit 1; }
# A stale artifact cannot be copied when Gradle fails (set -e above).
# Debug APKs must also be signed and match this build.
if [[ "$MODE" == release ]]; then bash tools/verify-apk.sh "$APK" --release; else bash tools/verify-apk.sh "$APK"; fi
if [[ "$MODE" == release || "${WI_EMBED_EDITOR:-1}" == 1 ]]; then python3 tools/verify-engine-assets.py "$APK" --full; fi
python3 tools/verify-lighthouse.py "$APK"
OUT="${OUTPUT_DIR:-/sdcard/Download}"; mkdir -p "$OUT"
cp "$APK" "$OUT/WebInspector-v${VERSION}${SUFFIX}.apk"
if [[ "$MODE" == debug ]]; then cp "$APK" "$OUT/WebInspector.apk"; fi
sha256sum "$OUT/WebInspector-v${VERSION}${SUFFIX}.apk" > "$OUT/WebInspector-v${VERSION}${SUFFIX}.apk.sha256"
echo "APK: $OUT/WebInspector-v${VERSION}${SUFFIX}.apk"
