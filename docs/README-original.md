# v0.26.0 source preview

See [RELEASE-0.26.0.md](RELEASE-0.26.0.md) for actual changes and verification.

# v0.25.0 source preview

See [RELEASE-0.25.0.md](RELEASE-0.25.0.md).

# v0.24.0 source preview

See [RELEASE-0.24.0.md](RELEASE-0.24.0.md) for changes, test results and remaining limitations.

# v0.23.0 source preview

See [RELEASE-0.23.0.md](RELEASE-0.23.0.md) for the embedded Lighthouse implementation, test results, and limits. The official worker and dataset are bundled; no Termux/Node.js needed for Lighthouse at runtime. A compatible CDP page is still needed. Older historical notes follow.

# WebInspector 0.20.0 — Embedded TypeScript (development candidate)

## v0.20.0 — actual status

- TypeScript 5.8.3 compiler, standard library definitions and semantic adapter are included in `app/src/main/assets/engines` (upstream license/notice included). The Android path uses Javet V8, no WebView or Node runtime. Leave the bridge token empty for semantic JS/TS or transpilation. Enter a valid token to use the original Termux bridge instead. The JS engine was tested in a standalone Node V8 context without Node APIs; Android JNI remains untested.
- Prettier 3.5.3 and Emmet 2.4.11: build-time optional bundle via `bash tools/prepare-embedded.sh` (or `WI_EMBED_EDITOR=1 bash build-termux.sh`). This requires network and Node/npm on the build host, not at runtime. Preparation includes real standalone smoke tests; npm DNS prevented executing them here. No generated bundle is included in this ZIP. If unavailable, use the original bridge.
- Lighthouse and Tree-sitter still use the previous local bridge. The existing LSP stdio server remains external; embedded semantic API is not a full embedded LSP.
- The Network 2 original-document panel preserves HAR/Postman bytes (including unknown fields) but does not make unsupported Postman scripts/auth/files executable. Review secrets before exporting.
- Offline crawl expanded to 24 same-origin passive pages with HTML and asset budgets. No scripts, authenticated crawling, redirects or queries.
- Plugin Pages: in your public GitHub repo enable Pages > GitHub Actions, run Publish Plugin Store workflow. Use its Pages URL plus `index.json` in Public Catalogue. Workflow not deployed by this archive.
- Shizuku adds fixed read-only system service connection diagnostics. No arbitrary privileged shell. Shared button/field labels have more RU translations and adjusted shapes. Not a full UI redesign or localization.
- Existing encrypted backups preserved; Keystore tokens and automation approvals remain excluded.
- Tests: embedded-tools.cjs 7/7; smoke-site.sh 13/13. Android Gradle wrapper download and optional editor npm preparation blocked by DNS. No APK or release signature generated.


Native Android Kotlin/Compose; minSdk 26, compile/target SDK 36. No AI, no WebView, no mandatory root. Based on v0.18.0. **No APK included; no Android compilation or release signature verified.**

## Changes
- AGP 8.10.1 replaces 8.7.3 to use an officially supported API 36 configuration, retaining Gradle 8.11.1. See https://developer.android.com/build/releases/agp-8-10-0-release-notes. Removed the unsupported compile SDK warning suppression.
- Local JS/TS LSP adapter supports full and incremental document updates, sequential UTF-16 range edits, stale-version and invalid-range rejection. Android editor still uses the separate authenticated bridge; no embedded engine.
- `smoke-all.sh` compiles platform-independent production modules together and runs all 20 JVM suites. Requires Kotlin CLI, Java and Rhino JAR (`RHINO_JAR` override). These are not Android/Compose compilation tests.
- `tools/verify-apk.sh` checks ZIP integrity, real apksigner verification, application ID, version name/code and SHA-256. Termux build and CI now invoke this gate for debug and release artifacts. `apksigner` and `aapt2` are required. Release requires the owner's existing signing key. No signing key included.
- `tools/device-smoke.sh` checks successful Activity start, unchanged PID after 8 seconds and resumed MainActivity. It is a launch check, not a feature test. No device connected here.

## New regression results
- 20/20 JVM suites passed using Kotlin CLI and installed Rhino 1.7.14 (Android dependency is 1.7.15).
- 15/15 LSP, 12/12 TypeScript language-service, 18/18 Git (local only), 5/5 local bridge checks passed. Missing external engines are skipped, not counted as successes.
- 7/7 release gate simulations passed using fake Android tools; these are NOT real APK signature tests.
- Gradle attempt failed before compilation: `UnknownHostException: services.gradle.org`. No Android SDK, adb or apksigner available in this environment. Logs in `tests/results/v019-*`.

## Build
In native Termux with JDK 17/21, SDK 36, Gradle 8.11.1, native aapt2 and apksigner: `bash build-termux.sh 2>&1 | tee build.log` (use `set -o pipefail` if running in a shell pipeline). Output after successful validation: `/sdcard/Download/WebInspector-v0.20.0.apk`. For release use `bash build-termux.sh release` with the existing signing key environment variables documented below. Use GitHub Actions as another build option if native Termux dependencies fail. The workflows are included, not executed or published here.

## Remaining
All outstanding items from 0.18.0 remain outstanding unless specifically listed above. In particular embedded Lighthouse/Tree-sitter/Prettier/Emmet/TypeScript, embedded full LSP, full HAR/Postman fidelity, complete Expressive redesign, hosted plugin store, expanded Shizuku, full offline replay/backup/localization, Android 8–17 testing and a stable signed APK are not completed by this update.

---

# WebInspector 0.18.0 — Workspace Completion (development candidate)

Native Android Kotlin/Compose, minSdk 26, compile/target SDK 36. No AI, no WebView, no mandatory root. Updated from v0.17.0. **No APK included; Android compilation is not verified.**

