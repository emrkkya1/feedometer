# Verification record

## 2026-12-19: domain foundation

- Command: `./gradlew :core:test`.
- Result: **87 tests passed**, zero failures/errors.
- Suites: rule engine (25), schedules (7), Reel origin state (18), structural detection (19), tracking/accounting (18).
- Environment: Linux, Temurin JDK 21.0.13, Gradle 8.11.1, Kotlin 2.1.20. Bytecode targets JVM 17.
- Initial build found mismatched Java/Kotlin target settings; both targets were aligned to 17 before the successful run.
- Tests include all minutes of a full-week overnight schedule, repeated/skipped DST hours, fractional-hour zones, clock jumps, stale/foreign nodes, unselected tabs, comments and DM-entry expiry.
- Detection trees are independently authored synthetic cases, **not device captures**. A green JVM build does not establish official-app compatibility.

## Android preview milestone

- Android app module, Compose UI, service host, overlays, Room, DataStore, exported schema and test APK are implemented after the owner approved the visual direction. Both debug and unsigned/minified release variants are build targets.
- A dedicated new `Feedometer_API35` AVD runs Android 15/API 35; existing AVD definitions were left untouched. SwiftShader initially crashed in host GLES rendering (confirmed by a GDB backtrace); the host GPU backend boots successfully. No system security settings or existing emulator installations were changed.
- Initial Android instrumentation run: seven tests passed, one explicitly gated QA seed test skipped. Covers all tabs/disclosure/editor, schedule serialization, unknown codec version rejection, database reopen, concurrent increments and absence of network/general-overlay/usage-access permissions.
- Initial live service smoke: complete block, Home navigation, Settings passthrough, opening-delay expiry and a sustained session limit were checked with the separate test-only target APK. Evidence is in `/tmp/opencode/feedometer-qa/`. Later reruns added Back, pause and focus checks.
- An overly exact text-node count in a UI test failed on a repeated run because Compose exposed the typed label in more than one semantics node. The assertion was changed to the unique installed-package row, not weakened to ignore missing results.
- Turkish translations were completed and lint API-level errors fixed; no baseline or ignore-errors setting was added.

## Still unverified / publication gates

- Candidate selectors remain experimental. Generic feed video, Follow buttons and elapsed feed depth do not establish granular Reel/suggestion identity.
- Initial preview had no real-app tests. Subsequent owner-consented Turkish physical-device tests are recorded in `DEVICE_TESTING.md`: real Home/Reels/Explore/Shorts classifications, a profile-layout fix, Instagram complete block/Home passthrough and settled Single-Reel progression. This is limited version-specific evidence, not comprehensive certification. DM, Stories, comments/keyboard, rotation, EN comparison, OEM battery measurements and Play policy approval remain unverified.
- No code/assets copied from reference apps; root distribution license still undecided. Runtime dependency notices are bundled; complete artifact-by-artifact copyright audit is a release gate.

## Continuation gates

1. Obtain consented current-device evidence and verify Instagram/YouTube selectors, especially shared Reels, comments and next-item behavior. Synthetic JVM fixtures do not establish that compatibility.
2. Implement the remaining granular surfaces against evidence. Other social integrations currently have whole-app rules only; see `CAPABILITIES.md`.
3. Review actual screens with the owner, settle strict-mode product choices, and complete publication/licensing/signing requirements. Do not call a successful compile production readiness.

## Preview validation results

The combined Gradle validation command builds the debug APK, minified unsigned release APK, runs JVM/Android tests and Android lint:

```sh
ANDROID_SERIAL=emulator-5554 ./gradlew :core:test :app:assembleDebug :app:assembleRelease :app:lintDebug :app:connectedDebugAndroidTest
```

