#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
python -m venv .studio-env
.studio-env/bin/pip install 'tree-sitter>=0.25,<0.26' tree-sitter-html tree-sitter-css tree-sitter-javascript tree-sitter-json
npm install --no-save --ignore-scripts emmet typescript
npm install -g prettier lighthouse
printf 'Run: %s/.studio-env/bin/python %s/studio-bridge.py\n' "$PWD" "$PWD"
