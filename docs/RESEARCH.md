# Feedometer reference research

Research date: 2026-12-19. References live in `../feedometer-references/`, outside this source tree. This is a source review, not a claim that the integrations have been verified on a current device. No device was attached during the initial review.

## Method and provenance

Inspected implementation files, Android manifests/accessibility configurations, representative tests, and the latest three GitHub releases and eight open issues/PRs where available. Shallow clones pin the reviewed source; release and issue metadata is retained in sibling `<repository>.github.json` files. Issue samples are not an exhaustive issue audit, and open PRs are not assumed merged. Commit dates are not release dates.

No reference implementation, test fixture, font, icon, or artwork is vendored into Feedometer. Resource identifiers mentioned below describe third-party application interfaces. Implementation is independent. Feedometer's distribution license remains the owner's decision; no GPL dependency or source reuse is authorized by this review. Repositories without an explicit license are research-only, not public-domain code.

## Primary references

### 1. Curbox — `curbox-app/curbox-android`

- Snapshot: `dac942d`, default branch `kt-rewrite`. License: GPL-3.0; do not copy implementation.
- Source: `app/src/main/java/neth/iecal/curbox/services/AppBlockerService.kt`, `services/BaseBlockingService.kt`, `blockers/AppBlocker.kt`, `blockers/ReelBlocker.kt`, `hardcoded/ReelAppConfig.kt`, `trackers/AppUsageTracker.kt`, `trackers/ReelUsageTracker.kt`, `trackers/ReelsCountTracker.kt`.
- Architecture: service hosts small blockers/trackers. Cheap app decisions are separate from a conflated background accessibility tree worker. Settings and Room cross process boundaries, so settings use a multiprocess singleton and database invalidation. Feedometer need not inherit this complexity: use one process initially.
- App usage uses system usage events when authorized and accessibility-based monotonic foreground timing otherwise. Events settle before import; screen-off triggers a later final read. Gap records distinguish missing data from zero usage. Adopt explicit coverage reporting, not fabricated continuity.
- Reel time/count checks are independent, schedule-aware, and reset daily subscriptions at midnight. Home-feed entry has a first-item grace period. DM allowance is input to the blocker; it must not become a blanket app-level exemption.
- UI Hider: `blockers/uihider/UiHiderOverlayManager.kt`, `ScriptStore.kt`, `script/Budget.kt`, `hardcoded/UiHiderSamples.kt`. Bounded scripts inspect nodes and draw keyed regions. Following-only sample covers the feed while preserving header/stories/navigation; its picked-label check is explicitly English-only. Avoid shipping a scripting runtime in the initial product; deterministic, versioned adapters are safer.
- Scheduling: `utils/AppScheduleUtils.kt` expands overnight intervals across days and merges weekly ranges. Strict behavior is achieved through delayed weakening of settings and a separate device-owner Commitment Lock app; standard accessibility alone is not uninstall-proof.
- Tests: `utils/AppScheduleUtilsTest.kt`, restriction-comparator tests, usage timeline tests, instrumentation blocker-session tests. Good coverage of settings strength and persistence; real-app selectors still require device checks.
- Release sample: tag `8` (2026-12-12), `7`, `6`. Open reports include #559 teardown/lateinit crash, #555 wrong screen time, #554 short-video blocker problems. Service cleanup and accounting are production risks even in mature implementations.
- Recommendation: independent event-worker separation, per-scope budgets, lifecycle containment, schedule boundary tests. No multiprocess host, scripting language, or device-owner companion until justified.

### 2. AwayDoomscrollin' — `ResolveCommunity/AwayDoomscrollin`

