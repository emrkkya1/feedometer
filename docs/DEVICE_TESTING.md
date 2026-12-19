# Physical-device verification

## 2026-12-19 — initial USB inspection

Owner explicitly authorized USB testing and manually reviewed/enabled the accessibility service. No enabled-service list was overwritten, no existing app data was cleared, and no personal messages or notifications were opened/read. No likes, follows, comments, shares or posts were submitted.

- Device: Samsung SM-S711B (S23 FE), Android 16 / API 36, One UI property `80500`.
- Device locale: Turkish (`tr-TR`). Feedometer's capture metadata records app-process locale; this is not proof of every target's language-specific labels.
- Instagram: `459.1.0.56.68`.
- YouTube: `21.50.522`.
- Feedometer was not installed before the test. Installed the debug build without broad overlay/usage permissions. Android reports the accessibility service **bound**, not merely enabled.
- Explicit debug capture requests use the same bounded, text-free snapshots used by detection. No UI text, descriptions, account names or message content are stored. USB serial is deliberately excluded from this report.

## Observed classifications

- Instagram Home: `HOME_FEED`, allowed with no rules.
- Instagram Reels via `instagram://reels_home`: `REEL_VIEWER` with `REEL_VIEWER` and `REELS_TAB` features, allowed with no rules.
- Instagram Explore: `EXPLORE`, allowed with no rules.
- Instagram public `instagram` profile: initially `UNKNOWN`; confirmed twice. New profile exposes `profile_header_prominent_name`, `profile_tab_layout`, `profile_viewpager`, not the old root anchors. Added a combined structural predicate and positive/negative regressions. After reinstall the settled public profile correctly classified `PROFILE` (`ig-profile-fixed-retry`). Transition snapshots may still be `UNKNOWN`.
- Attempted opening the public profile avatar to inspect Stories, but the captured screen stayed a profile. **No Story test passed.** The capture filename `ig-public-story-initial` records an attempted scenario, not evidence that Stories were open.
- YouTube `/shorts`: `SHORTS_PLAYER` with visible `reel_recycler` and `reel_player_page_container`, allowed with no rules.
- YouTube public ordinary watch URL: `UNKNOWN`, allowed and not falsely classified as Shorts. Observed `watch_while_time_bar_view`, not existing `watch_player`/`player_view` anchors. Do not promote this single transitional/ID-only observation to certified normal-video classification.

## Precise Reels-button feasibility

The real Instagram bottom bar exposes distinct visible IDs and bounds. On this device/orientation the Reels button is `com.instagram.android:id/clips_tab`, physical bounds `[256,2152,445,2287]`; it is selected only in the Reels view and unselected on Home. Adjacent Home, Direct, Explore and Profile tabs have separate rectangles.

This supports implementing a button-sized touch blocker from measured bounds, without hardcoded coordinates. **It is not implemented by this test.** The current Reels-tab rule still reacts after tab entry and covers the larger content region. Rotation, layout experiments, enlarged text and keyboard/foreground transitions need dedicated coverage before a precise overlay can be called reliable.

## Evidence

Local structural captures: `/tmp/opencode/feedometer-physical/` (`ig-home-initial`, `ig-reels-tab-initial`, `ig-explore-initial`, `ig-public-profile-initial`, `ig-public-profile-confirm`, `yt-shorts-link-initial`, `yt-normal-video-initial`). Files have only bounded structure and classifier metadata; no raw device serial or text. The added test nodes are minimized projections, not complete UI captures.

## Remaining tests

YouTube rule-triggered covers, DM-only admission, Stories, comments/keyboard, settings/permission revocation, rotation and EN comparison are not yet verified on this phone. Instagram rule-triggered cover, Home passthrough and Single-Reel progression were subsequently tested below. DM tests require the owner to provide and operate a synthetic/test conversation separately; personal chats are out of scope.

## Real-rule tests, same device/version