- **93 JVM tests passed**, zero failures. Four additional pager-motion tests cover first-index baselines, animation delta deduplication, horizontal/entry-layout rejection and reset.
- **8 Android instrumentation tests passed**, zero failures/errors. One separate QA seed test intentionally skips without its explicit argument. The additional editor test selects a real installed target, saves through the UI, checks the stored independent rule, finds it in Rules and cleans up only its own record.
- **8 live accessibility scenarios passed** on the dedicated API 35 AVD: full app block; usable Back; overlay removal on Home; usable Android Settings; opening-delay expiry; sustained session limit; persisted same-boot pause; selected-app focus block.
- **Debug and minified release builds succeeded.** Release is unsigned and was not installed as a production-signed build. R8 compilation is not a substitute for signed-release runtime testing.
- **Lint: zero errors, 26 non-blocking warnings** in the reviewed run. Warnings include dependency update suggestions, kapt-to-KSP advice and resource/API annotations; no baseline or `abortOnError=false` was used.
- Release manifest inspection: no INTERNET, SYSTEM_ALERT_WINDOW, PACKAGE_USAGE_STATS or QUERY_ALL_PACKAGES; only the application-owned signature permission added by AndroidX. MainActivity is the only application activity. The accessibility service is protected by BIND_ACCESSIBILITY_SERVICE; the test fixture and seed entry point are absent.
- Runtime notices are included in both APK assets. Room schema `app/schemas/app.feedometer.data.FeedometerDatabase/1.json` is exported.
- Manual visual checks: Feedometer Today in light/dark mode, Turkish app locale, and Turkish at 130% system text size. Readable content remains scrollable; locale, font size and night mode were restored. These checks concern Feedometer's own UI, not Instagram/YouTube language compatibility. Screenshots are retained in `docs/screenshots/`.
- Source review additionally prevented covered-feature session clocks from resetting their own cap, excluded own-overlay accessibility feedback, used direct pager sources rather than descendant-list ancestors, and made rule-save retries use a stable draft ID with visible storage errors.

Reports: `core/build/reports/tests/test/`, `app/build/reports/androidTests/connected/`, `app/build/reports/lint-results-debug.html`. Local build log: `/tmp/opencode/feedometer-final-build.log`; live evidence and JSON results: `/tmp/opencode/feedometer-qa/`. These generated files can be reproduced using `docs/TESTING.md`.

## Partial-overlay milestone

- **112 JVM tests passed**, zero failures, including 11 pure geometry/planning cases and evidence-based classification/origin regressions added during the physical-device work.
- Debug assembly, release Kotlin compilation and debug lint succeeded. Lint reports zero errors and 30 non-blocking warnings in this run; no baseline/ignore-errors switch was added. The earlier eight instrumentation passes belong to the preview milestone and were not rerun on the owner's personal phone for this change.
- Physical-device tests verify exact native overlay frames, blocked Reels-button taps, covered-feed swipe interception, adjacent Explore passthrough, Stories-row preservation and removal after system Home. One-off in-memory color samples verified the button backing matches this device's actual gray navigation surface. No feed/message images are saved.
- Owner rejected the initial semi-transparent floating-card version; current installed build is fully opaque/card-free over the feed. See `design/PARTIAL_OVERLAYS.md` and `DEVICE_TESTING.md` for the revised direction and version-specific evidence.
- Full Android/theme/version matrix, rotation/multiwindow, per-app theme mismatch, accessibility touch exploration and live light-mode appearance still require verification. Underlying video/audio may continue under covers.
- Full minified unsigned release assembly subsequently passed (`:app:assembleRelease :core:test`, 1m18s). Log: `/tmp/opencode/feedometer-partial-release-build.log`. This confirms R8/package buildability, not signed-release runtime or distribution approval.

### Rounded-overlay refinement

Debug assembly, release Kotlin compilation, debug lint and all 112 core tests passed; full minified unsigned release assembly also passed. Logs: `/tmp/opencode/feedometer-rounded-overlays-build.log` and `/tmp/opencode/feedometer-rounded-overlays-release.log`. Updated debug APK installed on the authorized phone without clearing data. Settled native frames remain correct; gap/corner/Reels input checks retained Home, and adjacent Explore remained usable. No screenshots captured. Final visual approval of the larger meter, capsule backing, rounded feed bottom and 8 dp gap is pending owner review; see `DEVICE_TESTING.md`.

### Navigation response refinement

`:core:test :app:assembleDebug :app:compileReleaseKotlin :app:lintDebug` passed after changes; 112 core tests, zero failures. Log: `/tmp/opencode/feedometer-navigation-latency-build.log`. Android 26/27 guard added for API-28 window-change flags; no lint baseline bypass. Installed debug build passes settled Home/DM cover-state checks and Reels-target interception. Small physical timing samples suggest a modest Home-return improvement but do not establish faster removal or a universal speed-up; details/limitations in `DEVICE_TESTING.md`. No full minified release assembly or instrumentation suite rerun for this refinement.

### Full-block design refinement

Core tests, debug assembly, release Kotlin compilation and debug lint passed (`/tmp/opencode/feedometer-full-block-design-build.log`). Installed build uses a centered shared meter, charcoal surface, direct localized copy and distinct primary/secondary actions; no wordmark or slogans. Large-cover bounds now fill the safe app viewport with explicit inset positioning and no inferred header gap. Native device frame matches planned `[0,97,1080,2298]`; partial marker stacking is removed. Hardware Home cleanup verified. No fresh instrumentation run or full release packaging claimed; additional screen variants and visual approval remain pending.

