# WebInspector — preliminary source revision / Предварительная ревизия
Version remains 0.26.0: this is not a 1.0.0 release.

## Changes / Изменения
- CDP transport now reports Page.navigate errorText instead of silently treating failed navigation as success. Regression test added. Original Lighthouse bundle unchanged.
- Live test supports direct connections and opt-in trace diagnostics (WI_TRACE_DEBUG=1). Actual Chromium trace showed chrome-error://chromewebdata; the subsequent run exposed net::ERR_BLOCKED_BY_ADMINISTRATOR. Navigation remains unverified on a working browser.
- Termux build derives output version from Gradle and validates the release keystore path before building.

## Requirements / Соответствие
| Area | Status |
|---|---|
| Lighthouse | Original engine present; transport fix tested; live navigation blocked; original HTML export not completed |
| Tree-sitter, Prettier, Emmet | Build-time integration retained; generated bundles not verified; npm DNS unavailable |
| TypeScript / LSP | Existing compiler and language service; 25 VM checks; full LSP and Android integration unverified |
| HAR / Postman | Existing partial implementations; full sandbox and compatibility not completed |
| Network protocols | Existing implementations retained; full protocol matrix not verified |
| Material 3 Expressive | Existing UI retained; full redesign not completed |
| Plugin Store | Existing static site and publication workflow retained; not deployed |
| Shizuku | Existing integration retained; device verification not performed |
| Offline archive | Existing passive bounded archive; full resource capture and resume not completed |
| Backup | Existing AES-GCM bounded backup; full streaming and atomic restore not completed |
| RU/EN | Existing partial localization; full coverage not completed |
| Security / optimization | Existing safeguards retained; full audit not completed |
| Build / signing | Existing Gradle config; no SDK or Gradle in environment; user key not supplied |
| Tests | 21 JVM suites, 25 LSP VM checks, 7 Lighthouse VM checks; live navigation failed; no Android compilation or instrumentation run |

## Build / Сборка
In native Termux with JDK 21, SDK 36, native aapt2, Node/npm and Python 3: `bash build-termux.sh debug`. For release set WI_RELEASE_KEYSTORE (absolute path), WI_RELEASE_STORE_PASSWORD, WI_RELEASE_ALIAS, WI_RELEASE_KEY_PASSWORD, then `bash build-termux.sh release`. Never publish signing secrets. See README.md for existing instructions. Logs for this revision are in tests/results/final-*.log; older logs are historical, not current evidence.
