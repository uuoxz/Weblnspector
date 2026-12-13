#!/usr/bin/env bash
set -euo pipefail
DIR="$(cd "$(dirname "$0")/embedded" && pwd)"; cd "$DIR"
command -v npm >/dev/null || { echo 'npm is required only at build time.' >&2; exit 1; }
export npm_config_audit=false npm_config_fund=false npm_config_ignore_scripts=true npm_config_fetch_retries=2 npm_config_fetch_retry_mintimeout=1000 npm_config_fetch_retry_maxtimeout=8000 npm_config_fetch_timeout=20000
if [[ -d node_modules ]] && node verify-packages.cjs >/dev/null 2>&1; then node verify-packages.cjs; exit 0; fi
if [[ "${WI_EDITOR_OFFLINE:-0}" == 1 ]]; then echo 'Offline mode requested but pinned node_modules is incomplete.' >&2; exit 1; fi
registries=()
[[ -n "${WI_NPM_REGISTRY:-}" ]] && registries+=("$WI_NPM_REGISTRY")
registries+=("https://registry.npmjs.org" "https://registry.npmmirror.com")
# First use the local npm cache without network. This makes repeated Termux builds reproducible/offline.
if timeout 45s npm install --offline --ignore-scripts --no-audit --no-fund --save-exact >/dev/null 2>&1; then node verify-packages.cjs; [[ -f package-lock.json ]] && npm ci --offline --ignore-scripts --no-audit --no-fund >/dev/null; exit 0; fi
for registry in "${registries[@]}"; do
  echo "Trying npm registry: $registry" >&2
  rm -rf node_modules
  if timeout 90s npm install --registry="$registry" --ignore-scripts --no-audit --no-fund --save-exact; then node verify-packages.cjs; test -f package-lock.json; rm -rf node_modules; timeout 90s npm ci --registry="$registry" --ignore-scripts --no-audit --no-fund; node verify-packages.cjs; exit 0; fi
done
echo 'Unable to obtain pinned original engines from npm cache or configured registries.' >&2
exit 1