- Snapshot: `51fdd27`; GPL-3.0. Research only.
- Source: `app/src/main/java/com/resolvecommunity/awaydoomscrollin/AntiScrollService.kt`, `InstagramBalancedReelIngress.kt`, `InstagramReelsSession.kt`, `InstagramReelsPagerMotion.kt`, `InstagramReelsIdentity.kt`, `InstagramFeedOverlayController.kt`, `InstagramEventScanPolicy.kt`.
- Balanced mode separates deliberate single-Reel ingress from the algorithmic feed; Strict rejects viewers. Ingress considers actual taps, selected origin tab, viewer window, navigation affordances, and bounded stale-event allowances. A Back arrow alone is explicitly insufficient proof of DM origin.
- Session exit remains latched until a verified safe destination. Missing trees do not reset it. Pager movement uses changes across observations, not the `fromIndex..toIndex` visible range as a swipe. Safe comments/details sheets must not count as Reel navigation.
- Window identity prevents nested viewers from inheriting an allowed session. Fold/rotation needs a controlled rebind rather than unconditional reset. DMs can host a viewer in the original window with the Direct tab still visible, so presence of the tab bar is not by itself proof of Reels-tab origin.
- Partial feed overlays preserve navigation; scan policy and keyboard-specific readers address the cost and fragility of tree IPC. Turkish `Geri` was previously used for Back; newer geometry/ID logic removes that language dependency.
- Release sample: v1.5.1 (2026-12-03), v1.5.0, v1.4.1. Open #12 concerns keeping navigation detection off the overlay UI thread; #18 concerns Private Space package visibility; #17 requests friends' home posts.
- Recommendation: explicit origin evidence, single-use ingress, blocked-session latch, source-specific pager signals, comments-sheet continuity. Do not claim a stable media identity is always accessible.

### 3. Scrolless — `DuarteBarbosaDev/Scrolless`

- Snapshot: `f04999a`; root GPL-3.0 and GPL headers in core/app; font assets have separate OFL/Apache notices. Do not infer that an asset notice licenses the application permissively.
- Source: `app/src/main/java/com/scrolless/app/accessibility/ScrollessBlockAccessibilityService.kt`, `ContentSession.kt`, `core/data/.../repository/SessionTrackerImpl.kt`, `SessionSegmentStoreImpl.kt`, `core/domain/.../model/IntervalUsage.kt`, `core/blocking/time/TimeProvider.kt`, `app/.../ui/overlay/TimerOverlayManager.kt`, `WindowAttachedContentOverlay.kt`.
- `ContentSession` commits viewing once, distinguishes covered from finished, and continues compatible content across layout changes. Persisted session segments support history. Daily sessions split at midnight; short gaps can merge into one visit.
- Interval allowance is distinct from a fixed wall-clock hour: it starts with viewing, remains idle after expiry, and splits continuous viewing at the interval boundary. Feedometer must label fixed-hour versus rolling/anchored intervals accurately rather than silently treating them as equivalent.
- Android 14+ window-attached covers use `SurfaceControlViewHost` and accessibility overlay attachment to follow app animations. Cleanup releases both host and surface package. A fallback is needed on older Android versions.
- Accessibility configuration requests view IDs and interactive windows with a 250 ms timeout. Pure tests include `ContentSessionTest`, `InstagramStoriesTest`, `SessionTrackerTest`, `IntervalUsageTest`, and analytics windows.
- Release sample: v1.8.0 (2026-10-13), v1.7.0, v1.6.0. Open #232 reports inability to comment; PR #239 addresses keyboard dismissal in shared-Reel comments, #237 long-press 2x playback false exits, #236 linked-Short timeout exits. These changes are not assumed released.
- Recommendation: once-only session accounting, precise interval semantics, comments/keyboard/long-press regressions, and a separate overlay lifecycle. Do not count time behind an opaque content cover as feature viewing.

### 4. Free Social — `K3vinb5/free-social`

- Snapshot `066d989`, default branch `master`; MIT. Clone completed after transport stalls.
- Release sample: v0.4.2 (2026-11-08), two 2026-11-09 nightlies. The sampled open issue endpoint was empty, not evidence of reliability.
- Source: `app/src/main/java/dev/k3vinb5/freesocial/filter/RuleMatcher.kt`, `RuleGate.kt`, `NodeTreeReader.kt`, `FilterService.kt`, `app/src/main/assets/rules.json`; tests `LocaleProofRulesTest.kt`, `RuleMatcherTest.kt`, `DirectEngagementPolicyTest.kt`, `YouTubeShelfLocaleTest.kt`, `ServiceFlagsTest.kt`.
- Catalog separates structural proof (IDs/classes/selection) from localized text hints; text changes cannot create or destroy an otherwise proven match. Important caveat: generic class-only proof is not sufficiently distinctive for a feed shelf, and multiple structural criteria can match different nodes. Feedometer must require scoped ancestry where semantics depend on a single card.
- Contrary to the requested reference premise, the latest catalog **retires passive feed Reel and YouTube shelf auto-scrolling**, disabled since 2026-11-05 because it ruined navigation and caused bounce loops. `video_container` distinguishes video from photos, not necessarily Reel from ordinary video. Do not describe this current implementation as reliable granular home-Reel removal.
- DM carve-outs use conversation composer `row_thread_composer_edittext` and shared-viewer `reply_bar_edittext`/class, with negative controls for a normal viewer. Those are structural exceptions, not proof that next-Reel navigation is prevented; Feedometer still needs its own origin/session machine.
- Rules cite captured target versions (Instagram 454.0.0.54.77, YouTube 21.43.523), including EN/PT observations. Tests remove localized labels and require unchanged structural decisions. No TR evidence was established. Guided capture, health diagnostics and version/staleness models support selector maintenance.
- Recommendation: independently implement proof/hint separation, per-version evidence and negative controls. Do not adopt retired feed auto-scroll, overly broad class matches or blanket SKIP precedence that could cancel a whole-app rule.

