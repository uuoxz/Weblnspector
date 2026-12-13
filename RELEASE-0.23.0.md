# 0.23.0 — Source completion pass (not a stable release)

APK assembly deliberately left to the owner. No APK was built in this update. All source changes preserve the original app and its package ID; no AI or WebView was added.

## Changes
- Embedded TypeScript LSP adds function signature help and document symbols. The editor shows the active signature. Correctly select the TypeScript parser for `.ts` documents. The LSP is still a bounded virtual JS/TS workspace, not a complete IDE or universal server.
- Postman structured URLs (without `raw`) can be assembled from scheme, host, port, path, variables and repeated query parameters. Exported HAR records response Location when opted into raw data and marks omitted request body size as unknown. Raw originals remain separately exportable unchanged. Full Postman scripting, auth and arbitrary multipart semantics are not implemented.
- Passive same-origin archive planner supports up to 100 pages, with a 12-million-character HTML budget and 48 MiB unpacked ZIP budget. Assets with URL query parameters are excluded by default; the existing query option allows them explicitly. This is a static archive, not a fully functional offline web app. Remote scripts, unsafe CSS and unsupported resources remain omitted.
- Predictive back gesture progress animates the current page. Extended English/Russian labels in 100 literal Text call sites and shared action/field dictionary. Still not a full translation or comprehensive M3 redesign.
- Store contains seven plugins, category search, generated website preview and Pages publishing workflow (requires repository ownership, public repo and Pages setup). No remote publication was performed. Automatic checking remains opt-in; installation always requires review.
- Fixed read-only Shizuku diagnostics adds CPU/I/O pressure and uptime/load information. No arbitrary shell or permission changes. Actual Android connection not tested.
- Backup includes the plugin update preference in the portable profile. Existing security exclusions (Keystore, transient secrets, scheduled execution approvals) remain; full backup is not claimed.
- Editor bundle preparation no longer deletes old assets before a successful package install. Supports npm ci if a lockfile exists and explicitly offline use of installed node_modules. Actual Prettier, Emmet and Tree-sitter binaries are not present in this archive: dependencies must be obtained by the build host. Expanded build-time real-format checks; not executed here.

## Checks actually run in this update
- LSP: 15/15 Node VM checks.
- Network exchange core: 13/13 JVM checks.
- Site planner: 21/21 JVM checks.
- Lighthouse host/adapter: 6/6 Node VM checks (not live audits).
- Catalogue website: 4/4 Python checks.
- Catalogue hashes and new plugins: 10/10 Node VM checks.
- Kotlin PSI parse: 0 errors (not typechecking or Android compilation).
- Lighthouse asset integrity: pass. Editor asset gate: FAIL (editor-tools.js absent). No claim that Android JNI, Compose, real Lighthouse navigation or the actual editor dependencies were verified.
See `tests/results/v023/` for logs and exit codes.

## Build owner
Use `bash build-termux.sh` on native Termux with Android SDK 36, JDK and Node/npm as documented. The full build requires online npm dependencies on first preparation, and fails closed if required assets are missing. `WI_EDITOR_OFFLINE=1` only uses already installed npm packages; it does not manufacture missing assets. The legacy `WI_EMBED_EDITOR=0` debug-only path skips editor asset preparation (not a full build). Use `bash build-termux.sh release` with your existing signing key and environment variables. Do not distribute an APK that fails its verification gates. Android testing remains required.

For Plugin Store: push the reviewed folder into the repository, enable GitHub Pages with Actions as the source, then run Publish Plugin Store or push store changes to main. Use the deployed URL's `index.json` in Plugin Studio. `plugin-store/site-preview/` is a static local preview, not proof of deployment.