The owner created a temporary `USB test` rule through Feedometer's own editor. No private database was modified from ADB. Android UIAutomator inspection of the editor temporarily disrupted accessibility; it was stopped, and the owner manually re-enabled the service. Do not use UIAutomator again while measuring this service.

- Instagram Reel-viewer complete block: **PASS**. Classifier returned `REEL_VIEWER`, policy `BLOCK:COMPLETE_BLOCK:REEL_VIEWER`; `dumpsys window` confirmed an actual visible `TYPE_ACCESSIBILITY_OVERLAY` with a surface, not merely a policy decision.
- Tap exposed Instagram Home tab under the cover: **PASS**. Returned `HOME_FEED`, `ALLOW`, no remaining overlay window.
- Return to Reels: **PASS**, complete block appeared again.
- System Home escape: **PASS with delayed removal**. An immediate read still saw the overlay; a later bounded check confirmed removal. No claim of zero-latency cleanup is made.
- Owner changed the temporary rule to Single-Reel: first settled Reel was allowed, as intended.
- Initial immediate post-swipe capture: `ALLOW`. This was initially reported as a failure, but that conclusion was premature: the capture was during animation, before the pager changed its item index. See the corrected settled test below. No pager algorithm was changed merely to turn this result green.
- Transitions included root/child rectangles positioned beyond the physical display (e.g. x=1181 on a 1080-wide phone). These are transient geometry facts, not new screen dimensions; exact overlay anchoring needs display clipping verification.

Evidence: `ig-reel-rule-enforcement`, `ig-home-under-reel-rule`, `ig-reel-block-return`, `ig-single-first-reel`, `ig-single-settled`, `ig-single-after-swipe`. A capture tagged “first” occurred mid-transition as UNKNOWN; the separate settled capture is the first verified Reel in that test.

## Corrected Single-Reel timing test

Added a debug-only, in-memory ring of at most 40 structural event records (event type, direct source ID, indices/deltas, screen and Reel-access state), written only on explicit capture. It contains no text/content descriptions. The release implementation is a no-op. This showed:

- The direct `clips_viewer_view_pager` emits multiple animation events retaining the old item index, then the index changes.
- The state correctly changes from `Permitted(origin=REELS_TAB)` to `Denied` on that change. An immediate `ALLOW` observation is not a settled result.
- Reset by selecting the exposed Home tab, then re-enter Reels: first viewer `ALLOW`.
- Perform exactly one vertical swipe and wait up to four seconds for enforcement: **PASS**, `BLOCK:NEXT_REEL:REEL_VIEWER` on the next capture, about 0.89 seconds after the swipe command returned including capture IPC. This is not a precise measurement of visual latency and does not establish zero-frame prevention.
- Later capture remains `BLOCK:NEXT_REEL`; Android confirms an actual overlay window: **PASS**, denial does not silently clear while remaining in the viewer.
- Owner deleted the temporary `USB test` rule when testing finished. Feedometer was left open; accessibility remains enabled by the owner's choice. No test APK or QA mutation receiver was installed on the personal phone.
- Removed temporary own-editor screenshot/XML and the latest on-device diagnostic cache file after testing. Retained only text-free structural evidence locally. No target-app screenshots or message content are part of the evidence.

Trace evidence: `ig-pager-before-trace`, `ig-pager-after-trace`, `ig-pager-second-swipe-trace`, `ig-single-home-reset`, `ig-single-fresh-first`, `ig-single-settle-check-0`, `ig-single-settle-check-1`, `ig-single-denial-persists`.

## DM-only test — owner-operated test conversation

Owner explicitly agreed to structural-only inspection of a chosen conversation and manually opened the shared Reel. No chat text, descriptions or screenshots were captured; the agent did not navigate personal chats.

