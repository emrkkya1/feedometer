# Brand identity: ice cyan + Syne

## Approved first step

Owner requested a less generic Material visual language, a brighter color and a distinctive logo font shared by the app header, feed cover and full-block cover. After reviewing Syne/lime, Unbounded/apricot and Space Grotesk/cyan previews, owner selected **ice cyan with Syne ExtraBold**. This supersedes the earlier ink/lavender identity for these shared surfaces; it does not authorize a full layout/navigation rewrite.

- Lowercase `feedometer` wordmark in genuine Syne weight 800, not synthetic bold or a system-font approximation.
- Bright ice cyan `#68E5F5`, with `#0A2A30` text on cyan controls.
- Keep opaque overlay charcoal `#1A1C1F`, measured geometry, rounded partial-feed bottom and gap.
- Centered meter/wordmark grouping in both overlays, not a top-banner wordmark. Remove the old small duplicate feed signature. App header uses the wordmark without the old blue icon tile.
- Body copy/headings keep the readable system font. Only the wordmark scales down to fit; informational text retains normal font scaling.
- Header refinement: owner requested smaller lettering and the logo at top left. Header uses a 22 sp wordmark beside a 36 dp native vector conversion of the original Feed dial SVG, with no old blue tile or launcher inset. Overlay wordmarks remain unchanged and centered.
- Light surfaces use dark cyan `#006879` for foreground text/marks and bright cyan for suitable container accents. Do not put pale cyan text on white.

Shared source: `brand/BrandIdentity.kt`, used by Compose theme/header and native overlays. Compose loads `R.font.syne_extra_bold` as an ExtraBold family; native views cache the same resource Typeface. This change does not alter rule evaluation, service polling, event handling, window bounds, permissions or network behavior.

## Font provenance and redistribution

Source: https://github.com/google/fonts/tree/main/ofl/syne

Downloaded `https://raw.githubusercontent.com/google/fonts/main/ofl/syne/Syne%5Bwght%5D.ttf` and its `OFL.txt` for the design preview. Copyright 2017 The Syne Project Authors. SIL Open Font License 1.1; the supplied copyright block names no Reserved Font Name. The font license is packaged with the APK as `assets/licenses/Syne-OFL.txt`, independently of the application code license.

Bundled `res/font/syne_extra_bold.ttf` is a static weight-800 instance generated with fontTools 4.69.1 `fontTools.varLib.instancer.instantiateVariableFont(TTFont(source), {"wght": 800}, inplace=False)`. This preserves the outlines used in the approved preview and avoids variable-axis differences on older Android versions. File size: 70,096 bytes. No font provider, network download, analytics or runtime font dependency is introduced.

SHA-256 provenance checks:

- Downloaded variable font: `ce5ac77142a65cab2248a1a2ebb740b1d4d9c20b52488877d3ff664d1356104a`
- Bundled static instance: `207e716f862e5f4306126d8e7978bb4c95cbcb0a1124ec055a6ee88f4be42782`

## Contrast checks

Calculated WCAG relative-luminance contrast: cyan/charcoal 11.48:1, dark ink/cyan 10.18:1, dark cyan/light app background 6.00:1, dark cyan/white 6.45:1. These are token-pair checks, not a complete accessibility audit. Live font-scale/rotation/light-theme and owner appearance review still apply.
