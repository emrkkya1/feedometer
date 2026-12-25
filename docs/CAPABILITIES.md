# Capability and evidence status

This build is a functional, local Android **device-test preview**, not production-certified integration with every requested social feature. Limited real-device evidence (Samsung / Android 16 / Instagram 459.1.0.56.68 / YouTube 21.50.522 / Turkish device) is recorded in `DEVICE_TESTING.md`; do not generalize it to untested releases or scenarios.

## 0.0.2 additions (verification status in RELEASE_0_0_2.md)

For 0.0.3, see `RELEASE_0_0_3.md`: partial Explore blocking, navigation-gray styling, configurable local strict commitments and bounded Back/Home exits. These supersede earlier full-overlay/strict-mode deferrals where explicitly described. Current-device Explore/search/color probes, isolated strict tests and native fixture exits pass; broader real-viewer/layout behavior is not inferred. Android Settings/uninstall remain outside strict mode.

- Advanced feature restrictions share their entry’s daily allowance gate, preserving unaffected app surfaces after expiry.
- YouTube’s Advanced Settings expose Shorts-player blocking and a measured Shorts-button cover. Navigation detection requires corroborated resource IDs/known EN/TR pivot labels; unsupported layouts fail open. This supersedes the older “not enabled” tab statement below, but is not universal tab/shelf compatibility evidence.
- Website BLOCK entries support exact domains/subdomains in recognized visible browser address fields (Chrome/Beta, Firefox, Samsung Internet, Edge, Brave). No VPN, TLS interception, page parsing, history storage or embedded-browser coverage. Installed-app domain suggestions are local static mappings.
- Settings offers automatic/manual GitHub checks and user-confirmed verified downloads/Android installation. This introduces Internet and package-installer permissions; no rules, browsing or activity data are uploaded. The 0.0.1 no-network description no longer applies.
- Settings rows, Home progress/legend, single-row weekdays/time pickers and in-place partial-window geometry updates. Broad real-layout and flicker validation remains distinct from synthetic tests.

## Implemented Android paths

- Compose Today, Rules, Insights, Focus, Settings, a disclosure flow, searchable installed-app picker and persistent rule editor.
- Original approved Feed dial mark, ink/lavender theme, system light/dark support, adaptive and monochrome launcher resources, splash. English and Turkish string sets.
- Room v1 with exported schema and no destructive migration fallback. Explicit JSON schedule codec. One Preferences DataStore instance.
- Independent app/feature rules: complete block, daily/hourly time, continuous-session time, app opens, Reel entry counts, opening delay, unlimited, per-rule 15-minute pause, weekday/overnight schedules, and selected-app focus sessions. Equal schedule endpoints define a full start-day window.
- Fixed calendar-hour budgets, not rolling 60-minute budgets. Multiple rules may coexist for the same app/feature. The editor currently creates one schedule window per rule; additional rules express separate windows.
- Accessibility service with worker-only bounded tree reads, separate important-event queue and conflated refreshes, copied-event cleanup, stale foreground generation checks, actual connection health and an active-app heartbeat.
- Non-focusable accessibility content covers with measured/guarded bounds, keyboard/system-bar exclusions, Back/Home escape buttons, foreground-loss removal and a 2.5-second expiry if observations stall. No general overlay permission or arbitrary gesture injection.
- Instagram partial overlays: independent, measured Reels-button touch cover with an original Feedometer mark; full opaque Home-feed surface without a floating warning card, preserving measured header/navigation and a verified Stories row. Whole-app blocks still take priority. Dark button color matches the tested Instagram navigation surface (`#1A1C1F`); device/app-theme mismatch can still produce a visible seam. See `design/PARTIAL_OVERLAYS.md` for owner-approved design changes and limitations.
- Foreground and feature duration using monotonic session deltas, hourly/day/DST splitting, local daily/weekly statistics, observed item entries and blocked visits. Screen-off stops tracking. Runtime checkpoints occur during observed use; process/reboot gaps are not extrapolated.
- Settings, the default launcher, permission controllers, the resolved dialer and Feedometer itself are excluded from rule selection as a safety floor.

## Instagram: experimental, needs current official-app evidence

- Candidate structural classifiers for Reels viewer/tab, Stories, home, Explore, search, conversations/inbox, comments and profile.
- Editor exposes Reel viewer/tab, home, Explore, Stories, search, DMs and comments. Profile-post blocking is not exposed because a profile-header match does not reliably identify its posts region.
- DM-only tracks a positively classified conversation plus either a recent shared-Reel-card tap or corroborating DM-specific reply structure in the opened viewer. Admission is consumed, viewer-scoped and rejects Reels-tab entry. The source-specific pager signal ends a permitted visit. Unknown snapshots do not reset the denial latch. On the tested Instagram 459.1.0.56.68, the original tap-only logic failed on Compose DM cards; the corroborated fallback passed owner-operated DM entry/replay/next-item/Back/tab-bypass tests. This is not certification of other layouts/versions.
- Single-Reel mode allows first entry from any origin, including the Reels tab, as approved. Origin UNKNOWN is allowed only for Single-Reel, never as a DM exception.
- Comments in the same viewer window retain the Reel session and its time budget. A different/unproven window is conservative and may deny the exception. Keyboard, long-press playback, rotation and changed layouts still need official-app tests.
- Stable media identity is not generally available. Replaying within the same viewer is allowed, but identity across separate visits is not proven. An event-based blocker may respond only after a recommended frame appears. No guarantee of zero-frame leakage is made.
- **Not implemented/enabled:** feed-embedded Reel filtering, suggested posts/accounts, exact Following-only, profile-post regions and external-link verification beyond observed Instagram URL-handler activity. Existing structural selectors are not certified for all EN/TR releases.

## YouTube: experimental

- Candidate Shorts-player classification and scoped blocking/time limits preserve ordinary video screens by construction.
- **Not implemented/enabled:** reliable Shorts-tab, Shorts shelf, home recommendations, related recommendations and comments-region hiding. Generic labels/classes are not promoted to proven selectors.

## Other applications

X, TikTok, Facebook, Snapchat and other launchable apps can use whole-app restrictions and focus. Their granular surfaces and video counting adapters are not implemented or advertised as working.

## Deferred rather than faked

- Tamper-resistant/strict mode and its escape/change-delay behavior need a separate product decision. Standard Android accessibility is always revocable and cannot make uninstall impossible.
- UsageStats import/reconciliation, persisted per-visit short-form session timelines, arbitrary historical day selection, app groups, local export/import, richer live timer overlays and automated OEM service recovery are not in this preview. Current session clocks are functional in memory; history stores hourly aggregates and entry counts, not a full session log.
- Owner-consented public Instagram/YouTube screens and an owner-operated chosen test conversation were tested on a physical phone. The agent did not navigate personal chats; only structural metadata was captured. No messages/comments or account interactions were submitted. Complete-block, delayed Single-Reel and the DM-only subset above have limited real Instagram evidence; Stories and the wider compatibility matrix remain unverified. Synthetic tests do not replace those missing scenarios.
- Original code is MIT licensed; direct APK releases use a dedicated signing identity and bundled dependency notices. Namespace/store ownership verification, Play accessibility policy review, broader physical-device/OEM battery verification and store release remain separate gates.