## New in 0.18.0
- Passive multi-page offline ZIP: 1–8 same-origin, query-free pages; local page links; bounded same-origin raster images and conservative CSS. No scripts, forms, cookies or redirects. Extract ZIP and open index.html. Not a complete browser replay; some pages/resources will be skipped. The URI planner was JVM-tested; Android archive integration tests are supplied but not run.
- Encrypted backups now include saved history, HTTP tab URLs/methods, collections and plugin update source URLs; query strings, headers, bodies, vault tokens, device-bound keys and job approvals are excluded. Restore documents only if missing; replacement of history/tabs/collections and appearance requires separate user confirmation. 16 MiB compressed/48 MiB extracted limits remain. Portable metadata round-trip tested; Android preference restore untested.
- TypeScript Language Service now returns hover, definitions and references in up to 32 virtual files. Editor navigation added. `node tools/lsp-server.cjs` is a separate standards-based stdio adapter for initialize, full document sync, completion, diagnostics, hover, definitions, references and shutdown. It supports JS/TS and a flat in-memory workspace; no full language ecosystem, package scanning or embedded server. Use the installed TypeScript npm dependency (`NODE_PATH=$(npm root -g)` if installed globally). The Android editor continues to use the existing authenticated loopback bridge.
- `plugin-store/`: four static plugins and SHA-256 catalogue generator. The example index uses the assumed repository `uuoxz/WebInspector`; regenerate with your actual public repo before publishing. No public repository has been created or modified. Updates remain review-only.
- Postman 2.1 collection export from current Network 2 history/imported requests. Request model limitations remain (no complete multipart, script/auth inheritance or lossless HAR/Postman). Only allowlisted headers; body and URL query are included only by explicit opt-in.
- Shared Material 3 Expressive action shape morphing and updated panel geometry; Russian/English labels for new archive and Shizuku UI and Ultimate navigation. Not a full redesign or full translation. Shizuku reports ADB/root backend identity only; no privileged commands.
- Release CI verifies signature with apksigner and generates SHA-256. Manual emulator matrix prepared for API 26, 30, 34, 36; no devices were tested here. Release workflow requires your existing signing key, never generates an unrelated key.

## Tests performed in this environment
| Suite | Passed |
|---|---:|
| Site plan | 11/11 |
| Encrypted backup | 18/18 |
| TypeScript language service | 12/12 |
| LSP stdio | 11/11 |
| Static catalogue hash | 4/4 |
| Offline CSS | 13/13 |
| Total | 69/69 |

Kotlin PSI parser: 0 syntax errors (not type checking). Logs in `tests/results/v018-*`. `CompletionTest.kt` adds pending Android Gradle JVM integration tests. Actual Android build stopped downloading Gradle at `UnknownHostException: services.gradle.org`; SDK and apksigner absent. No stable release or signed APK can be claimed.

## Build
Native Termux with JDK 17/21, SDK 36, Gradle 8.11.1 and native aapt2: `bash build-termux.sh`. Debug target `/sdcard/Download/WebInspector-v0.18.0.apk`. `bash build-termux.sh release` requires `WI_RELEASE_KEYSTORE`, `WI_RELEASE_STORE_PASSWORD`, `WI_RELEASE_ALIAS`, `WI_RELEASE_KEY_PASSWORD` and verifies with apksigner before copying. Use your own existing signing key. GitHub manual workflow `Verified signed release` also accepts `WI_RELEASE_KEYSTORE_BASE64` as a repository secret; do not commit a key or password.

## Still open
Embedded Lighthouse, Tree-sitter, Prettier, Emmet and TypeScript; full LSP inside the app; full-fidelity HAR/Postman; full Expressive redesign and RU/EN translation; published public catalogue; privileged Shizuku operations; full browser offline replay; complete data/credential migration; real device matrix and stable signed APK. These are not claimed finished. Existing tooling remains available via the optional local bridge; no scores or test results are fabricated.

---

# WebInspector 0.17.0 — Secure Workspace (development candidate)

Native Android Kotlin/Compose; no AI, no WebView, no mandatory root. Based on v0.16.0. No APK included.

## Current changes
- System Studio: password-protected `.wib` backups with AES-256-GCM, PBKDF2-HMAC-SHA256 (600,000 iterations), fresh 16-byte salt and 12-byte nonce, and authenticated versioned header. Password must be 12–256 UTF-16 characters. Password not persisted by the app; it cannot be recovered. ZIP plaintext is authenticated before parsing; tampered data and wrong passwords rejected. Compressed ZIP cap 16 MiB; existing 48 MiB expanded limit. Restore only missing private files; optional explicit appearance restore. Vault, approvals, history and SAF files excluded; documents may contain user secrets. This is not a whole-device backup. The existing unencrypted ZIP option remains. Passwords and data may reside transiently in JVM memory; not a security audit.
- Offline export: retains validated same-document fragment links to existing IDs and a conservative subset of inline CSS. Caps: 1,000 anchors, 1,000 inline styles / 256 KB. Existing same-origin raster image and passive CSS capture retained; remote links, forms, JS and active content omitted. Not a multi-page mirror. Browser rendering not verified.
- Plugin updates: manual batch check of saved public raw GitHub sources (up to 10 sorted names); optional automatic check on opening Plugin Studio, at most once per 24h after a completed scan. Reports changed hashes and opens the existing full-source review. No background task, silent install or execution. Source comparison is not signature verification. More than 10 sources require individual checks. Existing update SHA-256 verification and schedule reapproval preserved.
- English/Russian labels added to encrypted backup panel; remaining tools not fully localized.

## Verification (current update only)
- `bash smoke-encrypted.sh`: 15/15 JVM checks.
- `bash smoke-backup.sh`: 9/9 JVM regression checks.
- `bash smoke-offline.sh`: 13/13 JVM checks of CSS/fragment policy, not rendering.
- `bash smoke-plugin-scan.sh`: 9/9 JVM checks with simulated downloads (not live GitHub or Compose tests).
- Total: 46 successful checks. Kotlin PSI syntax scan: 0 errors; not Kotlin/Android type checking. Build attempt failed before compilation (see build log). No APK, no device tests or security certification.

## Build
Native Termux: `bash build-termux.sh` with SDK 36, JDK 17/21, native aapt2 and Gradle 8.11.1. Expected debug APK `/sdcard/Download/WebInspector-v0.17.0.apk`. Release signing requires your own key.

## Remaining
Bundled Lighthouse, Tree-sitter, Prettier, Emmet and TypeScript; full LSP, complete HAR/Postman compatibility, full Expressive 2.0 redesign, hosted public marketplace and unattended installation, privileged Shizuku features, multi-page offline mirroring, whole-app data backup and complete RU/EN localization. Real Android 8–17 and CDP verification, stable signed release remain outstanding. Previous functionality retained in source; Android integration still unverified.

---
## Historical notes (not current validation)

# WebInspector 0.16.0 — Workspace & System (development candidate)

