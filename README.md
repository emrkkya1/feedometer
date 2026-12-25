<p align="center">
  <img src="docs/assets/feedometer-logo.svg" alt="Feedometer — ice-cyan feed dial and Syne wordmark" width="420">
</p>

<p align="center">
  <strong>Less feed. More choice.</strong><br>
  Local-first digital wellbeing for Android.
</p>

<p align="center">
  <a href="https://github.com/emrkkya1/feedometer/releases/latest">Download APK</a> ·
  <a href="docs/CAPABILITIES.md">What works</a> ·
  <a href="docs/CI.md">Build & releases</a> ·
  <a href="LICENSE">MIT license</a>
</p>

Feedometer helps you set boundaries around whole apps and selected in-app surfaces, instead of treating every minute on your phone the same. Keep your rules, schedules and activity history on your device, with a custom cyan-and-charcoal interface in English or Turkish.

**0.0.3 is an early preview.** Whole-app restrictions and focus sessions are available; Instagram, YouTube and browser address detection are experimental and can break when those apps change. This is not a tamper-proof blocker or a promise of universal compatibility.

## Download and install

Requires **Android 8.0 or newer**. No account or companion computer is required.

1. Open the [latest release](https://github.com/emrkkya1/feedometer/releases/latest).
2. Download **`feedometer-vX.X.X.apk`**, not the source-code ZIP or TAR.
3. Open the APK and install it. If prompted, allow that browser or file manager to **install unknown apps**; you can turn that permission off afterward.
4. Open Feedometer, read the accessibility disclosure, and enable its service in Android Settings. Return to Feedometer and confirm protection is connected before relying on a rule.

Official releases use a dedicated, persistent Feedometer signing key. Future official APKs can update an existing official installation. **A development/debug installation uses a different key and cannot be updated with this APK.** Do not uninstall a debug build to switch casually: uninstalling removes its local data, and export/import is not available yet.

Each release includes an APK SHA-256 sidecar. To check a download on a computer:

```sh
sha256sum --check feedometer-v0.0.3.apk.sha256
```

## Your boundaries, your way

- **Grouped rules.** Give a rule a name, icon and optional weekday/overnight schedule; combine app and feature limits inside it.
- **Whole-app boundaries.** Block an app, set time or opening limits, add an opening delay, or pause a rule temporarily.
- **Focused time.** Start a timed focus session for selected applications.
- **Selective restrictions.** Experimental Instagram feed/Reels controls, including measured partial covers and scoped Reel-entry exceptions; experimental YouTube Shorts-player detection. See the [capability matrix](docs/CAPABILITIES.md) before relying on a specific surface.
- **Allow time, then restrict features.** Advanced restrictions in an entry wait until its daily allowance runs out; the rest of the app remains usable. A plain app-time limit without advanced restrictions still limits the whole app.
- **Website rules.** Block domains and subdomains from supported browser address fields, with app-domain suggestions. No VPN or HTTPS interception; hidden address bars, embedded browsers and unsupported layouts are not covered.
- **Updates in Settings.** Automatic GitHub checks on app open, a manual check, verified downloads and confirmed installation through Android. Automatic checks can be disabled.
- **Explore without the recommendations.** A measured Instagram Explore-grid cover leaves search available. Unknown layouts fail open rather than disabling search.
- **Local strict mode.** Lock selected in-app changes until a timer, schedule or chosen unlock condition is met. PIN, charger and cooldown options combine with durations; emergency recovery has a separate 60-second wait. Settings/uninstall/accessibility remain under your control.
- **Leave blocked screens.** Full-screen restrictions navigate Back from viewers or Home from fully blocked apps, with bounded retries—not a force-stop. Partial feed/grid/button covers remain.
- **Local insights.** Daily, weekly and monthly summaries built from observed usage, entries and blocked visits—not a cloud activity feed.
- **Purpose-built controls.** Custom switches, textboxes, anchored selection popovers and selectors; system light/dark themes, ice-cyan accents and a Syne wordmark.

## Privacy and permissions

Feedometer uses an **Android AccessibilityService** to observe foreground screen structure, measure activity and place restriction covers. That is a powerful permission: enable it only after reading the in-app disclosure. You can revoke it in Android Settings at any time.

- No account, ads, analytics SDK or backend. Internet access is used only for GitHub update checks and confirmed APK downloads. GitHub sees the normal request metadata (including your IP address); no rules or activity are uploaded.
- Rules and aggregate history stay in local Room/DataStore storage. Android backup is disabled.
- The bounded structural observation path does not persist message bodies, page content or notification content. Website rules additionally read only recognized browser address fields transiently; browsing history is not saved. Debug capture tools are development-only and require explicit consent; see [architecture](docs/ARCHITECTURE.md).
- No general “draw over other apps” or Usage Access permission is required for the current implementation. App icons come from the device's package manager.

## Know the limits

Accessibility is event-based and user-revocable. Android battery management, service disconnection and changed third-party layouts can interrupt enforcement. Granular detection may react after a frame appears; **zero-frame leakage is not guaranteed**. Unknown layouts do not become proven selectors just because a label matches.

Instagram evidence is limited to the app/version/device combinations in [device testing](docs/DEVICE_TESTING.md). Following-only filtering, suggested-post removal, Shorts shelf filtering, strict anti-uninstall/device-Settings blocking, trusted-contact approval, export/import and a full per-session historical timeline are **not implemented**. The Shorts-button and Explore covers require measured targets; unsupported layouts are not guessed. Exit actions do not kill processes or guarantee audio stops. Strict timers resume saved remaining time after reboot (downtime is not credited); calendar schedules follow local device time. Other apps support whole-app rules, not advertised granular adapters. This is not affiliated with Instagram, YouTube, AppBlock or their owners.

## Development

Native **Kotlin + Jetpack Compose**, with a pure Kotlin core, Room and Preferences DataStore. Use **JDK 21**, Android SDK platform **36** and build-tools **36.0.0**; the checked-in Gradle wrapper pins the build tool version.

```sh
./gradlew :core:test :app:testDebugUnitTest :app:verifyVersioning :app:lintDebug :app:lintRelease
python3 -m unittest discover -s scripts/ci -p 'test_*.py' -v
python3 scripts/check-group-migration.py
./gradlew :app:assembleDebug
```

The debug APK is under `app/build/outputs/apk/debug/`. `assembleRelease` produces an unsigned release unless all four signing environment variables are configured; see [CI and signing](docs/CI.md). Never commit a keystore or password. For authorized emulator/device tests, see [testing](docs/TESTING.md); installing or running tests against a personal installation deserves a private backup first.

Version lives in `gradle.properties` as `feedometerVersion`. On `main`, a new version triggers a signed APK build; publication waits for tests, migration checks and lint. Pull requests build debug APKs without production signing secrets. [Release details and recovery](docs/CI.md).

## Project notes

- [Architecture and safety boundaries](docs/ARCHITECTURE.md)
- [Capabilities and deferred features](docs/CAPABILITIES.md)
- [Verification evidence](docs/VERIFICATION.md)
- [Custom UI component library](app/src/main/kotlin/app/feedometer/ui/components/README.md)
- [Brand identity](docs/design/BRAND_IDENTITY.md) · [Changelog](CHANGELOG.md)

## License and credits

Original Feedometer code is [MIT licensed](LICENSE). Syne is SIL OFL 1.1, Lucide icons are ISC/MIT, and Doodle Icons are CC0. Runtime libraries retain their own notices, bundled in the app and available from Settings. See [attribution](docs/ATTRIBUTION.md). Research references are not vendored application code.
