# WebInspector 0.21.0 — Embedded LSP / release gates

This is a **source preview**, not a stable or signed APK. AI and WebView remain excluded.

## Actual changes

- Bundled `lsp.js`: in-process, host-independent JSON-RPC subset using the included TypeScript 5.8.3 language service. Supports open/change/close, versioned edits, completion, hover, definition, references, and diagnostics. Code Studio uses the `workspace/inspect` extension for an atomic snapshot of up to 32 virtual documents. It does not need Termux for this path when the Android V8 integration works. Not a full LSP implementation or external-server client.
- Tree-sitter WASM integration: build-time `web-tree-sitter` 0.25.10 plus `tree-sitter-wasms` 0.1.13; HTML, CSS, JavaScript, TypeScript and JSON. Prettier and Emmet use the existing browser-compatible bundles. These packages could not be downloaded in this environment. Generated editor/tree bundles are NOT included in this archive. Build-time tests and Android JNI tests are required before claiming working support. Bundled TypeScript compiler and standard-library data are included.
- Release/CI preparation now requires engine bundle generation and refuses APKs missing the expected assets. Asset-size gate is a completeness check, not proof of correct engine behavior. Release requires a non-debuggable APK, package/version checks and apksigner. Existing release signing key required; none is generated or shipped. Debug may opt out of bundles with `WI_EMBED_EDITOR=0`.
- Added Android instrumentation tests for the actual TypeScript, LSP adapter, Prettier, Emmet and Tree-sitter runtime. CI device matrix updated to install and run them (not run here).
- Postman static collection/folder variables resolve in URL, header values and raw body, with bounded recursion. Unknown/dynamic variables remain literal. No Postman sandbox scripts, full auth inheritance, binary or file body compatibility. HAR original archival behavior unchanged; full executable compatibility not achieved.
- Offline archive still limited to 24 same-origin pages and passive HTML/CSS/images. Explicit opt-in query URLs, JSON manifest, stage completed ZIP before opening selected destination. Dynamic sites/scripts, login and cross-origin resources are intentionally not recreated. Query values may be sensitive.
- Public static Plugin Store generator produces searchable RU/EN page. GitHub Pages workflow is prepared; it is NOT published. Repository owner must enable Pages / Actions and run workflow. Automatic checks and review-before-install remain.
- Shizuku read-only UserService (AIDL) to collect UID, SDK, memory, pressure and uptime after explicit user action. No arbitrary shell or access to other apps. Android/Shizuku runtime not tested. Existing basic integration retained.
- Additional partial RU/EN translations; complete Expressive 2.0 redesign and complete localization not implemented. Existing design retained.
- Lighthouse remains official external CLI/bridge, not embedded. Full backup remains incomplete; vault keys and permissions intentionally not exported.

## Verification in this environment

| Check | Result |
|---|---|
| Embedded LSP + UTF-8 | 13/13 Node VM |
| Embedded TS compiler | 7/7 Node VM |
| Site planner | 16/16 JVM |
| Exchange helpers | 9/9 JVM |
| Catalogue generation | 4/4 Python |
| Release gate | 7/7 simulated tools |
| Engine asset gate | 3/3 simulated ZIPs |

49 core/generator checks + 10 simulated release checks = 59. Android integration not verified. The tests are not a substitute for Android compilation. See `tests/results/v21-*.log`.

`gradlew :app:assembleRelease` failed before Android compilation: UnknownHostException services.gradle.org. Android SDK and build-tools are absent here. npm installation was interrupted by the bounded timeout; editor-tools.js/tree-tools.js missing and the asset gate correctly rejects the incomplete set. No APK was produced or signed. No public deployment was performed.

## Build on a configured Termux host

`bash build-termux.sh` (default full debug build). Node/npm/Python 3, SDK 36, native aapt2, compatible Java and Gradle are needed. For an existing release signing identity, set `WI_RELEASE_KEYSTORE`, `WI_RELEASE_STORE_PASSWORD`, `WI_RELEASE_ALIAS`, `WI_RELEASE_KEY_PASSWORD` privately, then run `bash build-termux.sh release`. Never send these secrets in chat or commit them. If a previous installation uses another key, Android will not accept the APK as an update.

## Dependency references

- https://github.com/tree-sitter/tree-sitter/tree/v0.25.10
- https://www.npmjs.com/package/tree-sitter-wasms/v/0.1.13
- https://github.com/RikkaApps/Shizuku-API
- https://github.com/GoogleChrome/lighthouse
