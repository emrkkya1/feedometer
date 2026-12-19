# Full-block surface

Brand update: `BRAND_IDENTITY.md` supersedes the lavender accent and no-wordmark styling below. Owner subsequently approved ice cyan and a Syne ExtraBold wordmark in the centered content group; it is not a top banner. Blocking copy, architecture and bounds remain as documented here.

## Architecture

The large blocking surface remains a non-focusable accessibility overlay, rather than starting a new Activity. It supports feature-level Back navigation without introducing a separate task. It is not an OS package suspension and cannot stop underlying audio/playback. Existing foreground-loss cleanup and 2.5-second observation lease remain intact; status/navigation controls and keyboard exclusions are retained.

Reference source inspection: Halt's `app/src/main/java/com/halt/BlockActivity.kt` and Free Social's `app/src/main/java/dev/k3vinb5/freesocial/ui/BlockActivity.kt` use blocking Activities; Scrolless's window-attached overlay design is recorded in `../RESEARCH.md`. Both approaches exist; this is not a claim about every commercial blocker. No reference source or assets copied.

## Owner direction

Owner requested the partial-cover gray and a more branded large block screen. After reviewing a mockup, owner rejected slogans, the top wordmark and left-aligned meter, and requested full-screen coverage without the top gap.

- Opaque `#1A1C1F` charcoal, square outer surface, no floating card.
- Shared original meter artwork, centered at 72 dp; centered heading/body.
- Direct localized headings (app/Reels/Shorts/feature blocked), actual rule-reason explanations, no quotes or motivational slogans.
- Lavender primary action, subdued charcoal secondary action; Back first for feature blocks, Leave app first for whole-app blocks/opening delays.
- Opening delays alone show the existing localized countdown. No fake countdown, automatic unblock button, or promise that unrelated features are always unrestricted.
- Scrollable content for short available heights/large fonts; no network or screenshots.

## Coverage

Large blocks cover the entire measured app viewport clipped to safe display/keyboard bounds. Removed the old inferred header/navigation preservation and extra 8 dp margins from this fallback surface. System bars intentionally remain outside interception. Coordinates explicitly disable automatic inset fitting on API 30+, matching partial-overlay positioning. Partial Home-feed and Reels-button geometry is unchanged. Partial markers are not mounted over a large block surface.

Physical initial frame on the Samsung: `[0,97,1080,2298]`, matching diagnostics instead of beginning below the app header. Design approval on the installed phone and the full device/theme/font/rotation matrix remain pending.
