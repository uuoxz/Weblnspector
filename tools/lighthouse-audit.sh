#!/usr/bin/env bash
# Runs the real Google Lighthouse CLI. Requires Node, Lighthouse and compatible Chrome.
set -euo pipefail
if [[ $# -lt 1 || $# -gt 3 ]]; then
  echo 'Usage: bash tools/lighthouse-audit.sh https://example.com [output-directory] [Chrome-debug-port]' >&2; exit 2
fi
url="$1"; out="${2:-${HOME}/WebInspector-audits}"; port="${3:-}"
[[ "$url" =~ ^https?://[^[:space:]]+$ ]] || { echo 'HTTP(S) URL required' >&2; exit 2; }
command -v lighthouse >/dev/null || { echo 'Install official Lighthouse: npm install -g lighthouse (compatible Node required)' >&2; exit 1; }
args=(); if [[ -n "$port" ]]; then [[ "$port" =~ ^[0-9]+$ ]] && (( 10#$port >= 1 && 10#$port <= 65535 )) || exit 2; args+=("--port=$port"); fi
mkdir -p "$out"; name="audit-$(date +%Y%m%d-%H%M%S)-$$"
# No cloud service, no fake scoring, no AI-specific category.
# Existing Chrome profiles can contain sensitive data; use a disposable profile.
lighthouse "$url" "${args[@]}" --output=json --output=html --output-path="$out/$name" --only-categories=performance,accessibility,best-practices,seo --no-enable-error-reporting
printf 'Reports in %s (import the JSON report in WebInspector)\n' "$out"