- Conversation: `DM_CONVERSATION`, `ALLOW`. The current `direct_thread_lazy_column_host` layout exposes the composer but not the old shared-Reel card IDs.
- Opening shared Reel: initial **FAIL**, owner saw an immediate cover; diagnostic confirmed `BLOCK:ORIGIN:REEL_VIEWER`. The event trace had no usable card click source.
- The verified viewer exposes both `reply_bar_edittext` and `reply_bar_container_scroll_view`, distinct from the normal Reels-tab capture. Added corroborated admission: a viewer with both structural anchors may acquire DM origin only when the last verified screen was a conversation. Reply structure alone, inbox/profile/home origins, or a selected Reels tab cannot grant DM origin.
- Added four domain regressions: corroborated conversation entry; negative other origins; tab precedence; next-item denial staying latched despite a reply composer.
- Updated-build DM entry: **PASS**. Owner reopened the conversation, then tapped the Reel. Trace shows `Permitted(origin=DM)` and `ALLOW`; owner confirmed playback.
- Same-viewer replay: **PASS by owner observation**; same Reel looped without a cover. Exact cross-visit media identity is not claimed.
- Comments: owner opened and read comments with no cover. Permission remained `Permitted(origin=DM)` in the same window, but classifier was `UNKNOWN`. Actual structure exposes `layout_comment_thread_edittext_multiline` and `comment_composer_parent_updated`. Added a combined predicate and negative/scope regression; corrected classification requires reinstall/retest below.
- After closing comments, owner swiped to the next Reel: **PASS**, pager index `0 → 1`, `BLOCK:NEXT_REEL:REEL_VIEWER`, and Android confirms an actual overlay. No zero-frame or pre-swipe prevention is claimed.
- Back: **PASS**, owner returned normally to the conversation; structural capture `DM_CONVERSATION`, `ALLOW`.
- Direct Reels-tab entry after returning from DM: **PASS**, `BLOCK:ORIGIN:REEL_VIEWER`; the DM allowance was not inherited.
- Typing/IME, rotation, other Reel origins, budgets and different target versions remain unverified for DM-only mode.

Evidence: `ig-dm-conversation-ready`, `ig-dm-shared-reel-blocked` under the local structural evidence directory.

Retest evidence: `ig-dm-retest-conversation`, `ig-dm-fixed-shared-viewer`, `ig-dm-comments-open`, `ig-dm-next-reel-denied`, `ig-dm-back-conversation`, `ig-dm-reels-tab-bypass`. No conversation text, caption text or screenshots are stored.

Final comments-classifier retest: **PASS** after update. `ig-dm-comments-fixed-retest` reports `COMMENTS`, features `COMMENTS` and `REEL_VIEWER`, `ALLOW`, and `Permitted(origin=DM)` through repeated comment-list scroll/layout events. No typing or comment submission was requested. Temporary DM rule cleanup was offered; the owner moved to the next feature without choosing cleanup, so no rule deletion is assumed.

## Partial Home and Reels-button overlays

Owner approved quiet surfaces, an original Feedometer mark replacing the Reels icon and a 50%-alpha feed cover; full design/reference provenance is in `design/PARTIAL_OVERLAYS.md`. Owner created independent Home-feed and Reels-tab block rules through the normal UI.

- First button window: Android reports exact physical `frame=[256,2152][445,2287]` matching the actual clips tab, size 189×135 px. No warning card or 120 dp minimum is applied to this small target.
- Home feed after selecting Home: planned and actual `frame=[0,255][1080,2152]`, ending above all bottom tabs. Independent button window coexists. Both report `isVisible=true`.
- Tap the blocked Reels target: **PASS**, remains `HOME_FEED`, no Reels navigation.
- Tap adjacent Explore: **PASS**, becomes `EXPLORE`, `ALLOW`; feed cover is removed, Reels-button cover remains independently applicable.
- Initial Home snapshot omitted every selected-tab flag, causing UNKNOWN. Added a corroborated Home fallback requiring news/header/feed-post/nav structure with no other known tab selected; regression includes selected Explore winning.
- Initial Stories row lacks named tray ID, so initial cover included it. Added conservative row geometry from multiple distinct square avatars in outer cells above the first post header; corrected region requires reinstall/retest.

