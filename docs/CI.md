# CI and signed APK releases

Application-side updating, added in 0.0.2, consumes these exact versioned assets and checksum files. It rejects drafts/prereleases, non-increasing versions, foreign asset paths, size/checksum mismatches, a different package and a signer set different from the installed app. Android installation requires user confirmation. The 0.0.1 build has no updater; its first upgrade still requires installing the signed 0.0.2 APK through an approved installation path.

## Checks and artifacts

`.github/workflows/check.yml` runs on PRs, pushes to `main`, and manual dispatch. Linux/JDK 21 runners install SDK 36/build-tools 36.0.0. Required checks run core/app JVM tests, the Python release-helper tests, migration SQL verification, version validation and debug/release Android lint. Reports are retained as Actions artifacts. Android instrumentation tests require a separately authorized device/emulator and are not claimed as part of this hosted workflow.

PRs build `feedometer-vX.X.X-debug.apk` plus a SHA-256 sidecar, with no access to release secrets. Unchanged main versions run checks without rebuilding or republishing a release. Main APK construction runs independently of the checks; **publication** depends on both succeeding.

## Version policy

Edit only `feedometerVersion=major.minor.patch` in `gradle.properties`. Stable numeric versions only; no leading zeros. Android code is `major * 1_000_000 + minor * 1_000 + patch` (major 0–1999; minor/patch 0–999; code must be positive). Version 0.0.1 has code 1. Settings text and APK metadata derive from that same property.

The detector compares against the push's complete `before` SHA, not merely `HEAD^`, so multi-commit pushes work. A first push is eligible. Decreases fail validation. Existing `vX.X.X` tags skip release construction; tags/assets are never force-updated. Manual dispatch on main can retry a version that has no tag yet. Dispatch from another branch does not publish.

The packaging helper validates application ID `app.feedometer`, versionName, versionCode and the debuggable flag using `aapt`; `apksigner` verifies the APK signature. It produces:

```text
feedometer-v0.0.1.apk
feedometer-v0.0.1.apk.sha256
```

The checksum contains only the APK basename. Publication checks it, creates a draft release at the tested commit with both files, then makes the release public. Only that job has repository contents-write permission. Main runs are not cancelled when another push arrives.

## Dedicated signing identity

The private production key and its local recovery backup live **outside this checkout**.

Public release signer certificate SHA-256 (not a secret):
`61cd227e1a0d984e5ff60f167c594a47725e6819256259d99b1f341b8bc9dd98`.

GitHub repository Actions secrets are:

- `ANDROID_KEYSTORE_BASE64`: base64-encoded dedicated Feedometer PKCS12 keystore.
- `ANDROID_STORE_PASSWORD`: its store password.
- `ANDROID_KEY_ALIAS`: the Feedometer key alias.
- `ANDROID_KEY_PASSWORD`: its key password.

The workflow restores a restricted temporary keystore, passes credentials only to the release-build step, and removes the file even after failure. It does not upload signing files as artifacts. Never reuse Futbolio's signing key. PRs use their runner's debug identity; those APKs are not official updates.

Local signed builds use `FEEDOMETER_KEYSTORE`, `FEEDOMETER_STORE_PASSWORD`, `FEEDOMETER_KEY_ALIAS` and `FEEDOMETER_KEY_PASSWORD`. Provide all or none. Load credentials from private storage in the invoking process; never put literal passwords in shell history, source, Gradle properties or logs. Keep an encrypted off-machine recovery copy of the key and credentials: losing this identity prevents updates for installed official APKs.

**Do not install a production APK over the existing debug phone build.** The signatures differ. Do not uninstall to work around this without explicit data-migration consent; uninstall removes local rules/history and there is no supported export/import yet.

## Retry and recovery

1. Fix failing checks and push. If the version did not change and no tag exists, manually run the workflow on main.
2. If publication created a draft but failed before making it public, inspect that draft, its commit and both assets. Do not delete/replace a published release. An existing tag intentionally blocks automatic retry; complete the verified draft manually, or publish a new version.
3. If a release is already public, fix forward with a higher version. Never replace the APK under a published tag.

Action major-version tags follow the reference project's convention. Release secrets are available to trusted main workflow code: review changes to workflows/build scripts before merging. Repository branch protection and store-policy approval are separate from this pipeline.
