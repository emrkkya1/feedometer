# Feedometer 0.0.3

## Scope and decisions

Owner requested Instagram Explore blocking with search retained, a YouTube-specific gray navigation cover, configurable AppBlock-inspired strict mode, and leaving blocked viewers/apps instead of a full-screen restriction overlay. The owner selected Back for feature blocks with a bounded Home fallback, Home for whole-app blocks, and configurable local strict mode with explicit delayed emergency recovery.

AppBlock’s public Android guide was reviewed for product behavior, not copied code: https://appblock.app/how-to-use-strict-mode-2 . Its documented methods include PIN, charger, timer, cooldown, follow schedules, combinations and approval. Feedometer implements local duration/method combinations and independent in-app locks; trusted-contact approval, device Settings/recents/split-screen blocking, device-admin policies and uninstall prevention are not included or advertised.

## Strict mode

- Duration: timed (1–10080 minutes), until explicitly unlocked, or currently active rule schedules. Activation is explicit and confirmed; it requires connected accessibility protection in the production UI. Until-unlocked is persistent, not irreversible.
- Unlock condition: automatic at the end of a timed/schedule duration, cooldown (1–1440 minutes), PIN (4–12 digits), or connected charger. For timed/schedule combinations, both duration and the selected condition must be satisfied. Scheduled activation requires an active, enabled, unpaused scheduled rule; unscheduled rules do not prolong the commitment. Calendar schedules still follow local device time and are not tamper-proof against clock/zone changes.
- Independently choose locks on rule creation/editing/deletion; rule toggles/pauses; starting/replacing/ending focus; and history clearing (which would reset usage allowances). Disabling an option deliberately allows that class of change; it can weaken the commitment. Existing rules remain package-based after reinstall of a target app, without an anti-uninstall promise.
- A shared serialized mutation gate rechecks persisted strict state before every protected production action. UI affordances are disabled as well. Opening an old draft cannot bypass save-time validation. Changes to strict configuration itself require the current commitment to be unlocked.
- Timers use elapsed-time anchors and saved remaining time, not wall deadlines. App/service refresh checkpoints every 30 seconds. On reboot, the last saved remainder resumes, so downtime is not credited and the lock can last longer. Wall-clock changes do not shorten timed/cooldown/recovery waits. No background scheduling accuracy guarantee is implied when the app/service is not running.
- PINs are salted PBKDF2-HMAC-SHA256 hashes, not plaintext. Five failed attempts impose a 30-second retry wait. The PIN draft is not saved in Activity state. This is app-level friction, not protection against a rooted owner or app-data deletion.
- Emergency recovery is always exposed: request it, wait 60 seconds, explicitly confirm. Repeated requests do not restart/skip the wait, and reboot resumes its last checkpoint. It removes only strict state, not rules/history/security settings. Recovery does not depend on successfully loading the rules database. Corrupt strict state falls back to a recoverable in-app lock rather than silently allowing edits.
- Android Settings, dialer, launcher, permission management and accessibility revocation remain outside this lock. Strict mode is not automatically activated during deployment or production-device testing.

## Explore, navigation and exits

Explore covers require corroborated navigation, a measured search header and a recognized grid. Search input focus, recent-search/results markers take priority over cached Explore nodes. Missing/unsupported geometry fails open for this partial-only restriction, never into a full-screen cover or automatic exit. The simple editor stores an EXPLORE feature row under the existing allowance gate; SEARCH is not added.

YouTube button covers use a separate gray palette rather than Instagram charcoal (initial candidates: light #F2F2F2, dark #212121). Exact current-device shade matching still needs verification, and an app-specific theme differing from the device theme remains a potential mismatch. No runtime screenshot sampling is added to the production app. An explicitly invoked QA probe can sample only a measured navigation background strip, export one RGB value and discard the in-memory bitmap without saving a screenshot.

Full feature blocks send Back, then at most one Home fallback after 800 ms if the same blocked destination remains. Whole-app blocks send Home with at most one retry. Allowed/confirmed changed destinations reset the controller. No delayed unverified action or unbounded global-action loop is scheduled. This leaves the UI; it does **not** force-stop a process, clear a task, guarantee audio stops or require root/device-owner privileges. Failed navigation is surfaced in service health. Opening delays retain their wait surface; partial feed/Explore/button covers retain measured overlays. Website blocks use Back to preserve the rest of the browser.

## Verification

Latest-source local checks pass **151 JVM tests** (144 core + 7 app) and **15 Python release-helper tests**, including new Explore/search geometry, duration/combined-unlock semantics, elapsed-clock/reboot recovery and bounded Back/Home action tests. QA app/test APK compilation, debug/release lint (zero errors) and the minified production-signed build pass. `apksigner` verifies the original production signer; packaging checks confirm `app.feedometer`, 0.0.3/code 3 and non-debuggable. Logs: `/tmp/opencode/feedometer-003-final-build.log`; local artifact: `dist/release/feedometer-v0.0.3.apk` plus checksum. Android instrumentation and live checks remain pending; no instrumented test pass is claimed.

### Completed authorized phone verification

After reconnection, **26 Android QA tests pass**, including strict activation confirmation, PIN verification, independent mutation guards, recovery wait, component/editor regressions and migration. Two additional native exit tests pass against a disposable fixture Activity. Initial native tests read the old foreground before navigation completed; passing tests wait for the destination-window event. This verifies native execution, not every real-viewer entry route.

The initial live Explore probe correctly failed open. Current Instagram uses a generic recycler corroborated by its Explore action bar and multiple measured grid-card children. This narrowly scoped pattern was added with regression coverage. Final live Explore and focused-search probes pass: the grid is coverable, and tapping search produces SEARCH with no Explore cover. No query, personal conversation or account interaction was entered. The navigation-only color probe twice yielded **#363636**, now used for the dark Shorts cover; no screenshot was saved. Light #F2F2F2 and app-specific themes differing from system theme remain unverified. This supersedes the candidate-palette paragraph above.

Final latest-source **152 JVM tests** (145 core + 7 app), both lint variants (zero errors), version verification and signed minified build pass. Original signer and 0.0.3/code 3 metadata verified. Installed with `adb install -r`, without production uninstall/clear; MainActivity opened and accessibility remains enabled. Production strict mode was not activated. No private production-database export/comparison was possible; no byte-for-byte audit is claimed. Temporary QA packages are removed after checks.

Logs: `/tmp/opencode/feedometer-003-production-final.log`, `feedometer-003-device-tests.log`, `feedometer-003-native-final.log`, `feedometer-003-explore-final.log`, `feedometer-003-search-final.log`, `feedometer-003-youtube-color-final.log`.

Remaining: broader layouts/themes, real-viewer Back fallback across entry routes, sustained transitions, physical-reboot recovery matrix and future updater/Play Protect acceptance. Public CI/publication is verified separately.

Use only `-PisolatedDeviceTests=true` for strict storage tests: `StrictStoreTest` asserts the QA application ID before creating a temporary commitment. Production is never activated by tests. `Release003PublicProbeTest` methods must be selected individually with the owner-visible Explore/search/YouTube navigation screen ready. Its optional color probe samples the neighboring unblocked navigation strip, exports one RGB value and discards the screenshot bitmap; no screenshot/page text is saved. Synthetic tests are not evidence of those live layouts.