Evidence: `ig-partial-home-first`, `ig-partial-home-selected`, `ig-partial-reels-tap-blocked`, `ig-partial-explore-pass-through`. Native window frames were read without UIAutomator; no account/feed screenshots taken.

Updated placement retest: **PASS**, planned and native Home cover both `frame=[0,636][1080,2152]`, leaving the full Stories row above it. Reels-button cover stays `frame=[256,2152][445,2287]`. Owner confirmed placement is roughly correct, but rejected the pure-black button backing and floating card/translucent feed appearance. Changed to a fully opaque, card-free feed surface and measured navigation gray. One-off in-memory pixel sampling of bottom-bar background patches measured RGB(26,28,31); no feed bitmap was saved. Earlier no-screenshot statement refers to saved evidence; this later expressly announced color sample is the exception for transient pixel inspection.

Final polished-build device tests:

- Home/Stories/navigation region unchanged after the visual update: `HOME_FEED [0,636,1080,2152]`, `REELS_BUTTON [256,2152,445,2287]`.
- In-memory verification patches: exposed navigation RGB(26,28,31), Reels-cover background RGB(26,28,31), opaque feed background RGB(26,28,31). No bitmap persisted; no screenshot logic added to the app.
- Tap covered Reels slot: **PASS**, stays HOME_FEED instead of entering Reels.
- Swipe inside covered feed: **PASS**, remains Home with the same covered region/Stories boundary.
- Tap adjacent Explore: **PASS**, EXPLORE/ALLOW, feed cover disappears while independent Reels cover remains.
- System Home: **PASS**, both partial windows disappear within the bounded check.
- Left Instagram Home open for owner appearance review. The owner-created Home/Reels rules remain enabled; no personal rules are deleted automatically.

Evidence: `ig-partial-opaque-home-settled`, `ig-partial-polished-tab-intercept`, `ig-partial-polished-feed-intercept`, `ig-partial-polished-explore`, `ig-partial-final-owner-review`. The earlier `ig-partial-opaque-polish` capture happened before a Home tap settled and correctly records the Reels-viewer fallback, not the intended Home result.

### Rounded-bottom refinement

Owner subsequently rejected the rectangular appearance against Instagram's floating rounded navigation and requested a larger icon, a small feed-to-bar gap and rounded feed-bottom corners. Appearance-only update: 36 dp tab meter, capsule backing, 24 dp feed-bottom radii and 8 dp visual bottom inset. The measured interception windows deliberately remain unchanged, preventing taps leaking through the transparent decoration. Prior placement tests are not automatically a visual pass for this refinement; updated installation/verification is recorded separately.

Rounded build installed successfully with `adb install -r`, preserving app data and rules. Settled structural capture and native frames confirm Home `[0,636,1080,2152]` and Reels `[256,2152,445,2287]`. A swipe beginning inside the decorative bottom gap, a bottom-left corner tap and a Reels-slot tap left the app on HOME_FEED; adjacent Explore opened normally (EXPLORE/ALLOW). This is a structural navigation check, not proof that no underlying feed state changed. Initial capture briefly lacked tray evidence (top 255); subsequent settled captures restored the verified Stories boundary at 636. No screenshots or conversation text captured. Left Instagram Home open for owner visual review; rounded shape/icon approval remains pending.

Evidence: `ig-rounded-home`, `ig-rounded-gap-corner-tab`, `ig-rounded-explore`, `ig-rounded-owner-review` in temporary structural evidence storage.

### In-app navigation latency

Owner clarified the concern is general Home ↔ DMs navigation, not notification-shade behavior. Tested inbox navigation only; no conversation opened, notification contents read, or screenshots taken. Current debug build installed without clearing data/rules.

