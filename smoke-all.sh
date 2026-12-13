#!/usr/bin/env bash
# Compile all platform-independent production modules and run all JVM test mains.
set -euo pipefail
cd "$(dirname "$0")"
: "${RHINO_JAR:=/usr/share/java/rhino.jar}"
[[ -f "$RHINO_JAR" ]] || { echo 'Set RHINO_JAR to a Rhino JAR' >&2; exit 2; }
src=app/src/main/java/com/uuoxz/webinspector
tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT
modules=(PostmanTestCore PluginSignature UltimateCore BackupBundle CaptureFile ScriptEngine BuiltinPlugins ProCore CodeProCore HeapDominators EncryptedBackup ExchangeCore FileOperations FoldMapping OAuthSession OfflineArchivePreview OfflineCss PaletteInput PluginUpdateCore PluginUpdateScan SitePlan HttpEngine StudioCore WorkspaceStore)
files=(); for m in "${modules[@]}"; do files+=("$src/$m.kt"); done
kotlinc -cp "$RHINO_JAR" "${files[@]}" tests/*Smoke.kt -include-runtime -d "$tmp/all.jar"
passed=0; failed=0
for t in tests/*Smoke.kt; do
  name=$(basename "$t" .kt)
  echo "=== $name ==="
  if java --add-modules jdk.httpserver -cp "$tmp/all.jar:$RHINO_JAR" "com.uuoxz.webinspector.${name}Kt"; then ((passed+=1)); else ((failed+=1)); fi
done
printf 'JVM suites: %s passed, %s failed\n' "$passed" "$failed"
[[ $failed == 0 ]]
