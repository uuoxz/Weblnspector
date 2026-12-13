## 0.24.0
- Multi-file rename preview and application, LSP rename/highlights.
- Text multipart exchange and corrected variable encoding.
- Encrypted plugin report backup and restore preflight.
- Responsive passive CSS, Shizuku timeout and disk counters, additional translations.

# 0.22.0 — Embedded Lighthouse

Official Chromium Lighthouse 13.0.1 and third-party-web dataset bundled, native V8/CDP adapter, three modes, report export and asset verification. Real Snapshot and Timespan reports passed; navigation blocked by browser policy; Android build not verified. See RELEASE-0.22.0.md.

## v0.21.0 — source preview

In-process TypeScript LSP adapter, Tree-sitter WASM build integration, stricter release assets/signature gates, scoped Postman variables, query-aware passive site export, searchable catalogue generator and read-only Shizuku diagnostics. Android build and npm bundles blocked; no APK or deployment. See RELEASE-0.21.0.md.

## 0.20.0 — Embedded TypeScript (development candidate)
- Bundle actual TypeScript 5.8.3 and standard library assets; V8 Android integration, tested JS core only.
- Optional build-time Prettier / Emmet assets pipeline (DNS-blocked; not bundled yet).
- Original HAR/Postman archival round trip; expanded passive 24-page offline planner.
- GitHub Pages catalogue publication workflow, Shizuku read-only connection diagnostics, partial shared RU/EN labels and UI shapes.
- 7/7 standalone JS checks and 13/13 site planner checks. Android compilation and actual Pages deployment not performed.
- Lighthouse, Tree-sitter, embedded LSP, full executable Postman/HAR support, full UI localization and complete backup remain unfinished.

## 0.19.0 — Build & Regression (development candidate)
- AGP 8.10.1 / Gradle 8.11.1 for API 36.
- Incremental LSP synchronization and stricter edit validation.
- Unified JVM regression runner, APK metadata/signature gate, strengthened device launch check.
- 20 JVM suites, 15 LSP, 12 TS, 18 Git, 5 bridge checks passed; 7 simulated release gate cases passed.
- Android build blocked before compilation by DNS; no APK or real signing verification.

## 0.18.0 — Workspace Completion (development candidate)
- Bounded multi-page archive with local page links; encrypted portable settings metadata.
- Multi-file TS hover, definition, references; tested stdio LSP adapter.
- Static plugin-store publishing template; Postman collection export.
- Shared expressive control refinements, partial RU/EN, Shizuku backend labels.
- Signed release workflow and optional launch matrix; Android build blocked by DNS. No signed APK.
- 69 successful checks in this update, 0 Kotlin PSI syntax errors; Android integration tests not run.

# 0.17.0

- Authenticated password-encrypted backups with opt-in appearance restore.
- Passive inline styles and internal offline anchors.
- Opt-in opening-time plugin update scans with review-only installation.
- 46 current JVM checks passed; Android compilation blocked before Gradle setup.

# 0.16.0

- Multi-file semantic service, private backup ZIP, passive CSS export, HAR/Postman extensions, public catalogue import, optional Shizuku diagnostics and partial RU/EN shell localization.
- 35 new/current successful tests; Android build blocked by DNS.

# v0.15.0 — Git, Folding & Plugin Updates development candidate
- Opt-in Git repository bridge, real local status/diff/log/stage/commit and explicit fast-forward pull/non-forced push.
- Editable collapsed blocks with UTF-16 mappings and hidden-source protection.
- Reviewed plugin updates with SHA-256 and atomic replacement; schedule reapproval required.
- 45 current executed checks passed; Android build blocked by DNS. See README for limitations.

# v0.14.0 — Editor, Files & Plugin UI development candidate
- Actual single-document TypeScript semantic completion and diagnostics through authenticated loopback bridge.
- SAF folder creation, rename, confirmed delete, bounded single-file copy.
- Bounded isolated native plugin forms and example template.
- 29 current successful checks (12 JVM file, 6 TypeScript, 6 Rhino, 5 bridge). Kotlin syntax scan clean; Android compilation blocked by DNS.