Native Android Kotlin/Compose, no AI, no WebView, no mandatory root. Incremental update on v0.15.0. No APK included.

## Changes
- Code Studio: real TypeScript Language Service now resolves relative imports among up to 32 explicitly supplied flat workspace filenames. 200,000 UTF-16 units per file, 1 million total for semantic requests. JS/TS active documents, local virtual JS/TS/JSON/JSX/TSX sources, standard library only. No disk/package resolution or arbitrary language service plugins. Still requires Termux/Node; not an LSP server.
- Network: HAR preserves encoded paths, optionally includes URL queries (explicit sensitive-data switch), preserves duplicate query parameters, imports URL-encoded parameter bodies. Postman supports nested collections, string requests, raw, URL-encoded and GraphQL bodies. Files/multipart, unsupported bodies, scripts, auth and most non-allowlisted headers are omitted or skipped. No automatic replay. Review imports and exports, including paths, bodies and query values. Not full format compatibility. Reference: https://github.com/ahmadnassri/har-spec/blob/master/versions/1.2.md .
- System Studio: ZIP backup of appearance settings, saved code workspace, private text workspace and flat plugin scripts/data. Bounded 48 MiB uncompressed and 302 entries; restore only missing files, without overwriting existing data or importing vault/schedule approvals. Settings JSON is included for separate manual restoration; no token/history/SAF backup. Private source may contain secrets; ZIP is not encrypted. No automatic script execution. Restored data should be reviewed.
- Offline export: retains sanitized class/id and a conservative subset of passive inline or same-origin CSS (up to 10 fetched stylesheets, no redirects; max 512 KB accepted CSS), plus the existing bounded image capture. Rejects URLs, imports, escapes, strings and unsupported functions/at-rules. Not a full site mirror; scripts/forms/links and active assets remain disabled.
- Plugin Studio: user-supplied public raw GitHub JSON catalogue with required SHA-256 per entry, filtering and selection for the existing explicit download/review/install workflow. No central index is hosted, no silent install or automatic execution. Example index format: `{"format":1,"plugins":[{"name":"sample.js","title":"Sample","version":"1.0","source":"https://raw.githubusercontent.com/OWNER/REPO/COMMIT/sample.js","sha256":"<64 lowercase hex digits>"}]}`. No unattended updates.
- Optional Shizuku/Sui connection and permission diagnostics via official 13.1.5 API/provider, opt-in permission, UID/version display; no privileged commands or elevated file operations. https://github.com/RikkaApps/Shizuku-API .
- RU/EN localization of major navigation, settings, main inspector labels and welcome text using system locale; remaining tool labels and messages are not fully translated. Existing Material 3 Expressive theme retained; no full redesign.
- Device smoke helper `tools/device-smoke.sh SERIAL APK` installs and checks app process launch on an explicitly selected ADB device. Not run here. CI build still configured.

## Verification (this update only)
- `bash smoke-backup.sh`: 9/9 pure JVM tests.
- `bash smoke-exchange.sh`: 5/5 pure JVM tests.
- `bash smoke-offline.sh`: 7/7 pure JVM tests (CSS gate, not browser archive rendering).
- `NODE_PATH=$(npm root -g) python tests/language-smoke.py`: 9/9 actual TypeScript checks.
- `python tests/bridge-smoke.py`: 5/5 transport tests. Tree-sitter, Prettier, Emmet unavailable; skipped. 35 successful checks total, not including skipped or historical results.
- Kotlin PSI: 0 syntax errors (not type checking). Gradle build attempted, failed before compilation with `UnknownHostException: services.gradle.org`. No APK/signature, no Shizuku/Compose/Android/real CDP integration tests.

## Build
Native Termux: `bash build-termux.sh` with JDK 17/21, SDK 36, native aapt2 and Gradle 8.11.1. Expected debug output `/sdcard/Download/WebInspector-v0.16.0.apk`. Existing release signing support requires your own keystore.

## Remaining
Bundled Lighthouse, Tree-sitter, Prettier, Emmet and TypeScript; full LSP, complete HAR/Postman, full Expressive 2.0 redesign, hosted public marketplace and unattended updates, privileged Shizuku features, complete offline mirroring, encrypted/full backup and full RU/EN localization. Real Android 8–17 testing, CDP runtime verification and stable signed release remain outstanding. This is an incremental source update, not a stable release.

---
## Historical notes (not current validation)

# WebInspector 0.15.0 — Git, Folding & Plugin Updates (development candidate)

Native Kotlin/Compose; no AI, no WebView, no mandatory root. Based on 0.14.0. No built APK.

## Changes
- **Code Studio Git:** opt-in authenticated loopback Git integration, real repository status, working/staged diff, history, stage one file, commit staged changes, fast-forward-only pull, non-forced push of the current branch. Start the bridge with `--git-repo` pointing at one trusted repository root. The app cannot choose a different filesystem path or run arbitrary shell commands. Pull/push require a single HTTPS GitHub origin, explicit confirmation, and current branch/origin validation. Pull requires a clean tree. Existing Git credentials and author configuration remain on the Termux host; no credentials are requested or stored by the app. Use only trusted repository/configuration; Git credential helpers and filters can still run on the host. No clone, branch switching, merge conflict editor, automatic editor-to-repo synchronization, SSH or force push. Local Git commands and authenticated endpoint tested; remote network push/pull not exercised.
- **Editable folding:** Tree-sitter ranges on the current page now collapse through Compose visual transformation with bidirectional UTF-16 offset mapping. Underlying source remains intact. Hidden source edits are rejected; visible edits are allowed and unfold the page to invalidate stale ranges. Only complete outer ranges on the current page collapse. No persistent/per-block fold state; analysis still requires the existing local Tree-sitter bridge. Compose rendering and IME behavior not tested on Android.
- **Plugin updates:** choose a saved isolated plugin, enter public raw GitHub source URL, optionally pin expected SHA-256, download explicitly, compare hashes, review the complete candidate source and confirm installation. Invalid UTF-8, oversize files (32 KB), stale local file, mismatching hash and tampered candidate are rejected. Replacement is atomic and schedules are cancelled on install; reapprove to schedule again. No automatic execution, no background auto-update or public marketplace. Source URL remembered per plugin; SHA-256 comparison does not authenticate publisher unless a trusted expected hash is supplied. No actual remote download or Android job cancellation test in authoring environment.