### 5. DisableDistractions — `fischman/DisableDistractions`

- Snapshot: `4894d37` (2024-04-22); MIT.
- Source: `app/src/main/java/org/fischman/disabledistractions/DisableDistractions.kt`; inspected `instagramViewsToHide`, `onInstagramEvent`, `profileTabTop`, and `showObscuringOverlay`.
- Detects follow buttons, end-of-feed demarcator, suggested-user carousel, suggested reels and sponsored labels; finds the uppermost signal and covers down to bottom navigation with `TYPE_ACCESSIBILITY_OVERLAY`, non-focusable.
- Useful idea: restrict only the recommendation region, retaining app navigation. Limitations: cached nav geometry, fixed 400 px top strip, English `Follow`/`Suggested for you`/`Sponsored`, and older selectors. A Follow button alone is not universal proof of a suggested post. A section marker is stronger than inferring friend relationships.
- Release sample v0.9 (2024-01-02), v0.8, v0.7. Open #8 requests Reel scroll suppression. No source tests found.
- Recommendation: independently build measured partial regions, never hardcoded pixel geometry or blind friend-post inference.

### 6. NoScroll — `lszefner/NoScroll`

- Snapshot: `ac2094e`; no explicit repository license detected. No reuse.
- Source: `android/app/src/main/java/com/noscroll/guard/InstagramGuardService.kt`, `InstagramGuardState.kt`.
- Allows first viewer entry, then detects substantial vertical motion using touch/scroll state, pixel threshold and entry grace; runs Back then Home. Viewer detection combines clips IDs, generic player classes and large visible video geometry.
- Limitations: time mixes wall clock and uptime, thresholds are device-dependent, generic player matches can be overbroad, and Home breaks return-to-conversation behavior. No DM-specific verified ingress or captured fixture tests. No releases in sampled API.
- Recommendation: first-item behavior should be an explicit state machine. Do not adopt Back+Home, broad video class inference or an unverified origin exemption.

### 7. BlockReels — `mtpiz/BlockReels`

- Snapshot: `9122994`, unusual default branch `claude/appblock-android-research-drd2wr`; no explicit license detected. No source/fixture reuse.
- Source: `app/src/main/kotlin/app/blockreels/detect/InstagramDetector.kt`, `YouTubeDetector.kt`, `SurfaceDetector.kt`, `service/NodeScanner` (within service sources), `overlay/BlockOverlay.kt`; tests `InstagramDetectorTest.kt`, `YouTubeDetectorTest.kt`, `FixtureTest` and capture resources.
- Crucial real-capture finding: `reel_viewer_root/header/title` indicate Stories; `clips_viewer_view_pager` and `clips_video_container` indicate Reels. A Reels pager parked at zero-width/offscreen coordinates persists behind Stories. Selected `search_tab` means Explore, not a nonexistent `explore_tab`.
- Allow-surface ordering prevents inherited feed signals blocking Stories. The source explicitly labels some DM IDs as unconfirmed; do not promote all constants to verified evidence.
- New home-feed depth policy preserves entry/navigation but is a heuristic, not proof of followed-account posts. Tests replay captures and cover the naming/visibility trap.
- Manifest uses accessibility overlays without `SYSTEM_ALERT_WINDOW`, reducing special permissions. Release `dev` (2026-08-08); no sampled open issues.
- Recommendation: independently authored visibility/capture regressions and source-confidence annotations. Never advertise feed depth as Following-only.

