# WebInspector 0.26.0 — five-area source update

This source archive updates 0.25.0 in all five functional areas. It is not a completed release. APK building and signing are intentionally left to the user.

## Changes
- Editor: the bundled TypeScript LSP now supports workspace-wide diagnostics and rejects CRLF positions beyond line content. The official Lighthouse and TypeScript assets are retained. Tree-sitter, Prettier and Emmet are still fetched and tested at build time, not shipped as verified generated bundles. The npm registry could not be resolved here; no substitute parsers are passed off as these engines.
- Network: manually reviewed, isolated pre-request script preview supports local variables, variable replacement in URL/body/header values and header add/upsert/remove. The preview must be applied explicitly; it never sends a request. Existing response-test subset and lossless archive export are retained. No complete Postman runtime, imported script auto-execution, pm.sendRequest, shared environment or arbitrary modules. Scripts that emit unrelated output are rejected by JSON preview parsing. No Android UI or HTTP/3 device test.
- UI: shared panels no longer animate size on every text update, compact panel gaps are smaller, shared action buttons use accessible 48dp minimum height and motion strength controls their press shape. Existing Expressive palette, welcome flow and navigation preserved. No claim of a full redesign, shared-element coverage or high-refresh-rate validation.
- Plugins: one previous script version is saved separately on successful replacement (up to 32 KB), with a reviewed rollback and reversible redo using the existing confirmation. Schedule approval is cancelled on replacement. Rollback does not execute a plugin. The static catalogue and GitHub Pages workflow remain ready for deployment; not publicly deployed here. See plugin-store/PLUGIN-API.md.
- System: backups include retained plugin versions. Restore preflights non-directory parents, removes files created by an unsuccessful restore attempt, and never replaces existing user files. This is not a crash-safe transaction across files and Android preferences. Offline archives support conservative same-origin srcset/data-srcset/data-original fallbacks. The snapshot remains passive and bounded to 100 pages, not a complete offline browser. Added fixed Shizuku file/CPU counters, and additional RU labels. Keystore secrets and schedule approvals remain excluded; complete localization and full portability are not implemented.

## Verification in this turn
- `bash smoke-all.sh`: 21/21 JVM suites passed (before the subsequent srcset changes). Includes 14 Postman script, 16 plugin update and 15 backup checks. `tests/results/v26-regression.log`.
- `bash smoke-site.sh`: 25/25 checks after srcset changes. `tests/results/v26-site.log`.
- `node tests/embedded-lsp.cjs`: 25/25 VM checks. `tests/results/v26-lsp.log`.
- Kotlin PSI parser: zero syntax errors; not an Android compilation. `tests/results/v26-syntax.log`.
- Lighthouse asset integrity: verified; Navigation not newly tested.
- npm DNS failure is recorded. No APK, Android compilation, Android JNI testing, Shizuku device testing or public deployment in this turn.

## Build
In native Termux with SDK 36, JDK, native aapt2, Node/npm and Python 3: `bash build-termux.sh`. Keep `WI_EMBED_EDITOR=1` (default) to fetch and test editor bundles. If required packages cannot be downloaded, the full build must stop rather than silently claim the engines are present. For release, set the documented signing environment variables and run `bash build-termux.sh release`.