### Ice-cyan/Syne identity

`:core:test :app:assembleDebug :app:compileReleaseKotlin :app:lintDebug :app:assembleRelease` passed (`/tmp/opencode/feedometer-cyan-syne-build.log`): 112 core tests with zero failures, debug lint zero errors (31 warnings), full minified unsigned release packaging successful. Locally bundled static Syne weight 800 and its OFL notice are present in the debug APK. Calculated contrast for key cyan/charcoal, ink/cyan and dark-cyan/light pairs ranges from 6.00:1 to 11.48:1. Phone checks confirm app launch and feed/full cover classification/geometry; no screenshots taken. Instrumentation, live light/large-font/rotation and final visual approval were not performed for this change. Branding now supersedes the earlier lavender/no-wordmark styling without changing enforcement logic.

Header-only follow-up: reduced wordmark to 22 sp and restored the original meter artwork as a 36 dp cyan vector at the left, without the former icon tile. Core tests, debug assembly, release Kotlin compilation and debug lint passed (`/tmp/opencode/feedometer-compact-brand-header-build.log`). Installed successfully and opened MainActivity on the authorized phone for owner visual review. Overlay typography/geometry and launcher asset are unchanged; no screenshots captured or full release assembly rerun for this follow-up.

### Lucide and installed app artwork

Core tests (112), debug assembly, release Kotlin compilation, debug lint (zero errors) and Android-test APK assembly passed (`/tmp/opencode/feedometer-lucide-app-icons-build.log`). Installed debug and test APKs without clearing data. Ran only `ArtworkTest`, not fixture/rule seeding tests: **3 instrumentation tests passed**, covering all 13 vector drawables and local app-icon loading/cache/fallback. Packaged Lucide license confirmed in APK. MainActivity opened after tests; Rules navigation selected for owner review. No screenshots, notification contents or conversations captured. See `design/ICONS.md` for sourcing, memory/IO behavior and coverage.

Full minified unsigned release assembly also passed (`/tmp/opencode/feedometer-lucide-app-icons-release.log`). This is build/package validation, not signed-release distribution approval.

## Grouped-rule overhaul

Approved scope/semantics and limitations are in `design/GROUPED_RULES.md`. `:core:test :app:assembleDebug :app:compileReleaseKotlin :app:lintDebug :app:assembleDebugAndroidTest` passed (`/tmp/opencode/feedometer-grouped-overhaul-build.log`); **117 core tests**, zero failures. Offline `python3 scripts/check-group-migration.py` passes column-schema and sample-data preservation checks against the exported Room v1/v2 schemas.

Full minified unsigned release assembly also passed (`/tmp/opencode/feedometer-grouped-overhaul-release.log`). Debug lint has zero errors and 52 nonblocking warnings; no ignore-errors/baseline workaround added.

Room migration, new group/switch-matrix UI tests and updated smoke tests compile, but have **not run on Android** for this overhaul. USB is disconnected. `Feedometer_API35` emulator crashes before boot with accelerated, software-GPU and acceleration-disabled configurations. No AVD data was wiped or host configuration changed. Attempted phone backup failed immediately because no USB device was present, before app stop/backup/install could execute. Owner phone remains on the prior build; do not label live migration, UI appearance or new session/DM behavior physically verified. A connected device and pre-upgrade backup are required before installing this version.

### Connected-phone validation (supersedes the pending-device status above)

Owner reconnected the Samsung phone. A private pre-upgrade archive of the app database and DataStore was saved to `/tmp/opencode/feedometer-overhaul-backup/pre-group-upgrade.tar` before installing. Actual v1 → v2 upgrade retained **all 3 original rules exactly**, including title/scope/mode/limit/schedule/enabled/pause fields, created 3 corresponding groups, and retained all **43 pre-upgrade usage buckets**. Final comparison after tests confirmed no temporary test group remained.

Fresh debug/core/release-Kotlin/test-APK build and isolated debug lint pass. An earlier combined build had stopped at a lint-analysis tool crash, with a subsequent offline script masking the shell status; that earlier combined command must not be used as independent proof of test-APK completion. Fresh logs: `/tmp/opencode/feedometer-overhaul-device-build.log`, `/tmp/opencode/feedometer-overhaul-test-build.log`, `/tmp/opencode/feedometer-overhaul-device-lint.log`. Full minified release packaging remains passed as previously recorded.

