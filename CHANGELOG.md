# Changelog

## 0.0.3

- Instagram Explore-grid restriction with search/navigation preserved, under the existing allowance gate.
- YouTube-specific navigation-gray Shorts cover rather than Instagram charcoal.
- Configurable local strict mode: timed, until-unlocked and schedule-following commitments; PIN, charger, cooldown or automatic unlock; independent edit/toggle/focus/history locks; explicit delayed emergency recovery.
- Blocked viewers navigate Back with a bounded Home fallback; whole-app blocks navigate Home instead of showing a full-screen cover. This is not force-stop.

Current-device Explore/search, dark YouTube gray (#363636), isolated strict-mode tests and native fixture exits pass. Strict mode is not anti-uninstall/device-management software. Broader layouts/themes and real-viewer exit routes remain separate checks. See `docs/RELEASE_0_0_3.md`.

## 0.0.2

- GitHub update checks, validated downloads and user-confirmed Android installation from Settings.
- Unified Settings sections/rows with privacy, compatibility and license details on demand.
- YouTube advanced controls for Shorts playback and the measured Shorts navigation button.
- Feature restrictions now wait for the entry’s daily allowance; other app surfaces remain available afterward.
- Domain/subdomain rules in supported browser address fields, plus installed-app domain suggestions.
- Single-row weekday selection, time pickers and overnight/all-day schedule explanations.
- Home allowance progress/status, clearer distribution colors and matching app legend dots.
- Turkish control wording and in-place partial-overlay geometry updates to avoid remount flicker.

Verified on the authorized Samsung phone with the current YouTube navigation and Chrome address field. Website detection is not VPN-wide filtering. Broader browser/layout compatibility, visual flicker validation and a future-update installer round trip remain separate checks.

## 0.0.1

First public Android preview.

- Grouped rules, schedules, app restrictions and focus sessions.
- Local activity statistics and persistent rules/history.
- Experimental Instagram feed/Reels and YouTube Shorts-player restrictions.
- Cyan/charcoal branding, Syne wordmark, recolored adaptive icon and custom Compose controls.
- English/Turkish interface and light/dark themes.
- Versioned, production-signed APKs with SHA-256 checksums via GitHub Actions.

Granular third-party compatibility remains experimental. See `docs/CAPABILITIES.md` for evidence and unsupported features.