## Git setup (optional)

```sh
pkg install git python
cd ~/WebInspector0150/WebInspector
python tools/studio-bridge.py --git-repo "$HOME/my-repository"
```

Use an existing trusted Git clone and configure identity/authentication in Git separately. Copy the session token into Code Studio Pro. Select Git Studio and refresh status. The bridge is bound to loopback only. Git-only mode does not require the optional Python/Node editor packages; install those separately for Tree-sitter/Prettier/Emmet/TypeScript/Lighthouse. The other tools share the same bridge token; do not share it with untrusted apps. The repository workspace and editor's private workspace are separate; export edited files into the repository first. Git reference: https://git-scm.com/docs/git-pull and https://git-scm.com/docs/git-push .

## Current validation
- `python tests/git-smoke.py`: 18/18 actual local Git and HTTP endpoint checks, no remote network writes.
- `bash smoke-fold.sh`: 10/10 JVM offset mapping/protected editing checks.
- `bash smoke-plugin-update.sh`: 12/12 JVM update validation and atomic file replacement checks.
- `python tests/bridge-smoke.py`: 5/5 transport checks, optional packages not installed and skipped.
- Total: 45 executed successful checks in this update. Prior results in `tests/results/` are historical, not rerun in this version.
- Kotlin PSI syntax: 0 errors; not Android/Compose compilation. Gradle wrapper `UnknownHostException: services.gradle.org` on `:app:assembleDebug`. No APK, no verified Android UI or release signing.

## Build
Run `bash build-termux.sh` in native Termux with installed JDK, SDK 36, native aapt2 and Gradle 8.11.1. Expected debug APK: `/sdcard/Download/WebInspector-v0.15.0.apk`. GitHub Actions configured but not executed here.

## Still incomplete
Bundled Lighthouse, Tree-sitter, Prettier, Emmet and TypeScript; full workspace LSP; persistent fine-grained folding; full Git workspace integration; complete HAR/Postman compatibility; complete Material 3 Expressive 2.0 redesign; public plugin marketplace and unattended updates; Shizuku; complete offline site archive and backups; RU/EN translation; full real Android and CDP tests, release signing. This source update is not a stable v1.0.0.

---

## Historical notes (not current validation)

# WebInspector 0.14.0 — Editor, Files & Plugin UI (development candidate)

Native Kotlin/Compose. No AI, no WebView, no mandatory root. Based on 0.13.0. No built APK in this archive.

## Changes
- Code Studio Pro: explicit single-document JavaScript/TypeScript semantic completions and syntactic/type diagnostics from the real TypeScript Language Service. Open a JS/TS file, enter the local bridge session token, position the cursor, and tap Get semantic suggestions and diagnostics. Choose a suggestion to replace the reported UTF-16 span. Edits and cursor changes invalidate suggestions. Maximum 200,000 UTF-16 units for semantic analysis; no imports from disk, external types, package resolution, LSP transport or workspace-wide indexing. The existing lexical and Tree-sitter features are retained. Requires the local Node TypeScript package installed by tools/install-code-tools.sh; no internet during analysis. TypeScript is not embedded in the APK.
- Files: select documents or folders, rename, create folders, delete with explicit confirmation, and copy single binary/text files to a chosen destination in the Storage Access Framework. Copy limit 32 MiB, streaming, cleanup of incomplete destination on failure where the provider allows it. No root, no unrestricted storage access. No recursive folder copy or move, no persistent permission grants, no guaranteed overwrite behavior; provider decides supported operations and duplicate names. UI/provider behavior not tested on Android.
- Isolated Plugin Studio: explicitly open declarative native Compose forms returned by reviewed isolated JS. Up to six text inputs and four buttons; each button reruns the same isolated script with a JSON event and the field values. No arbitrary Android actions, networking, filesystem access, or automatic execution. Fields are plain text, not for secrets. Added a fifth offline template, Native text counter. This is a bounded form renderer, not unrestricted custom Compose screens or a public plugin store.

### Plugin form contract
The script receives `input` as JSON when launched in form mode. First event: `{"event":"open"}`. Button event: `{"event":"action","id":"count","fields":{"text":"example"}}`. Return exactly one JSON object by calling `print(JSON.stringify(...))`. Output max 4,000 characters, field values max 1,000 characters; short unique alphanumeric IDs. Example:

```javascript
var event = JSON.parse(input);
var value = event.fields ? String(event.fields.text || '') : '';
print(JSON.stringify({webinspectorForm:1,title:'Text counter',message:'Characters: '+value.length,fields:[{id:'text',label:'Text',value:value}],buttons:[{id:'count',label:'Count'}]}));
```

## Verification (current version only)
- `bash smoke-files.sh`: 12/12 JVM file-name validation and bounded binary-copy tests.
- `python tests/language-smoke.py`: 6/6 actual TypeScript Language Service checks (object properties, prefix spans, type errors, standard library, UTF-16, invalid input). In the authoring environment the globally installed TypeScript was exposed via `NODE_PATH="$(npm root -g)"`. Normally the local package installed in tools/node_modules is resolved automatically.
- `bash smoke-catalogue.sh`: 6/6 Rhino executions, including form open/action. Android form parser/rendering not tested by these JVM checks.
- `python tests/bridge-smoke.py`: 5/5 transport and validation checks; actual Tree-sitter, Prettier and Emmet skipped because dependencies are unavailable.
- Kotlin PSI: 0 syntax errors, not a Compose/Android type check. Gradle build attempted and failed before compilation (`UnknownHostException: services.gradle.org`). No Android UI/SAF/isolated-process tests, no new full CDP run, no APK, no signature.

## Build
`bash build-termux.sh` (native Termux, JDK 17/21, Android SDK 36, aapt2, Gradle 8.11.1). On success: `/sdcard/Download/WebInspector-v0.14.0.apk`. For release signing use your existing keystore as in previous versions.

## Not completed
Embedded Lighthouse/Tree-sitter/Prettier/Emmet/TypeScript, full LSP and editable folding, GitHub commit/push/pull, full HAR/Postman/GraphQL and CDP coverage, full Expressive redesign and RU/EN localization, public plugin store/update system, unrestricted custom plugin layouts, full offline-site archiving, recursive file management, Shizuku, full backups and Android/CDP device verification. This is an incremental source update, not completion of the entire roadmap.

