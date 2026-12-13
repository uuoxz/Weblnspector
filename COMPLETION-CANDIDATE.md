# WebInspector 0.26.0 — Completion Candidate

This tree continues directly from the supplied 0.26.0 Development/Preview sources. The application version intentionally remains 0.26.0: Android compilation/device integration and several upstream-engine/runtime requirements cannot be truthfully marked complete in this environment.

## Implemented in this cycle

- Embedded editor integration is hard-gated at build time: original Prettier, Emmet, web-tree-sitter and grammar WASMs are pinned under `tools/embedded`, functionally checked by `prepare.cjs`, hashed, licensed and required for release builds. Existing TypeScript/LSP assets remain embedded. The network here could not download npm packages, so generated `editor-tools.js`/`tree-tools.js` are not falsely included.
- LSP editor session now keeps a persistent V8 runtime, synchronizes a multi-file workspace incrementally, closes removed documents, maps completion/hover/signature/definition/declaration/references/rename/code actions/symbols/diagnostics/semantic tokens/formatting into the Code Studio UI, and supports timeout/cancellation.
- Lighthouse keeps the original bundled Lighthouse 13 engine, all three modes, CDP error propagation, progress/cancel and original JSON + HTML report export. A live Navigation run remains unverified because the available Chromium endpoint is externally blocked by `ERR_BLOCKED_BY_ADMINISTRATOR`.
- HAR 1.2 import/export now preserves the complete source JSON, all entries and unknown extension fields while overlaying edited known fields. Binary response content/base64, timings, cookies, redirects, query/body metadata are retained in the archive model.
- Postman 2.1 now preserves the complete collection tree, nested folders/events/variables/unknown fields, executes pre-request/test scripts in the isolated Android process, persists collection/environment variables through a run, supports assertions, raw/urlencoded/GraphQL/form-data and SAF-bound binary attachments. It is deliberately not described as the complete upstream Postman Runtime/Sandbox: `pm.sendRequest` and the full Postman/Chai API are not implemented.
- Material/Compose shell and all top-level studios use the shared Expressive theme/navigation/panels, dynamic color/manual palette, light/dark/AMOLED, compact mode, floating toolbar/navigation, connected button groups, loading indicators, spring motion, predictive back, shared transitions, haptics, edge-to-edge and adaptive layouts. Android compile/device visual validation remains blocked.
- Plugin Store catalogue upgraded to format 2 with RU/EN metadata, categories/search/version/changelog/permissions, SHA-256 integrity, reviewed installation, previous-version rollback, isolated JS/TS execution, schedule persistence and permission/hash binding. Safe auto-install only applies to catalogue updates with unchanged declared permissions. GitHub Pages build workflow and static site are ready but not published without repository authorization. SHA-256 is integrity, not an author-signature scheme.
- Shizuku/Sui integration uses the official API, distinguishes connection/root/Sui state, reconnects diagnostics only after explicit user initiation, and provides bounded read-only process/memory/CPU/I/O/storage/network/system-service diagnostics. No privileged action is performed automatically. Device validation is pending.
- Offline archive now crawls same-origin pages with depth/page limits, query policy, CSS imports/url(), static JS imports, images/srcset/lazy resources, SVG/fonts/media/favicon, deduplication, local link rewriting, resume cache, progress/cancel, authenticated same-origin fetches, and safe ZIP export. Offline preview uses a bounded ZIP extractor + 127.0.0.1 server and external browser, never WebView.
- Backup/restore now covers portable workspaces, plugins/versions/data, offline sites, reports/HAR/Lighthouse plus portable preferences; export is streamed with AES-256-GCM + PBKDF2-HMAC-SHA256 (750,000 iterations), SHA-256 manifest, size/path/symlink checks, selective restore, overwrite option, staging, atomic replacement and rollback. Decrypted ZIP parsing is bounded but still materializes selected entries in memory during restore.
- RU/EN Android string resources are synchronized (572/572 keys), system/manual locale switching is implemented, and a resource-parity/direct-literal test is included. Dynamic runtime diagnostic/output strings from engines remain data rather than translated UI resources.
- Security/performance work includes isolated plugin UID, no WebView/Java JS bridge, bounded file/network operations, HTTPS/CDP guards, streamed backup export, safe offline extraction, coroutine cancellation and removal of several UI-thread file operations. A device profiler/leak/ANR audit is not available here.

## Real test results

- `tests/results/completion-jvm.log`: 23 JVM suites passed, 0 failed.
- `tests/results/completion-lsp.log`: 29/29 V8-compatible LSP protocol checks passed under Node VM; this is not Android JNI validation.
- `tests/results/completion-lighthouse.log`: 7 embedded Lighthouse bridge/integrity checks passed; not a successful live Navigation audit.
- `tests/results/completion-localization.log`: 572 EN / 572 RU, no missing/blank keys, direct-literal audit passed.
- `tests/results/completion-plugin-store.log`: 4/4 static catalogue rendering checks; not proof of publication.
- `tests/results/completion-source-syntax.log`: shell/Python/JS syntax checks passed.
- `tests/results/completion-engine-assets.log`: full editor-engine gate intentionally FAILS because generated Prettier/Emmet/Tree-sitter assets are absent until npm packaging succeeds.
- `tests/results/completion-gradle-compile.log`: Gradle wrapper download blocked by `UnknownHostException: services.gradle.org`; Android compilation therefore was not claimed.

The exact source-level diff against the supplied Development archive is listed in `tests/results/completion-changed-files.txt`.
