# Architecture and implementation contract

## Boundaries

Use two Gradle modules initially: a pure Kotlin/JVM `:core` for domain models, classifiers, rules, schedules, origin state and accounting; an Android `:app` for Compose presentation, Room, Preferences DataStore, platform observations and effects. Package structure, not many Gradle modules, separates adapters/features. Manual dependency composition avoids adding DI machinery before there is a need.

`Accessibility event → bounded structural snapshot → adapter classification → origin/session update → scope-specific usage → rule decision → guarded effect`

Keep Android nodes out of domain code. Observations and usage are explicit inputs, including monotonic time and calendar time. No database or Android calls in policy evaluation. Node snapshots are ephemeral and exclude user text; localized fallback tokens, when necessary, become normalized structural facts, never saved content.

## Rules

Any applicable restriction may block; an unlimited feature never cancels a whole-app cap. Pauses apply to individual rules, not unrelated restrictions. Scope is package plus optional feature. Schedules are half-open local-time intervals; overnight windows belong to the day they start. Start equals end means all day on selected start days. Empty day sets are rejected. Multiple rules coexist deterministically.

Daily/hourly budgets count the target scope, independent of when a rule was created. Initial hourly limits use calendar hours, not rolling 60-minute windows. Session duration is continuous foreground time, reset on true foreground loss, not a comments sheet or a content update. Open limits admit the configured number of foreground entries. Delays happen once per verified opening and cannot be satisfied by a stale prior session.

## DM origin safety

DM ingress uses a shared-Reel interaction inside a positively classified conversation, or corroboration of that immediately preceding conversation with the viewer's DM-specific reply-composer structure (current Instagram conversation cards may omit click IDs). Neither inbox presence nor a reply bar alone is enough. Tap admission expires and is consumed on viewer entry. Selected Reels tab cannot receive a DM exception. Viewer-scoped comments preserve admission; comments scrolling never counts as a video change. Confirmed pager progression denies the session and latches the decision. An unknown tree cannot reset the latch. Verified conversation/other destination ends the session. App switch/restart clears DM origin grants.

As approved by the owner, Single-Reel mode admits one initial viewer from any entry, including the Reels tab and unknown origin; DM-only never treats unknown origin as a grant. Media replacement without exposed pager evidence is not yet independently detected. Do not claim stable media identity. The direct scroll source must be the actual pager, not an arbitrary descendant whose ancestor is a pager. The first media entry is counted separately from a tab-only classification.

Ordinary accessibility events cannot promise prevention before the next frame or always expose stable Reel IDs. Do not market the state machine as a system-level guarantee. Keep detection evidence and supported-version claims explicit.

## Platform safety

Use a serialized worker for node IPC and an immutable/conflated observation path. Preserve click and pager transition evidence separately from conflatable content refreshes. Foreground-generation tokens reject stale worker results after app switches. Root package/window must agree with event evidence. Never keep raw nodes in persistence.

Accessibility overlays require no general draw-over-apps permission. Prefer a measured content region; preserve system and app navigation, IME and safe exits. Every overlay is associated with a foreground generation and window, and cleanup is idempotent. Home/Back effects are user-driven or bounded; no automatic infinite retry loop. Loss of trustworthy scope removes the cover.

## Persistence and accounting

Room holds versioned rules and granular usage/history. DataStore holds small preferences and disclosure choices, with one application-owned instance. Export schemas and explicit migrations; never destructive-migrate history. No backup/network permissions by default.

Elapsed durations use an injected monotonic clock. A calendar splitter allocates elapsed time across zoned hourly boundaries, including repeated/skipped DST hours. Store checkpoints atomically, do not restore a running monotonic session across reboot. Never extrapolate unobserved feature time. Report service/tracking gaps separately.

## Design collaboration gates

Owner approved Feed dial, ink/lavender and the four-tab layout before interface implementation. Actual screens remain open for review. Strict-mode escape/change-delay behavior still requires a product decision. Unverified Following-only and feed-filtering capabilities are explicitly unavailable, not silently approximated. No root distribution license is chosen without approval.

## Verification

JVM tests: independent scope precedence, pause/focus interaction, every schedule boundary, overnight weekdays, DST accounting, clock changes, DM ingress expiry, comments, stale trees, exit latch, selected-child tabs, offscreen Reels under Stories, and normal YouTube videos.

Android tests: persistence/restart, permission revocation, overlay geometry/removal, service reconnect, foreground race, IME, screen off and rotation. Real-app matrix records device, OS, Instagram/YouTube version and EN/TR language. Synthetic tests are not a substitute for official-app evidence.