---

## Historical notes

# WebInspector 0.13.0 — Network & System Completion (development candidate)

Native Android, Kotlin/Compose, no AI, no WebView, no mandatory root. Incremental update on v0.12.0; not a stable release.

## Changes
- Studio → Ultimate Studio → OAuth 2.0: authorization-code + PKCE now retains access token, optional refresh token, expiry, original HTTPS token endpoint and client ID as a session. Manual refresh or refresh on explicitly applying a Bearer token when expiry is within 60 seconds. Handles refresh token rotation; if the server omits a new refresh token, retains the old one. Provider must support public client refresh. No scheduled refresh, automatic retries, OIDC or confidential client support. The destination HTTPS origin is shown for confirmation before applying the header. Requests are not sent automatically. Sessions are optionally stored as one AES-GCM encrypted vault record; rotated tokens replace the saved record. Session backups are excluded; applying Bearer makes it available in editable request headers. Old access-token-only entries remain in the existing vault and are not migrated to refresh sessions: reauthorize to create a session. A process interruption during refresh can require reauthorization.
- Studio → Ultimate Studio → Files: Android Storage Access Framework folder picker, browse subdirectories, refresh, up navigation, text preview up to 200 KB, create a new text document. Maximum 2,000 directory entries. No all-files permission, no root; provider restrictions apply. No binary editing, recursive copying, renaming, deletion or persistent grants in this update.
- Isolated Plugin Studio: offline catalogue of four reviewable JavaScript templates (JSON formatter, text stats, local clock, unique lines), arbitrary text/JSON input up to 40,000 characters. No auto-install or auto-execution, no new script privileges; not a public store or auto-updater.

## Verification
- `bash smoke-oauth.sh`: 12/12 pure JVM checks for refresh grant, expiry, rotation, token validation and redacted logging.
- `bash smoke-ultimate.sh`: 14/14 prior network/core checks, including actual local OAuth callback.
- `bash smoke-catalogue.sh`: 4/4 actual Rhino script execution checks (JVM Rhino 1.7.14, Android dependency pinned 1.7.15).
- Kotlin PSI scan: zero syntax errors, not Android/Compose type-checking.
- `bash gradlew --no-daemon :app:assembleDebug` failed before compilation: UnknownHostException services.gradle.org. No APK or Android integration test. Real OAuth provider, JSON adapter, Android Keystore, Storage Access Framework UI, isolated Android service and full CDP remain unverified. Historical test totals below are not new runs.

## Build
`bash build-termux.sh` in native Termux with JDK 17/21, SDK 36, native aapt2 and Gradle 8.11.1. Debug output: `/sdcard/Download/WebInspector-v0.13.0.apk`. Release signing still requires your existing keystore. CI is configured but was not run here.

## Still incomplete
Native bundled Lighthouse/Tree-sitter/Prettier/Emmet/TypeScript, full LSP and editable folding, GitHub commit/push/pull, full HAR/Postman/GraphQL and browser protocol parity, full Expressive redesign and RU/EN translation, public plugin store/custom UI/update system, full offline site mirroring, expanded file manager, Shizuku, full backups, live Android/CDP tests and release build/signature. Do not treat this partial source update as completion of the full roadmap.

References: https://www.rfc-editor.org/rfc/rfc6749.html (section 6); https://www.rfc-editor.org/rfc/rfc9700.html ; https://developer.android.com/training/data-storage/shared/documents-files .

---

## Historical v0.12.0 and earlier notes

# WebInspector 0.12.0 — Ultimate Completion (development candidate)

Native Kotlin/Compose source update on 0.11.0. No AI, no WebView, no mandatory root. **This is not a stable release or a built APK.**

## Changes in 0.12.0
- DevTools: inline indexed Source Map v3 sections, nested offsets, source/name index remapping, original source lookup. External section URLs still unsupported. HTTP response-stage CDP interception with explicit opt-in, text-body read/replace, status/header edits and release. Heap retained-size analysis of the current snapshot using a bounded strong-edge dominator graph, excluding weak edges; top retained nodes and immediate dominator IDs shown. Not equivalent to Chrome's full heap heuristics; file cap 16 MiB, node cap 200,000, edge cap 1,000,000.
- Code Studio: private workspace persistence for up to 32 files, 16 MB total UTF-8, atomic replacement, optional debounced autosave (off by default), manual save, restore when reopened. Save manually before exiting immediately. Existing paged editor, lexical completion and local-bridge tools retained.
- Network: Android 14+ system HTTP engine accepts GET/HEAD/POST/PUT/PATCH/DELETE/OPTIONS, explicit headers and text bodies (2 MiB), response preview, actual negotiated protocol. QUIC is enabled but not guaranteed, no auto redirects, custom proxy unsupported for this engine. Ordinary OkHttp path retained. API references: https://developer.android.com/reference/android/net/http/UrlRequest.Builder and https://developer.android.com/reference/android/net/http/UploadDataProvider .
- Interface: persisted intensity control for navigation motion and page transitions, optional main navigation haptics. Existing Expressive layout retained; not a complete visual redesign.
- Plugins: multiple named persistent JobScheduler tasks (up to 100, subject to system quotas), per-job SHA-256 approval and output, reboot persistence via RECEIVE_BOOT_COMPLETED permission; cancel by name; deleting a plugin cancels its job. Execution remains permissionless and isolated; Android may defer jobs. No automatic download/run, no network or file grants for scheduled jobs. Old single schedule output is not migrated.
- System: explicit editor-workspace export/import via SAF, validate before confirmation, restore by atomic replacement. Backup may contain private source code; encrypted token vault is excluded. Appearance backup includes the new navigation settings. Other data types are not included.

## Build
`bash build-termux.sh` from the extracted WebInspector directory (requires native Termux, JDK 17/21, SDK 36, native aapt2, Gradle 8.11.1). Debug APK output `/sdcard/Download/WebInspector-v0.12.0.apk`. The existing CI workflow can build on GitHub Actions after dependencies are available; it has not been run here.

## Validation and outstanding work
See `tests/results/v0.12.0-*` for current logs. 34 JVM checks were run in this version: workspace 6, dominators 4, code 10, ultimate core 14. Full Chromium fixture was attempted again: page discovery passed but HTTP navigation was blocked by managed browser policy, so IndexedDB/ServiceWorker/Fetch tests could not run. Previous version logs are historical only. Android UI, JSON parsing on device, HTTP/3, response interception, JobScheduler, persistence on reboot, signing and performance are not verified. Gradle wrapper fails on DNS before Android compilation. No APK produced. Kotlin PSI parsing is syntax only.