# v0.13.0 — Network & System Completion development candidate
- OAuth refresh sessions, expiry, rotation, encrypted persistence and destination confirmation.
- SAF folder browsing, text preview and new text document creation.
- Offline four-template plugin catalogue and custom text input.
- 30 actual JVM checks passed; PSI syntax scan passed; Android build blocked by DNS. No APK.

# v0.12.0 — Ultimate Completion development candidate
- Indexed inline Source Maps; response-stage interception; bounded retained-size/dominator analysis.
- Private workspace save/autosave and explicit backup/restore.
- Multi-method system HTTP/3-capable transport; navigation motion intensity and haptic preference.
- Multiple persistent isolated plugin schedules with per-job hash approvals and reports.
- New pure JVM workspace and dominator tests. Android compilation is blocked before dependency resolution; no APK. See README for incomplete features.

# v0.11.0 — Ultimate Studio development candidate

See README.md for the implementation and verification matrix. Not a stable release.

# v0.6.0 — Code Studio Pro

- Interactive CPU flame chart, two-snapshot shallow heap comparison, basic Source Map v3 lookup.
- Local authenticated bridge for official Lighthouse, Tree-sitter, Prettier and Emmet; no embedded Chrome/Node, no AI.
- Native paginated editor, cursor completions, page minimap, fold preview, diagnostics, GitHub raw import and asset preview.
- 9 new JVM tests and 5 bridge checks; Android compilation and real external engines remain unverified. See README.

# v0.5.0 — Advanced DevTools

- Seven advanced CDP/Lighthouse panels with explicit actions and errors.
- IndexedDB pagination, metadata and JSON record CRUD. Service worker lifecycle controls.
- Fetch request-stage interception, debugger script and breakpoint management.
- CPU/trace/heap capture export with bounded disk writer. Official Lighthouse CLI helper and report import (engine external).
- 10 JVM capture smoke checks and 8 live Chromium runtime protocol checks passed. HTTP-dependent protocol checks and Android build not completed.
- No AI and no WebView. Existing Studio modules retained.

# v0.4.0 — DevTools Pro

- Added DevTools Pro, Code Studio, Network Pro, Plugin Studio and token vault.
- Extended HTTP tabs and added loopback JSON mock response.
- No AI features. See README for incomplete features and testing limits.

# v0.3.0 — Developer Studio

- Added seven Studio tool groups, floating navigation, Compact Mode and three request tabs.
- Added CSS queries/editing, SEO audit, JSON tree/diff, cURL/HAR/GraphQL, DNS/TLS, Rhino JS, WebSocket/raw CDP and bounded ZIP/loopback preview.
- Preserved native Compose interface, onboarding and themes.
- JVM smoke tests: 48/48; Android compilation/device tests pending.

# Changelog

## 0.2.0

- Reworked onboarding into a three-page swipeable Compose experience.
- Added animated official Material Shapes, a theme picker and persisted custom HEX accents.
- Added Material 3 Expressive request loading and cancellation UI.
- Improved button, panel and navigation motion.
- Pinned Material 3 to 1.4.0-alpha15 to address inaccessible Expressive API errors in 1.4.0 stable.
- Kept the existing network engine, DOM parser and local source editor unchanged.

Validation: HTTP smoke 19/19, palette input 12/12, Kotlin PSI syntax 8/8. Android compilation and on-device rendering pending.

## 0.23.0
- LSP signature help and document symbols; structured Postman URLs; HAR metadata fixes.
- Passive offline archive cap raised to 100; stricter asset query handling.
- Predictive back, extended bilingual labels, seven catalogued plugins and read-only Shizuku CPU/I/O diagnostics.
- See RELEASE-0.23.0.md for tested functionality, incomplete requirements and build instructions.

## 0.25.0 — five-area source update
- Embedded LSP workspace symbol search and pull diagnostics; editor navigation.
- Explicit isolated Postman response assertion subset; configurable binary attachment metadata.
- Connected Material segmented controls in network and system studio.
- Catalogue-based update discovery from a fresh index; verify the new pinned asset hash before review.
- Backup of catalogue associations, lazy image sources in passive archives, additional Shizuku counters and labels.

## 0.26.0 — five-area source update

Workspace LSP diagnostics, explicit Postman pre-request preview, reviewed plugin rollback, backup recovery, responsive image fallback, motion settings and diagnostic counters. See RELEASE-0.26.0.md for limitations and verified tests.