### 8. Nudge — `astraedus/nudge`

- Snapshot: `4aa2557`; GPL-3.0, research only.
- Source: `app/src/main/java/com/astraedus/nudge/domain/engine/BlockEngine.kt`, `RuleEvaluator.kt`, `ScheduleEvaluator.kt`, `domain/interaction/InteractionCounter.kt`, `domain/usage/SurfaceTimeClock.kt`, `service/NudgeAccessibilityService.kt`, `data/repository/RuleSnapshot.kt`, DI bindings.
- Separates immutable observations, rule coverage, schedule resolution, scoped usage, decisions, and Android effects. Whole-app and feature budgets are deliberately different scopes. Pure domain functions and constructor clock injection keep tests deterministic; Hilt supplies runtime dependencies.
- Counter design rejects event-rate-as-usage. Repeated unchanged indices and zero-delta content changes are not watched items; comments and horizontal carousels are not feed progression. Source identity and replayed captures make regressions explainable.
- Extensive unit/fixture/contract/UI tests. `InstagramSurfacesFixtureTest` includes a scrolled feed with the logo absent and a counterfactual removing the true anchor. This guards against tests passing for the wrong reason.
- Privacy: backups explicitly disabled; no INTERNET permission does not stop Android Auto Backup. QA mutation receivers are restricted to source sets/privileged permissions. Do not ship debug tree capture or reset interfaces in release.
- Releases: v1.36.0 (2026-12-18), v1.35.1; moving `main-latest` is not a stable release. Open #18 tab-selection non-detection and #116 enabled-but-unbound service on Samsung demonstrate why enabled and connected are distinct health states.
- Recommendation: pure Kotlin domain module, immutable snapshots, per-scope accounting, replay tests, observable service connection. Use a small manual composition root before adopting Hilt.

### 9. Mindful — `akaMrNagar/Mindful`

- Snapshot: `b6eb68d`; GPL-2.0. Flutter presentation with Kotlin platform services, not a native Compose template.
- Source: `android/app/src/main/java/com/mindful/android/helpers/usages/ScreenUsageHelper.kt`, `AppsUsageHelper.kt`, `services/tracking/RestrictionManager.kt`, `LaunchTrackingManager.kt`, `MindfulTrackerService.kt`, `services/timer/FocusSessionService.kt`, models `RestrictionGroup.kt`, `FocusSession.kt`, plus Dart `lib/ui/screens/focus`, `restriction_groups`, home/bedtime.
- Analytics reconstruct usage events and join launchable packages. Restriction state combines app/group timers, focused packages, bedtime and launch counts, with nearest future reevaluation. Do not cache a verdict indefinitely across time boundaries.
- UI offers filtering, grouped restrictions, timeline and weekly usage. Network/data usage and VPN features are outside Feedometer's core needs; omit those permissions.
- Release v1.3.5+145 (2025-08-16), v1.3.4+144, v1.3.3+143. Open #343 reports banking-app incompatibility with accessibility, #342 Snapchat detection, #349 easy disable/edit bypass. No matching source unit tests found in this snapshot's initial scan.
- Recommendation: independent event-based analytics, app grouping and boundary-driven focus enforcement. Clearly disclose OS-level disable/uninstall limits.

## Additional references

### 10. stopreels — `JaimePolop/stopreels`

- Snapshot `54b47f5`; actual LICENSE is Apache-2.0 despite GitHub's `NOASSERTION` metadata.
- Source `app/src/main/java/com/stopreels/domain/ReelDetection.kt`, `service/StopReelsAccessibilityService.kt`; tests `ReelDetectionTest.kt`, `ScreenRectTest.kt`, instrumentation `UiSmokeTest.kt`.
- Pure tree snapshots, explicit target rectangles, private-context exclusions and geometry-stable overlay keys are useful. Large token vocabularies include `reel_viewer` and English/Spanish labels, so Stories false positives and Turkish coverage require careful independent tests. A generic video is intentionally insufficient Reel evidence.
- No sampled releases or open issues. Recommendation: target geometry and negative-context tests, not broad substring vocabularies.

### 11. Blockfy — `buenotty/Blockfy`