Still not complete: bundled Lighthouse/Tree-sitter/Prettier/Emmet, LSP, fully editable folding, Git commit/push/pull; full CDP multi-target/worker debugging and IndexedDB schema operations; full heap UI and external Source Map sections; complete HAR/Postman/GraphQL, OAuth refresh, unlimited tabs, expanded mock and device traffic monitoring; full Expressive redesign, shared transitions, predictive gesture animation, 60–144 Hz benchmarks; public plugin store, embedded TS, safe update system, custom UI, full permission API; full offline mirroring, general file manager, Shizuku, all-data backup, RU/EN translation; full Android test matrix, release signing and publication. Do not interpret the partial features as completion of those items.

---

## Historical 0.11.0 and earlier notes (not current verification)

# WebInspector 0.11.0 — Ultimate Studio (development candidate)

Native Kotlin + Jetpack Compose; Android 8+ target, Material 3 Expressive, no WebView, no AI, no root requirement. This is a source update on 0.6.0, **not a verified stable release**. Open Studio → Ultimate Studio.

## New modules
- Network 2: direct HTTP/1.1 and HTTP/2 requests using OkHttp, DNS/connect/TLS/send/wait/read timing, per-request HTTP/SOCKS proxy, 12 recent in-memory requests, status/latency/body assertions, HAR 1.2 multi-entry export and import (up to 2,000 entries), Postman raw request import with allowlisted headers, root GraphQL query/mutation field introspection. HAR excludes arbitrary headers, cookies, URL query strings and bodies by default; optional bodies may contain private data. Timing is an approximation from client-side events, not a complete browser trace. Imported requests are never sent automatically. HTTP/3/QUIC is a GET-only probe via Android's system engine on API 34+, showing actual negotiated protocol; fallback possible. Existing HTTP and CDP tools are retained. Main HTTP request tabs increased from 100 to 1,000 (URL/method only persisted, no secret headers/bodies persisted; old response cache bounded).
- OAuth: explicit public-client authorization-code + S256 PKCE flow via external browser, temporary loopback callback, state validation, HTTPS endpoints, token exchange, opt-in Android Keystore vault storage. Requires provider support for loopback redirects; no refresh-token automation or OIDC validation. Applying token to a request is explicit; review its HTTPS destination.
- DevTools: reverse Source Map v3 lookup and original-source breakpoint via selected generated script. Maps are basic, unindexed maps; binding a map to the correct script remains a user action.
- UI: navigation rail for screens >=700dp, lazy request tab bar, haptic navigation and back navigation to home. Prior Expressive palette, welcome, Compact and motion settings retained. Not a complete Expressive 2.0 redesign.
- Isolated Plugin Studio: separate Android isolated UID with no app file/network grants, manual JS runs, optional selected HTML input, local reviewed plugin library, raw GitHub download and optional SHA-256 check. TypeScript transpilation via optional local bridge (not type-checking and not a bundled TS compiler). One periodic isolated plugin job, minimum 15 minutes, pinned source hash, latest output and cancellation; approximate scheduling, no reboot persistence, no network/file/input bridge for scheduled jobs. The older explicitly granted trusted Plugin Studio remains separate.
- System Studio: settings-only JSON backup and confirmed restore, private text workspace with SAF import/export, passive offline HTML + same-origin raster images ZIP, open Termux. Offline snapshot is sanitized, not a full website clone; scripts, remote CSS, links and dynamic behavior omitted. No Shizuku integration.
- Release script: optional existing user-owned keystore via `WI_RELEASE_KEYSTORE`, `WI_RELEASE_STORE_PASSWORD`, `WI_RELEASE_ALIAS`, `WI_RELEASE_KEY_PASSWORD`, then `bash build-termux.sh release`. No credentials bundled. Default `bash build-termux.sh` builds debug. No signed APK was produced here.

## Verification
Current standalone checks: HTTP 19, palette 12, Studio 19, Pro 26, capture 10, Code Pro 10 (including reverse map), Ultimate core 14 (includes real loopback OAuth fixture), bridge 5, runtime-only Chromium CDP 8 = 123 passing checks. Kotlin PSI syntax parser reports 0 errors, which does not validate Android/Compose types. Full Chromium HTTP fixture is blocked by the managed browser policy (`Your organization doesn’t allow you to view this site`); IndexedDB, Service Workers and Fetch not verified. Gradle cannot download (`UnknownHostException: services.gradle.org`); SDK 36 absent. No APK build, device integration test, memory/battery benchmark or release signing completed. New Android-specific network, OAuth UI, isolated process, job scheduling, backup/offline archive, and adaptive navigation need real Android testing. TypeScript/Tree-sitter/Prettier/Emmet/Lighthouse package availability and Android compatibility remain unverified.

## Remaining work
Embedded Lighthouse/Tree-sitter/Prettier/Emmet, LSP, editable folding; full Postman/GraphQL/HAR fidelity and HTTP/3 general request transport, unlimited tabs, advanced mock server, device-wide network monitoring; full animation redesign, shared transitions, predictive gesture animation, translated UI; public plugin store, unattended updates, custom plugin UI, fully typed/permissioned plugin API; complete offline mirroring, general file manager, Shizuku, full backups; stable build, full audit, profiling, device matrix and release publication.

References for new implementation: RFC 8252 (native OAuth) https://www.rfc-editor.org/rfc/rfc8252.html ; Android HttpEngine https://developer.android.com/reference/android/net/http/HttpEngine ; Android UrlRequest.Callback https://developer.android.com/reference/android/net/http/UrlRequest.Callback .

---

# WebInspector 0.6.0 — Code Studio Pro

Native Android web inspection tools: Kotlin, Jetpack Compose, Material 3 Expressive, Android 8.0+, no root required and no WebView. No AI features, assistant, model providers, or AI-analysis code.


## v0.6.0 — Code Studio Pro + DevTools visuals

