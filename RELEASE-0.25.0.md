# WebInspector 0.25.0 — five-area source update

All five requested functional areas have changes in this archive. This is not a completed release. APK compilation/signing is deliberately left to the user.

## Changes
1. Embedded JS/TS LSP: workspace/symbol, textDocument/diagnostic (pull), native editor search and jump across open documents. Node VM checks exercise the actual bundled compiler. Existing original Lighthouse bundle stays intact; Navigation is not newly verified. Tree-sitter, Prettier and Emmet still need the pinned packages to be downloaded and bundled by `tools/prepare-embedded.sh` at build time; npm returned EAI_AGAIN here. No substitute engine or fabricated scores.
2. Network: file attachments now accept an explicit multipart field, filename and MIME type with validation. Existing manual binary attachment path is retained (8 MiB). Network 2 has an explicit response test panel supporting a bounded subset of `pm.test`, `pm.response` and `pm.expect`. Tests run in the existing isolated Android service, no network/file/Java bridge. Paste reviewed response tests manually; imported scripts are not executed. This is not the full Postman sandbox, and HAR/Postman lossless original export remains distinct from request execution.
3. Expressive UI: connected native Material segmented controls in Network Pro, Network 2 and Ultimate Studio. Compact sizing, scrolling and locale labels. Existing theme and motions retained. This is not a redesign of every screen.
4. Plugin Store: when saving an unmodified verified catalogue script, remember its index URL. Automatic check-on-open and manual scan resolve the latest entry from the index and validate the new asset SHA-256; pinned source URLs no longer prevent catalogue update discovery. Installation requires code review and resets schedule approval. Legacy raw URL update supported. Scans remain capped to ten sources per check. GitHub Pages workflow exists; actual publication is not performed. Publication instructions: push the whole project to your public repository, configure Pages source as GitHub Actions, then run Publish Plugin Store. Use its published index.json URL in the app. No account access is assumed.
5. System: additional fixed, read-only Shizuku VM counters, lazy image source capture in passive offline snapshots, preserve catalogue provenance in encrypted portable preferences, additional Russian labels. No arbitrary privileged shell. Offline archives remain passive, same-origin and bounded to 100 pages; no remote scripts/frames. Backup still deliberately excludes vault tokens and job approvals; restoration is not a full transactional image of the app. Full localization is not finished.

## Verification
- `bash smoke-all.sh`: 21/21 JVM suites, including 7/7 isolated Postman response tests, 22/22 Exchange and 12/12 plugin-update scan checks.
- `node tests/embedded-lsp.cjs`: 23/23 Node VM checks.
- `node tests/plugin-store-v023.cjs`: 10/10 checks.
- Kotlin PSI parser: zero syntax errors, not equivalent to Android compilation.
- Lighthouse asset integrity verification passed; no new live Navigation run.
- Android SDK compilation, instrumented tests, JNI, UI and Shizuku device behavior not verified. APK intentionally not built. See tests/results/v25-* for actual logs. No claim of complete feature parity.
