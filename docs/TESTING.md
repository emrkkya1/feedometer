# Development and test commands

JDK 21 runs the build; Java/Kotlin bytecode targets 17. Android SDK 36 with build tools is required. AGP 8.10.1 and Gradle 8.11.1 are pinned. Set `ANDROID_HOME` or an ignored `local.properties` (`sdk.dir=...`).

```sh
./gradlew :core:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug
ANDROID_SERIAL=emulator-5554 ./gradlew :app:connectedDebugAndroidTest
./gradlew :app:assembleRelease
```

Debug APK: `app/build/outputs/apk/debug/app-debug.apk`. The release build is unsigned; no private signing key is created or embedded.

## Dedicated emulator

Never repurpose a user's existing AVD or physical device for unattended settings mutation. Initial work created `Feedometer_API35` using the installed API 35 default x86_64 image. The installed emulator's SwiftShader crashes in its host GLES renderer; `-gpu host -feature -Vulkan` boots successfully on this machine. Do not alter system GPU/security configuration to mask this.

```sh
emulator -avd Feedometer_API35 -no-window -no-audio -no-snapshot -gpu host -feature -Vulkan
adb -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5554 install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
python3 scripts/emulator-smoke.py --serial emulator-5554
```

The script checks the AVD name before modifying settings, preserves/restores enabled accessibility services, uses only its own QA rule, and writes evidence to `/tmp/opencode/feedometer-qa/`. It does not use UiAutomation tree dumping while measuring accessibility; UiAutomation can suppress the service being tested.

The test-only fixture activity and seed routine live entirely in `src/androidTest`. They never ship in the application APK. The seed test skips unless `seedFixture=true` is explicitly passed. No exported debug reset receiver or production mutation endpoint exists.

## Real-app verification gate

Record device/OS, target app version, language and scenario. Use public feeds or explicitly consented synthetic/test conversations, not personal messages. Do not persist text/captions. Verify Stories versus Reels, visible/offscreen copies, DM entry/repeat/comments/keyboard/next-Reel/Back, Reels-tab bypass, external/profile/Explore entry, rotation/split screen, screen off, restart and revoked permission. Test normal YouTube videos independently of Shorts. Update adapter evidence only after observing actual target UI.

### Consented USB-device inspection

Install the debug APK without clearing existing application data. Have the owner review the disclosure and enable accessibility through Android settings; do not overwrite the phone's enabled accessibility-service list. Never run the emulator smoke script on a personal phone.

The debug build has an on-demand structural capture receiver while its service is connected. Requests require Android's `DUMP` permission (ADB shell), and captures are limited to Instagram/YouTube. Only resource IDs, bounds, visible/selected flags, hierarchy and classifier/decision metadata are written; no message/caption text, descriptions or account names are read. A bounded in-memory ring (40 records) adds recent structural event types, source IDs, indices/deltas and Reel-state transitions. Capture files are private app cache and deliberately requested, not continuous recordings. Release sources contain a no-op implementation with no receiver/export/file writes.

```sh
python3 scripts/capture-structure.py --tag ig-public-profile --package com.instagram.android
```

Use this only on safe, consented public/test screens. The script verifies the expected app and saves local evidence under `/tmp/opencode/feedometer-physical/`. Do not put physical-device USB serials or personal content into source fixtures or reports. Sanitize/provenance-label structural fixtures before committing them.

For any future schema change: bump Room version, export schema and add a non-destructive migration plus an upgrade test. A successful fresh install does not test migration correctness.