- Advanced → Performance: interactive sampled CPU flame chart, zoom, timeline position, depth and tap inspection; import a `.cpuprofile` or visualize the current recording.
- Advanced → Memory: import two heap captures, compare object counts and shallow bytes grouped by node name. Visual analysis is capped at 16 MiB (raw capture limit remains 64 MiB). No retained-size or dominator-tree analysis.
- Advanced → Debugger: standard Source Map v3 VLQ generated-to-original position lookup, embedded source excerpts, explicit URL download or import. Indexed maps and automatic original-source breakpoint mapping are not implemented.
- Advanced → Lighthouse: trigger the official Lighthouse CLI from the Android interface via an optional authenticated local bridge, view the real JSON report. Node/Chrome are NOT bundled in the APK. A compatible user-started Chrome debug endpoint is required on the bridge host. An Android Chrome CDP endpoint is not automatically exposed by the app. The older JSON import remains.
- Code Studio: paginated editing (2 million UTF-16 code units; file import limit 2 MB; 32 tabs), cursor-based completion, jump to line, interactive page minimap, undo/redo within each page, search/replace and local JSON formatting. Completion is lexical/document-symbol based, not a full LSP. Fold mode is a read-only collapsed preview; switch back to edit. Workspaces are in-memory until exported.
- Real Tree-sitter grammars for HTML/CSS/JavaScript/JSON, Prettier formatting, and Emmet expansion are invoked via the optional local bridge; the offline lexical fallback remains. No fake parser or audit scores.
- Native local SVG (AndroidSVG), raster image and font preview, public raw GitHub source import. No repository commit/push/auth integration.

### Optional local tools (Termux or compatible Linux runtime on the device)

```sh
# From the unpacked WebInspector directory:
# Native Termux packages: python, nodejs, clang, make, pkg-config (as needed).
bash tools/install-code-tools.sh
tools/.studio-env/bin/python tools/studio-bridge.py
```

Copy the printed session token into Code Studio or Lighthouse. The app only calls `127.0.0.1:8765`; don't expose the service publicly. Bridge and browser debug endpoint must be on a host reachable as the phone's loopback (the bridge can run in local Termux/Debian). Depending on Android/CPU architecture, Tree-sitter Python wheels may require local compilation; installation and compatibility are not verified on Android. If running Lighthouse against a browser on another host, use the prior CLI + JSON import workflow. Use a disposable browser profile; audits may reload pages and clear storage. No AI, no WebView, no required root.

### v0.6.0 verification in the authoring environment

- 86/86 previous standalone JVM tests (HTTP 19, palette 12, Studio 19, Pro 26, capture 10).
- 9/9 new pure JVM tests (`bash smoke-code.sh`).
- 5/5 local bridge access/validation checks (`python tests/bridge-smoke.py`). Actual Tree-sitter, Prettier, Emmet and Lighthouse were not run because the packages are absent and network DNS is unavailable.
- 8/8 Chromium runtime-only CDP checks (`python tests/cdp-smoke.py --runtime-only`). Full HTTP fixture fails due to the environment's managed browser policy; IndexedDB, Service Worker and HTTP interception remain unverified in a real browser.
- Android build blocked by missing Gradle/SDK and `UnknownHostException: services.gradle.org`; no APK or Android UI validation. Syntax-only checking is not compilation against Android/Compose.


## v0.5.0 — Advanced DevTools

Open Studio → DevTools Pro → connect to a page → Advanced. All seven modules are present; actual functionality depends on the connected browser's CDP domains and permissions. The app still has no WebView, no AI, and does not automatically enable remote debugging.

- **Lighthouse:** `tools/lighthouse-audit.sh` runs the official Google Lighthouse CLI (requires supported Node, `npm install -g lighthouse`, compatible desktop/headless Chromium or an already reachable debug port). JSON and HTML reports, four categories: performance, accessibility, best practices, SEO. Android imports JSON up to 16 MiB and renders genuine category scores, audit search/filter and raw audit details. No bundled engine, no in-app browser launch, no PageSpeed API, no fake scores. Use a disposable Chrome profile: Lighthouse navigation can change browser state. Example:
  ```sh
  bash tools/lighthouse-audit.sh https://example.com ~/WebInspector-audits 9222
  ```
  Copy the generated JSON to the phone and import it in Lighthouse. Run the script without a port to let Lighthouse start a compatible Chrome. Stock Android Chrome is not an embedded Lighthouse runtime; native Termux availability depends on Node and the browser installed.
- **IndexedDB:** origin or storage key, main frame discovery, schema, stores, indexes, metadata, paginated entries, exact primary-key deletion, clear, database deletion (explicit confirmation). JSON-only add/put through current main frame Runtime, checks origin, aborts schema creation. Non-JSON structured clone values, binary data, schema editing and full cross-frame writes are not implemented.
- **Service Workers:** registration/version event lists, start, stop, update, skip waiting, unregister, stop all, bypass and force-update controls. Some optional/experimental commands are not available on every browser. Raw error details are shown. No separate worker debugging frontend.
- **Performance:** metrics, CPU sampling interval and export, trace recording/IO.read stream, precise coverage, navigation/resource timing. Exports `.cpuprofile` and `.json`; no interactive flame chart or timeline analysis inside APK.
- **Intercept:** explicit opt-in URL wildcard, up to 50 paused requests; continue unchanged or edit URL/method/headers/body, fail, synthesize response. Request-stage interception only, not a system proxy. No auth interception or automatic editing. Disable Fetch before leaving; closing a session detaches CDP. Browser can reject a command; check errors. Request headers are memory-only and may be sensitive.
- **Debugger:** parsed scripts, script source (bounded preview), URL or script breakpoints with conditions, remove, pause/resume/step, exception modes, call stacks, scope properties and paused-frame evaluation. No source-map resolving, inline IDE breakpoints, or multi-target attach.
- **Memory:** usage and DOM counters, GC, heap snapshots, tracking allocations and sampling. Stream snapshot chunks to private temporary files and export `.heapsnapshot` / `.heapprofile`. Export before closing session. No retained-size graph, dominator tree or snapshot comparison in app.

Capture files are limited to 64 MiB and incomplete files are deleted on failure; each new capture replaces the previous export. CDP incoming messages are limited to 8 million characters and outgoing commands to 200,000. CPU and sampling profile responses can exceed the inbound limit. Protocol commands have timeouts (60s, 300s for heap capture). Native capture handling remains untested on Android. The previous v0.4.0 modules remain intact.

### v0.5.0 verification