- Snapshot `99eeb6e`; MIT, includes Ronjar and Samuel Bueno attribution.
- Source `app/src/main/java/com/buenotty/blockfy/feature_monitor/BlockPolicy.kt`, accessibility `InstagramSectionDetector.kt`, `InstagramSignals.kt`, `ServiceHealth.kt`; tests `BlockPolicyTest`, `SessionAndOpensTest`, `UsageMeterTest`, `InstagramSectionsTest`.
- Independent whole-app and short-form rules, session/open caps and overnight schedules. Detects selected tabs and visible IDs, with English/Portuguese label fallback. Deep scans are bounded; unknown surfaces stay allowed. Stories map into the feed section here, unsuitable for Feedometer's independently configurable Stories rule.
- Latest sampled release v1.9.0 (2026-09-16); current branch is newer. Open #2 discusses dropping usage access/window reads; product permission choices must be checked against actual runtime requirements.
- Recommendation: independently implement scope coexistence and overnight-day attribution; do not conflate Stories with home feed.

### 12. Blokky — `Ronjar/Blokky`

- Snapshot `1ce4e8e`; MIT. Source `app/src/main/java/com/robingebert/blokky/feature_accessibility/ReelsBlockAccessibilityService.kt` and datastore/preferences packages.
- Small scheduled service uses Instagram clips refresh IDs, YouTube Reel-root IDs and tab clicks/Back/Home, with a debounce and coroutine settings collection. Fragile child-index YouTube navigation and first-match lookup without geometry are unsuitable for reliable official-app integration.
- Releases v1.2.0 (2025-05-11), v1.1.0, v1.0.2; sampled issue list empty. Two template test sources, no substantive detector regression suite in initial scan.
- Recommendation: useful minimal lifecycle reference, not an enforcement architecture to inherit.

### 13. reels-blocker — `tangjuyo/reels-blocker`

- Snapshot `886233a`; no explicit license detected. Source `core/src/main/kotlin/dev/reelsblocker/core/ReelsDetector.kt`, `Detection.kt`, `app/.../ReelsBlockerService.kt`.
- Pure snapshot detector bounds node count and depth, propagates selected ancestors/descendants, and fails open on ambiguity. DM navigation resolves clickable ancestry instead of fixed coordinates. Test fixtures enumerate unselected tabs, selected child tabs, DM/profile/feed/Explore viewers. Synthetic fixtures alone are not current-device proof.
- No sampled releases/issues. Recommendation: bounded traversal, selected-path tests and no-op ambiguity behavior; no code/fixture reuse.

### 14. Shorts-Blocker — `atick-faisal/Shorts-Blocker`

- Snapshot `9a07b81`; Apache-2.0. Source `app/src/main/kotlin/dev/atick/shorts/services/ShortFormContentBlockerService.kt`, `detectors/YouTubeShortsDetector.kt`, `InstagramReelsDetector.kt`.
- Small detector interface and breadth-first traversal capped at 120 nodes. YouTube uses `reel_progress_bar`; comments describe visibility but the inspected loop does not check `isVisibleToUser`, so comments are not proof of runtime behavior. It intentionally excludes home Shorts shelves; historical documented testing is YouTube 18.x–19.x.
- Release v1.0.11 (2026-07-30), v1.0.9, v1.0.7. Open #74 device-dependent missing Shorts, #75 inline Shorts, #86 Instagram failure. No substantive source tests in initial scan.
- Recommendation: adapter interface, but require visible geometry, current captures, separate shelf and player controls.

### 15. Halt — `FlemingJohn/Halt`

- Snapshot `fab7074`; no explicit license detected. Source `app/src/main/java/com/halt/ScreenDetector.kt`, `HaltAccessibilityService.kt`.
- English-label predicates (`Search`, `Explore`, `sent you`, `Your Story`, `Remix`) and browser URL strings. Useful examples of negative-context checks; unreliable language dependence and spoofable text-only DM origin. No source tests or sampled releases/issues.
- Recommendation: do not use text-only origin inference or a generic header to classify restricted content.

## Alternative approaches: not official-app accessibility capabilities

### 16. Feurstagram — `jean-voila/Feurstagram`