Changes: accessibility batching timeout 100 → 32 ms; two bounded rechecks after clicks/focus transitions (50 and 150 ms cumulative); verified other-tab clicks remove only the Home partial cover before tree traversal/storage; a classified departure also removes it before storage. New covers still require current policy/usage evaluation. Empty tracking updates avoid empty Room transactions; block-event persistence and requested debug exports now follow rendering. No notification-shade retention or cached-policy allowance was introduced.

Five-cycle command-to-window checks include adb, Instagram animation, and repeated dumpsys overhead, not isolated render timings. Baseline Home return range 279–594 ms, mean 406 ms; installed build 308–420 ms, mean 355 ms. Removal baseline mean 306 ms vs installed 340 ms: **no consistent removal improvement demonstrated**, despite shortening the verified-click code path. Small samples and transient window removal during transitions limit interpretation. An earlier four-retry experiment was inconsistent and reduced to two; do not claim universal or zero-frame improvement.

Settled captures: `latency-final-dm-settled` = DM_INBOX/ALLOW with only Reels-button cover; `latency-final-home-settled` = HOME_FEED/BLOCK with Home `[0,636,1080,2152]` and Reels `[256,2152,445,2287]`; `latency-final-reels-intercept` remains Home after covered Reels tap. Initial post-install `latency-final-dm` captured Home before navigation settled; it is not evidence of successful inbox entry. Left Home open. Timing samples: `/tmp/opencode/feedometer-navigation-latency-before.json` and `/tmp/opencode/feedometer-navigation-latency-installed.json`. Owner perception review remains needed.

Owner subsequently confirmed that navigation feels more responsive.

### Large full-block redesign

Design direction and architecture comparison are in `design/FULL_BLOCK.md`. Owner requested centered meter/content, direct copy without slogans, no top wordmark, matching gray and removal of the top gap. Installed updated debug build without changing rules/data. Opened Instagram's Reels deep link to exercise the existing origin rule (no conversation opened).

`full-block-final`: REEL_VIEWER, BLOCK:ORIGIN:REEL_VIEWER; native and planned large-cover bounds both `[0,97,1080,2298]`, covering app content from below the status bar. Only one large accessibility window is mounted: the separate Reels marker no longer stacks above it. No screenshot captured. Hardware Back remained operable but returned to another blocked Reel viewer in this deep-link history (`full-block-back`), not an unrestricted screen. Hardware Home removed all Feedometer accessibility windows within a bounded four-second check; immediate transition samples alone had still shown old windows. Reopened the blocked Reels view for owner appearance review.

Whole-app/focus/delay variations, on-screen action hit targets, long-font/short-window layout, and live visual approval are not yet verified on-device. Background playback is not stopped by this redesign.

### Ice-cyan/Syne identity

Owner selected ice cyan plus Syne ExtraBold after the interactive font/color preview. Shared identity applied to app header, feed overlay and full-block overlay; details, font provenance/license and contrast checks are in `design/BRAND_IDENTITY.md`. Debug APK installed without clearing app data or modifying rules. Feedometer MainActivity opened successfully, then Instagram Home and the origin-blocked Reels deep link were exercised. No screenshots or conversation text captured.

- `brand-cyan-syne-feed` initially observed UNKNOWN during transition; `brand-cyan-syne-feed-settled` confirms HOME_FEED/BLOCK with Home `[0,657,1080,2152]` and Reels button `[256,2152,445,2287]`. The measured Stories boundary moved to 657 on this capture; no fixed 636-pixel assumption was added.
- `brand-cyan-syne-full` confirms REEL_VIEWER/BLOCK:ORIGIN, only full cover `[0,97,1080,2298]`, matching the visible native frame. No partial marker above it.
- APK inspection confirms bundled `res/font/syne_extra_bold.ttf` and `assets/licenses/Syne-OFL.txt`.
- Left Feedometer MainActivity open for header review. Owner review of actual lettering/layout, live light mode and large-font variants is pending; token contrast calculations are not a complete accessibility test.