- `bash smoke-capture.sh`: 10/10 actual JVM file lifecycle/bounds tests.
- `python tests/cdp-smoke.py --runtime-only`: 8/8 live Chromium 144 protocol checks (not the Android transport/UI). Local HTTP fixture blocked by browser organization policy in preparation environment, so IndexedDB, workers, Fetch tests not completed there. `python tests/cdp-smoke.py` runs full suite on a machine where localhost navigation is permitted; needs Python websocket-client and Chromium. The fixture uses an isolated temporary profile.
- Kotlin PSI syntax scan: no syntax errors; not Android/Compose type-checking. Android SDK and dependency downloads unavailable. Lighthouse executable not installed, so CLI execution not validated; shell syntax checked only. No APK generated.

Protocol docs: https://chromedevtools.github.io/devtools-protocol/ and https://github.com/GoogleChrome/lighthouse .

## Existing tools (Studio v0.4.0)

- **DevTools Pro:** discover page targets via a user-provided `/json/list` endpoint; connect to the chosen page's WebSocket; explicitly enable CDP domains. DOM tree (bounded snapshot), filter/select node, outerHTML/attribute edits, computed and matched CSS, highlight overlay; browser Runtime evaluation and console events. Network request waterfall (up to 300 request IDs), response status and completion duration. Cookies list/set/delete by URL, DOM local/session storage list/set/remove, IndexedDB database/store read, service worker events, Performance metrics, CPU profile start/stop, mobile viewport override/reset. Raw JSON is used for many responses; no full Chrome frontend. Protocol reference: https://chromedevtools.github.io/devtools-protocol/ .
- **Code Studio:** local file tabs (up to 32), SAF import/export, lexical syntax coloring, approximate line-number gutter, undo/redo history, regex find/replace, simple word suggestions, basic Emmet tag expansion, JSON formatter, line-density overview. Tabs are in memory; export edits manually. Not Tree-sitter, a language server, or a fully scroll-synchronized editor.
- **Network Pro:** HTTP/1.1 and negotiated HTTP/2 via OkHttp; reports actual protocol; no redirects, request variables, Basic/Bearer, PATCH, multipart file attachment (8 MiB), API assertions, response-time bars, bounded SSE listener (60 s / 200 events), GraphQL introspection request helper, Google DNS over HTTPS. Saved collection URL/method metadata, limited Postman raw request import, local one-route JSON mock server. Optional Android Keystore AES-GCM token/password vault; no plain-text fallback. Main HTTP screen adds up to 100 tabs and persists URL/path + method only (no credentials, queries, headers or body); in-memory responses may use significant memory.
- **Plugin Studio:** trusted Rhino JavaScript, local library, file import, GitHub raw source fetch for review (never auto-executed), per-run network permission for a single explicit origin (GET, no redirects) and private file permission. `HTTP.get`, `HTML.parse(...).querySelectorAll`, `Files.writeJSON`, `Files.read`, `UI.notify` (log). Synchronous, bounded bridge calls; best-effort JS time limits, not process isolation. No arbitrary Java access. Run only trusted scripts. Local plugin data view/delete.
- Existing tools retained: static DOM/CSS and HTML audit, original HTTP inspector, cURL and limited HAR, JSON tree/diff, DNS/TLS, local JS, raw WebSocket/CDP, resource ZIP and loopback preview, live onboarding, Monet/manual palette/AMOLED, Compact Mode, expressive animations and floating navigation.

## Use CDP safely

Use only a browser you own or administer, with remote debugging enabled and a reachable HTTP endpoint (often via development-machine ADB forwarding). Enter the endpoint in Studio → DevTools Pro and tap Find targets, then choose the page and Enable DOM / CSS / Network / Runtime. Not every browser exposes every CDP domain. Never expose the debugging port publicly. No automatic enabling of Chrome debugging, traffic interception, or access to another app's private data. CDP messages can include sensitive browser content; no automatic export or persistent logging. The new tools close on leaving their screen. CPU profiling data and large DOM responses may exceed limits; refresh/reduce scope if so.

## Previous v0.4.0 limitations (historical)

Actual Lighthouse, complete HAR trace, Tree-sitter, full language autocomplete, code folding, full synchronized minimap, SVG/font/image previews in the editor, OAuth 2.0 flow (manual bearer accepted), GraphQL schema-based completion, full Postman import, HTTP/3, complete offline-site rewriting, general file manager, automatic plugin tasks/custom screens, TypeScript, isolated process/marketplace, Shizuku, settings backup/restore, full RU/EN localization, and tablet/adaptive layout overhaul. Material 3 Expressive UI is retained and reused, not fully redesigned. Termux integration remains manual cURL copy and build script. Basic static HTML audit is not Lighthouse. ZIP contains HTML and a bounded set of same-origin resources with original links; not an autonomous offline copy.

## Build

Android SDK 36, JDK 17 or 21, AGP 8.7.3, Gradle 8.11.1. Existing Gradle dependency versions unchanged: Material3 1.4.0-alpha15, Rhino 1.7.15, OkHttp 4.12.0, jsoup 1.19.1.

```sh
bash gradlew :app:assembleDebug
```

Native Termux with SDK 36 and native aapt2 already installed:

```sh
bash build-termux.sh
```

Output: `/sdcard/Download/WebInspector.apk` and `/sdcard/Download/WebInspector-v0.6.0.apk` (debug-signed). GitHub Actions runs Android unit tests, lint and debug build in a connected environment.

## Validation

- `bash smoke.sh`: HTTP JVM tests.
- `bash smoke-palette.sh`: color input tests.
- `RHINO_JAR=/path/to/rhino.jar bash smoke-studio.sh`: prior Studio and mock tests.
- `RHINO_JAR=/path/to/rhino.jar bash smoke-pro.sh`: editor utilities, variables/auth, API checks, SSE parsing, waterfall model, plugin bridge contract.
- Kotlin PSI syntax scan: not a Compose/Android compiler type check.
- Full Android build not completed in preparation environment: missing SDK/Gradle dependencies; Gradle wrapper download failed with UnknownHostException services.gradle.org. Live CDP, OkHttp integration, Android Keystore, Compose UI and Android on-device tests remain unverified. Source ZIP, not APK. JVM Rhino test runtime is 1.7.14 vs Android pinned 1.7.15.

## License

MIT project; external dependencies retain their licenses. No dependencies bundled beyond existing Gradle wrapper.
