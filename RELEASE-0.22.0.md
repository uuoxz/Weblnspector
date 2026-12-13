# 0.22.0 — Embedded Google Lighthouse

Based on v0.21.0. The genuine Google Lighthouse 13.0.1 DevTools worker bundle and its original third-party-web dataset are included directly under `app/src/main/assets/lighthouse`. Extracted unchanged from Debian Chromium's installed resources.pak (resource IDs 50612 and 50619); Apache-2.0 license, Chromium distribution notices, and checksums provided. The worker is run through the app's existing Javet V8 runtime. No Node.js, Termux, PageSpeed API, WebView, or external Lighthouse executable is required at runtime by the new implementation. A reachable compatible Chrome/Chromium CDP page is still required; an Android Chrome debugging endpoint is not automatically enabled. Use a disposable tab/profile; audit can navigate the tab, change browser emulation and cache. Storage reset is disabled. Do not expose CDP ports publicly.

## Implementation
- Native Compose UI: page discovery, direct page WebSocket, Navigation, Snapshot and Timespan modes, mobile/desktop form-factor settings, status, cancellation and finish recording, report import/export, audit filtering/pagination and raw details. Snapshot/Timespan do not have the same category/metric scope as navigation. Screen emulation is disabled by the official DevTools config; current target viewport is used. Local CLI files remain as optional external tooling, not used by the new embedded UI.
- Dedicated private V8 runtime and CDP session/event adapter, timer pump, browser API compatibility shims, Android URL host, queue/report bounds and four-minute run limit. No arbitrary host bridge is exposed to the inspected page. Runtime errors are preserved, never replaced with fabricated scores.
- Build-time and packaged-APK integrity gate verifies genuine pinned worker and dataset; Android instrumentation tests exercise native V8 boot and URL host. New UI labels partially localized in RU/EN.

## Actual checks
- 6/6 standalone V8-context checks with the host shims (URL callback simulated with native WHATWG URL, not Android OkHttp).
- Snapshot: real Chromium report with 83 audits, three categories, no runtimeError (before adding the extra dataset, which was not required for this snapshot).
- Timespan: real Chromium report with 48 audits, two categories, no runtimeError (final dataset and host shim).
- Navigation: official result returned 151 audits across four categories but `NO_NAVSTART`; **not a pass**. Independent Page.navigate verified `net::ERR_BLOCKED_BY_ADMINISTRATOR` for the local fixture. No attempt made to bypass browser policy. A successful full navigation/performance audit has not been verified.
- Android SDK/Gradle unavailable in this environment; Android/JNI integration and device tests not executed. No APK or signing verification. This is embedded source implementation, not a fully verified Android release.
- Other unfinished roadmap items from v0.21.0 remain unchanged. Previous features are retained in the source archive, not regression-tested in this update.

## Build and use
`bash build-termux.sh` with existing Android toolchain. If unrelated optional editor npm downloads fail, `WI_EMBED_EDITOR=0 bash build-termux.sh` skips those engines for **debug only**; Lighthouse remains bundled and checked regardless. Release still requires all editor assets and owner's signing key. In Advanced DevTools > Lighthouse, discover or enter a trusted CDP page, choose mode, run embedded Lighthouse. No local bridge token needed. A compatible debug browser is required. Official upstream documentation: https://developer.chrome.com/docs/lighthouse/overview and https://github.com/GoogleChrome/lighthouse.
