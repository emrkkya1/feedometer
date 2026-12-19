# Partial overlays

Brand update: `BRAND_IDENTITY.md` supersedes the original ink/lavender accent. Owner subsequently approved ice cyan and a Syne ExtraBold wordmark in the feed's centered content group. Geometry, gray background, rounded-bottom treatment and touch interception remain unchanged.

## Approved direction

Owner selected Quiet native surfaces, preserving Stories where a tray boundary is verified, then requested an original Feedometer mark and initially a half-translucent cover. After inspecting the installed build, the owner rejected the floating-card look and visible feed underneath: the **current direction supersedes translucency with a fully opaque feed region and no card background**, plus a navigation-matched gray button backing. Native covers consume input over exactly their owned rectangle. No click-through, dismiss/unblock action or automatic navigation is added.

- Reels button: opaque `#1A1C1F`/white backing following device night mode; a quiet ink/lavender meter mark centered in the measured tab rectangle. Adjacent tabs retain their original positions. Covering the whole touch target is intentional; an icon-only cover would leak taps around its edges.
- Home: opaque dark/light surface over the entire measured feed, with the message directly integrated into it, not a separate floating card. Keep measured header and bottom navigation; keep a visible verified Stories tray. No inferred blank strip from fixed pixel coordinates. If evidence is absent, do not fabricate a precise region.
- No blur, runtime screen capture, account data, network, injected scripts, or changes to Instagram's hierarchy. A cover does not stop playback/audio below it.
- Separate Home-feed and Reels-tab policies. The small cover evaluates only Reels-tab rules, never Reel-viewer/DM-only rules. Tab presence never counts as Reel-viewing time. Whole-app/focus blocks take precedence over partial surfaces.

## SocialLite reference review (2026-12-19)

Official sources reviewed:

- https://sociallite.app/for-android
- https://play.google.com/store/apps/details?id=com.sociallite.android&hl=en

Downloaded the first three public Play screenshots to temporary reference storage and inspected them. Their visual emphasis is absence of distracting navigation/content, rather than large alarming warning screens. The official page describes native accessibility blocking and also optimized in-app Instagram/YouTube versions. Screenshots mix these experiences and are **not proof that native overlays can reflow Instagram's navigation**.

SocialLite was not installed on the connected phone. No subscription was purchased, account created, proprietary APK downloaded/decompiled, or source/assets copied. No open-source SocialLite implementation was established. The existing Free Social reference describes its earlier research of SocialLite 3.0.1, but that secondhand document is not verification of current proprietary implementation. The owner's chained-icon description informs the desired replacement treatment, not code reuse.

## Engineering

`core/.../enforcement/InstagramCoverPlanner.kt` computes pure geometry from visible structural snapshots. Requires multiple corroborating bottom-navigation tabs, matching window/generation, physical display clipping and measured header. Known visible Stories-tray anchors extend the preserved top region. On Instagram 459, an unnamed row is corroborated by multiple square avatar cells ending at the first feed-post header, above that header; a single avatar or arbitrary media thumbnail cannot establish a tray. Missing/offscreen/navigation-behind-keyboard evidence prevents precise overlays.

`accessibility/PartialOverlays.kt` owns independently positioned non-focusable `TYPE_ACCESSIBILITY_OVERLAY` windows. The button has no old large-view minimum size. Each window uses physical screen coordinates and no automatic inset fitting; platform offsets must be verified against actual window frames. Opaque button plus translucent feed cover can coexist. Main service clears covers on foreground loss/interruption/destroy and rejects stale generations. All partial windows expire if observations are not renewed for 2.5 seconds.

Device night mode is a heuristic for Instagram surface color; if the target uses a different per-app theme the solid button backing may not blend exactly. Layout changes must fail conservatively rather than covering an adjacent navigation control. Real-device tests and owner appearance review are required before claiming precise placement verified.

One-off developer color verification: navigation background pixels were sampled in memory from four icon-free bottom-bar patches on the owner-consented test screen. The stable top-center patches measured RGB(26,28,31), so the current dark backing is `#1A1C1F`. Edge patches included content behind Instagram's floating bar and were rejected as color evidence. The bitmap was discarded, never saved. No pixel reading/screenshot permission is added to the application.

## Rounded navigation refinement

Owner requested that the covers fit Instagram's rounded bottom bar rather than form an obvious rectangle. The Reels backing now has a 30 dp capsule radius and its meter view increases from 23 to 36 dp (the artwork itself occupies only part of the view). The feed meter increases from 32 to 42 dp.

The feed's visible surface keeps square top corners, rounds both bottom corners by 24 dp, and ends 8 dp above navigation. This is a drawable inset inside the measured full touch window, not a newly clickable feed strip: the decorative gap/corner cutouts still consume feed touches. Header/Stories/navigation geometry and rule evaluation remain unchanged. The gap and rounded cutouts are visually transparent; the main feed surface stays opaque and card-free.
