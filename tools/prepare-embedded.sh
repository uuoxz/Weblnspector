#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
command -v node >/dev/null || { echo 'Node.js is required only while packaging embedded engines.' >&2; exit 1; }
command -v npm >/dev/null || { echo 'npm is required only while packaging embedded engines.' >&2; exit 1; }
bash "$ROOT/tools/npm-install-pinned.sh"
cd "$ROOT/tools/embedded"
node verify-packages.cjs
node prepare.cjs
python3 "$ROOT/tools/verify-engine-assets.py" --full
