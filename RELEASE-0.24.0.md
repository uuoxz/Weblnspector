# WebInspector 0.24.0 — workspace refactoring and exchange improvements

This is a source update, not a stable release. APK building is left to the owner. No AI, WebView, or new mandatory runtime server was introduced.

## Actual changes
- Embedded TypeScript Language Service / JSON-RPC LSP: prepareRename, rename, documentHighlight. Native editor can preview a multi-file rename and explicitly apply it. The unchanged workspace is checked before application. Rename locations must all belong to the virtual workspace; reserved identifiers, overlapping edits, oversized workspaces and truncated rename plans are rejected. This is not a general-purpose LSP, and rename conflict analysis is not exhaustive. Save a workspace backup before refactoring.
- HAR and Postman executable imports now encode text-only multipart fields with a fresh boundary; duplicate field names are retained, header injection and boundary collisions are rejected. Postman variables in URL-encoded and multipart fields are resolved before encoding. GraphQL variables may be a JSON object or a JSON string. Files referenced by an imported collection are never read automatically. Arbitrary Postman scripts, file multipart import, auth inheritance and complete HAR semantics remain unsupported; exact original export remains available separately.
- Encrypted backups include local plugin execution reports; plain ZIP exports continue to exclude them. Restore preflights all names, byte budgets and parent paths before writes. Existing documents are never overwritten by the bundle restore. Vault credentials, active execution approvals and external SAF data remain excluded. Restoring a report does not reschedule any job.
- Passive offline CSS accepts a bounded subset of responsive min/max-width/height media rules, rejects other at-rules, unbalanced rules and remote resource references. Active websites, arbitrary CSS, remote fonts and JavaScript are not recreated.
- Shizuku read-only diagnostics include bounded disk counters and a UI connection timeout. The existing AIDL interface is unchanged; actual device permissions and connection are not tested.
- Added Russian/English labels for new controls and selected existing strings. Not a complete localization or Material 3 redesign.

## Tests run
- Embedded LSP: 20/20 Node VM checks (including five new checks).
- ExchangeCore: 18/18 JVM checks (including five multipart checks).
- Backup bundle: 13/13 JVM checks.
- Encrypted backup: 18/18 checks printed PASS; combined command timed out after the results were printed.
- Offline CSS: 18/18 JVM checks.
- Kotlin PSI parser: 0 errors (syntax only; not Android typechecking).
- Bundled Lighthouse integrity: PASS for all six files. No new live Lighthouse audit.
- Editor asset verification: FAIL: missing editor-tools.js. npm registry lookup returned EAI_AGAIN; Tree-sitter, Prettier and Emmet bundles could not be downloaded or tested.

Logs: tests/results/v024/. The HAR/Postman Android import adapters, Compose refactoring dialog, Shizuku and all Android JNI paths have not been compiled or run here. APK was not built as requested. Store publication requires repository access and Pages configuration and was not performed. The existing public store site and workflow are preserved. Full Material 3 Expressive redesign, full localization, unrestricted offline website reproduction and complete exchange-format compatibility are not claimed.

## Build
In native Termux, use `bash build-termux.sh` with SDK 36, JDK and Node/npm. A full build still requires editor packages at build time. Do not disable the embedded editor asset gate for a full build. Use the existing release signing key and `bash build-termux.sh release` when ready.
