# UI icons and installed application artwork

## Interface icon family

Use Lucide outlined icons for navigation and actions, replacing direct Material Icons usage. The custom Feed dial logo remains Feedometer's original artwork; native checkboxes/switches retain their functional control styling.

- Today: house; Rules: sliders-horizontal; Insights: chart-no-axes-combined; Focus: timer.
- Settings, Back, Add, status check/info, overflow, Close and dropdown chevron share the same 24-unit, 2-unit rounded stroke family.
- Back vector mirrors with RTL; chart and app artwork do not.
- Resources are bundled VectorDrawables, referenced through `ui/UiIcons.kt`. No runtime icon service or extra network dependency. The direct `material-icons-core` dependency is removed.

Source SVGs: `https://raw.githubusercontent.com/lucide-icons/lucide/main/icons/<name>.svg`, retrieved for this change. Shapes are converted into native path data, with coordinates preserved (relative initial move commands made absolute when combining independent SVG paths). Attribution: Lucide ISC plus MIT notice for Feather-derived icons. Complete license in `assets/licenses/Lucide.txt`, also displayed by Settings → open-source notices alongside the font license.

## Installed app icons

`ui/InstalledAppIcon.kt` loads artwork from Android PackageManager, rather than inferring identity from localized labels or bundling downloaded logos. Instagram and Haritalar therefore use their installed app artwork; apps with the same first letter or localized names are not confused.

Artwork is shown in Today/Insights usage rows, rule cards, app picker, selected-app field and Focus lists. It retains original colors/adaptive drawable rendering, not a cyan tint or forced letter tile. Adjacent visible app labels provide accessibility naming; the decorative image does not repeat that label.

Package lookups and bitmap creation run on Dispatchers.IO. A process-local 8 MiB LruCache keys artwork by package, package last-update time and rendered pixel size (capped at 256 px). Views recheck on lifecycle resume; renamed/reinstalled apps are not keyed by label. Failed/missing/uninstalled packages use a neutral Lucide app-window symbol. Successful icons alone are cached, with no file cache, analytics, extra permissions or network fetches. Artwork remains owned by the installed app publishers.

## Checks

`ArtworkTest` is a focused, read-only Android test class: inflate/draw all 13 UI vectors, verify bitmap dimensions/cache reuse/missing-package fallback, and load Instagram/Maps icons when those packages are installed. It does not launch apps, seed rules, change permissions or inspect target-app UI. Three tests passed on the authorized Samsung phone. Broader screen/layout and owner appearance review remain separate from these rendering checks.