- Snapshot `c32a4a8`; GPL-3.0. Source `patches/.../network/FeedItemFilterPatch.kt`, `LimitFeedToFollowingPatch.kt`, `extensions/extension/.../LimitFeed.java`, `ResponseFilter.java`, `JsonContentFilter.java`, `tests/test_response_filter.py`.
- Patches operate inside Instagram: protocol/model filtering sees item types such as suggested units that accessibility may not expose. Following rewrites the feed request's pagination-source header. Those fields and interception points are unavailable to an ordinary separate Android app.
- Fingerprints depend on parser tokens and obfuscated method shapes, with explicit changes across Instagram 444–458. Useful distinction between feed units, ordinary media and recommendations, not an algorithm Feedometer can run through accessibility.
- Release v458-0-0-58-163 (2026-12-11), previous v457 builds. Open #234/#233 CPU/battery drain, #231 Reel comments, #228 account suspension. No patched-APK requirement, bytecode modification, traffic interception, or account access belongs in Feedometer.
- Recommendation: conceptual taxonomy only. Do not promise equivalent exact feed removal on official Instagram.

### 17. southstar21-patches — `southstar21dev/southstar21-patches`

- Snapshot `b5de90d`; GPL-3.0 and additional license directory. Source `patches/src/main/kotlin/app/southstar21/patches/instagram/layout/reels/DisableReelsPatch.kt`, `extensions/instagram/src/main/java/app/southstar21/extension/instagram/reels/DisableReelsPatch.java`.
- In-process hooks remove feed items by enum/model type, remove entire Explore sections to preserve layout, and control the internal vertical pager. This can separate a selected Reel from scrolling in a way Android accessibility cannot guarantee. Bounded reflective graph traversal is specific to being inside the target process.
- Sample dev releases v1.8.0-dev.8/.9/.10 (2026-12-18). Open #128 reports Reels still in feed even with in-process hooks; #134 comments glass problems and crash reports #129–132 reinforce version fragility.
- Recommendation: taxonomy and explicit separate entry/player/scroll controls only. Never integrate the patcher or assume its private model fields are accessible externally.

## Engineering conclusions

1. **Separate facts and policy.** Capture bounded, ephemeral, visible structural snapshots; classify with application adapters; evaluate independent rules; execute effects with lifecycle guards. Unknown feature detection must not override whole-app rules.
2. **DM-only is a state machine, not a boolean.** Require a recent conversation-scoped shared-Reel tap, bind admission to viewer/window/session, preserve comments, reject a Reels-tab click, and latch denied movement until verified exit. Reset stale admission on app switches and restart. Missing trees never mint a fresh allowance.
3. **Accessibility cannot guarantee media identity or preempt every swipe.** A recommendation may briefly render before a scroll event is delivered. Without a stable exposed identity, do not claim repeated watching is proven to be the exact same media. Label compatibility honestly and test the installed target version.
4. **Following-only strategy:** prefer a positively identified native Following surface where available. Otherwise cover an explicitly identified suggested-content region or section while preserving header/DM/navigation. If evidence is missing, report unsupported/unknown rather than silently cover all posts or pretend feed depth identifies recommendations. Automated Following navigation needs real EN/TR captures and loop guards before activation.
5. **Partial overlay correctness:** measured bounds clipped to the current app window; non-focusable; no system-bar capture; remove on foreground loss, service interruption, screen off, stale window or revoked policy. No global Back loops, sticky screen-wide overlay, gesture replay or hidden app mutation.
6. **Tracking:** monotonic elapsed time, wall clock only for calendar buckets; split every hour/midnight (including DST); count actual pager changes, not event volume; persist small checkpoints; restart closes incomplete sessions rather than charging offline time.
7. **Privacy:** no INTERNET permission, no content/DM text persistence, no automatic cloud backup, no exported diagnostic mutation receiver, no arbitrary scripts. Optional redacted captures must be explicit and local. Installed-app selection uses launcher queries, not broad package access by default.
8. **Delivery:** prioritize Instagram and YouTube; do not advertise additional feature adapters until evidenced. Test pure logic on JVM, Android effects on emulator, and actual selectors on a consented real device with target version/language recorded.

## Unverified or remaining research

- Current official Instagram/YouTube device captures in Turkish and English, including shared Reels, comments, external links, Stories, rotation, split screen and keyboard. No real-device reliability claim until this matrix passes.
- Play policy review for accessibility disclosure and distribution; local buildability does not establish store approval.
- Root licensing choice and distribution package ownership require owner approval before publication.