**17 Android tests passed** in explicit selections: GroupedMigrationTest (1), LimitSettingsUiTest (3), OverhaulUiTest (2), UiSmokeTest (3), StorageTest (5), ArtworkTest (3). These exercise migration/transactions, draft switch precedence/DM count configuration, three-tab/nested-screen navigation, persistent group creation/deletion and artwork/storage regressions. Initial selector ambiguities (nested Close buttons and search text also matching its result row) were corrected in tests; latest logs pass: `/tmp/opencode/feedometer-overhaul-device-tests.log` (6) and `/tmp/opencode/feedometer-overhaul-regression-tests.log` (11).

The app/test restart disabled Android accessibility; the owner manually re-enabled it when asked. Final setting check is enabled. Physical structural checks then passed for migrated Home-feed blocking, Reels-button interception, DM-inbox passthrough and origin-blocked full cover. No conversation opened or screenshot taken. Returned to Ana Sayfa. Owner appearance review, live new-count-mode/DM-exemption transitions, large-font/rotation and broader device/theme checks remain separate from these passing tests.

## Custom controls library

Reusable `ui/components` library and existing-screen adoption implemented per `design/CUSTOM_CONTROLS.md`. Core tests (117) plus new app JVM popup-position tests (4) pass. Debug assembly, release Kotlin and Android-test APK compilation pass; log `/tmp/opencode/feedometer-custom-controls-build.log`.

**18 Android tests pass** in `/tmp/opencode/feedometer-custom-controls-device-final.log`: ComponentLibraryTest (10), OverhaulUiTest (2), LimitSettingsUiTest (3), UiSmokeTest (3). Tests cover native popover dismissal/focus/keyboard, custom fields/toggle/checkbox states, large-font RTL and the actual grouped-rule flow. Initial locked-screen, pre-focus key-injection and direct-owner outside-tap test failures are not passing results; the final native-input-aware tests supersede them.

Installed debug build on Samsung without schema/rule changes. Private pre-install backup retained. Final comparison confirms all saved groups/clauses unchanged and old usage retained; final accessibility setting is enabled. Owner visual review and broader TalkBack/OEM/font/window matrix remain pending. Component API docs and non-persisted gallery are under `app/src/main/kotlin/app/feedometer/ui/components/`.

Final isolated debug lint has zero errors and full minified unsigned release assembly passes (`/tmp/opencode/feedometer-custom-controls-final-build.log`). Total JVM test count for this milestone is 121 (117 core + 4 app positioning tests), with zero failures. Native overlay runtime was not changed by this task.

## Public release 0.0.1 preparation

Single-source version 0.0.1/code 1 validated with `:app:verifyVersioning`. Core/app JVM tests still pass (117 + 4); debug and release lint both have zero errors. Migration SQL validation passes. Release detector tests cover whole-push version changes, first publication, retries, invalid/decreasing versions and existing tags; packaging tests cover metadata, debuggable state, filenames and basename-only checksums. Workflow passes actionlint 1.7.7.

Local minified production release assembly passed using a new dedicated Feedometer key stored outside the checkout. `apksigner verify` passes (v2 signature; RSA 4096); `aapt` packaging checks confirm `app.feedometer`, versionName 0.0.1, versionCode 1 and non-debuggable release. Signing secrets configured for the public repository without logging values. No production APK was installed on the phone; its existing debug installation/data were not touched by this release task.

Staged publication excludes crash dumps, databases, backups, signing material, APKs and build caches. The four historical documentation screenshots were reviewed: they contain synthetic test-target UI, not personal screens; they are historical evidence, not current-brand screenshots. The runtime dependency graph was reviewed against bundled notices (AndroidX/Compose/Room/DataStore, Kotlin/coroutines, Okio, Guava ListenableFuture, JetBrains annotations and JSpecify). Original code is MIT; font/icon license notices are retained. Hosted Actions/public asset verification is recorded separately after the first push.

## 0.0.2

See `RELEASE_0_0_2.md` for behavior, evidence and explicit remaining limits. **137 JVM tests, 15 Python tests, 22 Android UI/migration tests and two live YouTube/Chrome layout probes pass.** Both lint variants and the minified production-signed build pass. No schema change. A separate QA application ID protected the existing production installation during instrumentation; temporary QA packages were removed. The final same-key 0.0.2 production APK was installed with `-r` over 0.0.1 and opened; production accessibility remains enabled. Full live enforcement/overlay-flicker and future updater installation evidence is not implied by these results.