### Lucide icons and real application artwork

Debug APK installed preserving existing data/rules; test APK installed for the focused read-only `app.feedometer.ArtworkTest` class. Explicit instrumentation class selection avoids other fixture/enforcement seed tests. All three tests passed: 13 Lucide vector resources inflate/render nonempty artwork; PackageManager rasterization yields the requested dimensions and cache identity; missing package gives fallback; optional Instagram/Maps icons load when installed. No user app screens, chat text, screenshots or notifications were inspected by these tests. Returned to Feedometer and selected the Rules navigation item for user review of app artwork. Tests validate resource rendering/loading, not every live row layout or owner visual approval.

### Grouped-rule overhaul upgrade

After the owner reconnected USB, took a private, permission-restricted backup of Feedometer database/DataStore before installation (`/tmp/opencode/feedometer-overhaul-backup/pre-group-upgrade.tar`). Compared live post-upgrade data with the snapshot: all 3 existing rules retained exactly (including names, schedules, enabled and paused state); one group per rule; all 43 previous usage buckets retained with no counter decreases. The persistence smoke test created only a uniquely named temporary test group, then deleted it; final comparison confirmed exactly the original 3 groups/clauses remain.

Seventeen Android tests passed: actual Room migration on a dedicated test DB, switch matrix and compiled DM-exempt/session-count drafts, nested editor/app-picker flow, three-tab/period navigation, persistent group save, and existing storage/artwork checks. No fixture/enforcement-seeding tests were run. Test failures initially involved ambiguous selectors, not lost user data; corrected test selectors pass. New session-count/DM exception semantics are covered by core/draft-UI tests, not a new live conversation/reel-count interaction test.

Android disabled the accessibility setting during the app/test restart. Owner was informed that enforcement was off and manually re-enabled it in Samsung accessibility settings. Final check confirms enabled, then structural evidence:

- `overhaul-home-settled`: HOME_FEED/BLOCK:COMPLETE_BLOCK:HOME_FEED, precise partial covers.
- `overhaul-reels-intercept`: tapping covered Reels slot stays HOME_FEED.
- `overhaul-dm-inbox`: DM_INBOX/ALLOW; no conversation opened.
- `overhaul-full-block`: REEL_VIEWER/BLOCK:ORIGIN:REEL_VIEWER, full cover.
- Earlier `overhaul-migrated-home` timed out before accessibility was restored, and `overhaul-home-reconnected` briefly observed UNKNOWN; neither is the settled result.

No personal screen images, notification text or conversation text captured. Returned to Ana Sayfa for owner review. Large-font/light-theme/rotation and live new-count-mode boundary tests remain to be completed.

### Custom control library

Owner approved rounded switches, dense selection popovers, no period-switch underline and genuine custom textboxes. Installed the Foundation/BasicTextField/Popup library across the app; no native overlay, schema or rule-engine changes. Pre-install private archive: `/tmp/opencode/feedometer-custom-controls-backup/pre-controls.tar`.

Final explicit selection passes **18 Android tests**: 10 component tests and 8 grouped-rule/navigation regressions. Checks include editable/labeled fields, 1.6× font-scale RTL input, disabled controls, switch/checkbox semantics and 48 dp targets, segmented selection, anchored menu selection, native outside-tap/Back/Escape dismissal and arrow-key/Enter navigation. One initial batch ran while the device was dozing/locked and is not valid UI evidence. Owner unlocked it. Subsequent tests hold only the test Activity awake temporarily. Native key injections wait for popup window focus; outside-tap tests use native input rather than dispatching solely to the underlying Compose owner.

Final saved-group/flat-clause comparison exactly matches the pre-install snapshot; historical usage counters retained; temporary smoke-test group removed. Final accessibility setting remains enabled. MainActivity opened for owner review. No personal screenshots, notifications or conversations captured. Visual approval and comprehensive TalkBack/light-mode/OEM/rotation checks remain pending.
