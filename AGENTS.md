# AGENTS.md

Android app (Kotlin, no AppCompat, only `androidx.core`) that receives the
standard "Add to calendar" intent (`ACTION_INSERT` / `ACTION_EDIT`,
`vnd.android.cursor.dir/event` and `vnd.android.cursor.item/event`), converts
the event into an `.ics` file and opens or shares it. Written for Nine, which
does not handle that intent; texts stay generic.

## Layout

| Path | Content |
| --- | --- |
| `app/src/main/java/app/calendarbridge/BridgeActivity.kt` | Receives the intent, lenient extras parsing, dialog (open, share), one cache directory per event |
| `app/src/main/java/app/calendarbridge/Ics.kt` | iCalendar builder (escaping, 75-octet folding, UTC, all-day dates at midnight UTC, safe RRULE), unit tested |
| `app/src/main/java/app/calendarbridge/Updates.kt` | Latest GitHub release lookup and version comparison, unit tested |
| `app/src/main/java/app/calendarbridge/MainActivity.kt` | Home screen: test intent, update check, GitHub link |
| `app/src/main/res/values*/strings.xml` | UI texts, English and French (`values-fr`, excluded from codespell) |
| `gradle/libs.versions.toml` | Version catalog; AGP 9 built-in Kotlin, its Kotlin Gradle plugin pinned on the buildscript classpath |
| `scripts/gradle.sh` | Gradle wrapper with the local SDK, or in the `ghcr.io/cirruslabs/android-sdk` container without one |
| `gradle.properties` | `appVersionName`, set by `scripts/release.sh`; `versionCode` is derived from it |
| `scripts/release.sh` | Sets the version, builds and verifies the signed release APK into `dist/` |

## Conventions

- Code, comments and commit messages in English; every UI text in
  `strings.xml`, translated in `values-fr`.
- Never change the package and application id `app.calendarbridge` nor the
  `FileProvider` authority `${applicationId}.files`.
- Keep the extras parsing lenient (`Bundle.get()` on purpose): apps send
  longs, ints or strings.
- Never commit a keystore or a password. Release signing reads
  `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`; without
  them `assembleRelease` builds an unsigned APK.
- `versionCode` = `major * 10000 + minor * 100 + patch`: minor and patch stay
  below 100.

## Commands

Tools come from `mise.toml` (no version younger than 7 days).

- `mise run install`, `mise run lint` (prek: codespell, yamllint,
  markdownlint, zizmor, committed, Android lint and unit tests),
  `mise run test` (`scripts/gradle.sh assembleDebug lint test`).
- `scripts/gradle.sh` uses `ANDROID_HOME` or `sdk.dir`, otherwise Podman or
  Docker with the image of `compileSdk`; keep its default tag in line.

## Releases

Conventional Commits are required (checked by `committed`). The `release` job
of the CI runs semantic-release on `main`: `scripts/release.sh` sets
`appVersionName`, builds the APK signed with the keystore of the
`KEYSTORE_BASE64` secret, and the GitHub release gets
`calendar-bridge-vX.Y.Z.apk`. The release commit carries `gradle.properties`
and `CHANGELOG.md`.
