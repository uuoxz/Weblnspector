# WebInspector stable-release candidate audit

This tree continues directly from `WebInspector-v0.26.0-Completion-Candidate-Source.zip`.
It is intentionally **not** renamed to v1.0.0 because two mandatory release gates cannot be truthfully confirmed in this environment: generated npm engine assets are unavailable because the npm transport is blocked, and Android compilation/device instrumentation cannot run because the Gradle distribution cannot be downloaded.

## Final-gap changes

- Original engine packaging: exact pinned Tree-sitter/grammars, Prettier, Emmet, Postman Runtime/Collection/Sandbox dependencies; retry/cache/registry strategy; package-lock reproducibility; version/license/functional asset verification; release build fails closed if generated assets are absent or invalid.
- Postman: original Collection SDK normalization bridge added; Runtime/Collection/Sandbox are included in the generated engine bundle and export-checked; Android isolated runner now supports bounded `pm.sendRequest` through host IPC plus persistent collection/environment variables and a larger assertion surface. Full upstream Sandbox API equivalence is not claimed.
- HAR/HTTP: request headers are ordered `List<Pair<String,String>>`; duplicate headers survive import/replay/export; local-server regression added.
- Backup: verified encrypted bundle is materialized only as an authenticated temporary ZIP; selected entries stream to staging while size/SHA-256 are checked; atomic replace/rollback remains.
- Plugin authenticity: SHA-256 remains; ECDSA P-256 author signatures cover name/version/source/hash/permissions; author-key pinning protects updates; GitHub Pages generator can sign with a GitHub Actions secret; unsigned catalogues cannot silently auto-update.
- Kotlin/Compose lifecycle: editor V8 session initialization moved off the main thread and is closed with the composable lifecycle. Static audit covers WebView, blocking coroutine APIs, trust-all TLS, ProcessBuilder, isolated plugin service and V8 creation sites.
- RU/EN: resource parity plus source-level checks for every literal `studioLabel(...)` call and direct UI literals.
- Android device tests: stable-release instrumentation covers original Postman bundle presence, duplicate headers/HAR extensions, editor V8 lifecycle and isolated `pm.sendRequest` bridge.

## Real test results in this environment

- JVM regression suites: 24/24 suites passed, 0 failed (`tests/results/final-regression.log`).
- HTTP smoke: 20/20, including repeated request headers.
- Backup: 18/18, including streaming atomic restore/no-overwrite.
- Plugin ECDSA signature: 6/6.
- Postman script core: 16/16, including `pm.sendRequest` callback and pre-request use.
- LSP embedded VM: 29/29; protocol: 15/15.
- Lighthouse embedded bridge: 7/7.
- Localization: EN 579 / RU 579, missing 0, blank 0, unregistered studioLabel literals 0, direct UI literals 0.
- Source syntax: shell/Python/JavaScript PASS.
- Static Android source audit: PASS.
- Real Lighthouse Navigation via headless Chromium/CDP: blocked by Chromium with `net::ERR_BLOCKED_BY_ADMINISTRATOR`; failure is preserved in `tests/results/final-lighthouse-live-navigation.log`.
- Engine generation attempt: npm registry unavailable; `tests/results/final-engine-packaging.log` and `final-engine-assets.log` record this. Generated Tree-sitter/Prettier/Emmet/Postman assets are therefore not claimed present.
- Android Kotlin compilation attempt: Gradle wrapper cannot download Gradle 8.11.1 because `services.gradle.org` is not resolvable; see `tests/results/final-android-compile.log`. No APK was built.

## Reproducible Termux release path

`build-termux.sh` invokes `tools/prepare-embedded.sh` and `tools/verify-engine-assets.py --full` before Gradle. The engine installer first tries a local npm cache and then configured registries. After an online install it requires a lockfile, removes `node_modules`, repeats installation with `npm ci`, verifies exact direct package versions/licenses, performs Tree-sitter/Prettier/Emmet/Postman functional checks, writes hashes/licenses, and verifies the generated assets. Runtime use of Node.js/Termux is not required.

Device instrumentation can be run independently with `tools/run-android-device-tests.sh` on an authorized phone.

## Remaining release blockers

1. The generated original engine assets (`editor-tools.js`, Tree-sitter grammar bundle and `postman-original.js`) must be produced once in an environment with npm access and the `--full` verifier must pass. They were not generated here.
2. The Android project must compile and the instrumentation suite must pass on a real Android device. This environment cannot fetch Gradle/Android dependencies.
3. Although original Postman Runtime/Collection/Sandbox are now package/build-gated and Collection SDK normalization is used, the Android runner still exposes a bounded compatibility API around the isolated sandbox rather than proving complete behavioral equivalence with every upstream Postman Sandbox/Chai API. `pm.sendRequest` and the tested APIs are implemented; full upstream API parity remains an explicit limitation.
4. A successful live Lighthouse Navigation LHR cannot be demonstrated in this Chromium environment because Chromium itself blocks navigation by administrator policy.

Because of these blockers, this source tree remains `0.26.0` rather than being falsely labeled `1.0.0`.
