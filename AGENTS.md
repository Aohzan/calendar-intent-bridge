# AGENTS.md

Android app (Kotlin, no AppCompat, only `androidx.core`) that receives the
standard "Add to calendar" intent (`ACTION_INSERT` / `ACTION_EDIT`,
`vnd.android.cursor.dir/event` and `vnd.android.cursor.item/event`), converts
the event into an `.ics` file and opens or shares it. Written for Nine, which
does not handle that intent; texts stay generic.

## Layout

| Path | Content |
| --- | --- |
| `app/src/main/java/app/calendarbridge/BridgeActivity.kt` | Receives the intent, lenient extras parsing, dialog (open, share) |
| `app/src/main/java/app/calendarbridge/Ics.kt` | iCalendar builder (escaping, 75-octet folding, UTC, all-day dates), unit tested |
| `app/src/main/java/app/calendarbridge/Updates.kt` | Latest GitHub release lookup and version comparison, unit tested |
| `app/src/main/java/app/calendarbridge/MainActivity.kt` | Home screen: test intent, update check, GitHub link |
| `gradle/libs.versions.toml` | Version catalog |
| `gradle.properties` | `appVersionName`, set by `scripts/release.sh`; `versionCode` is derived from it |
| `scripts/release.sh` | Sets the version, builds and verifies the signed release APK into `dist/` |

## Conventions

- Code, comments and commit messages in English.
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
  markdownlint, zizmor, committed), `./gradlew assembleDebug lint test`.
- Without a local Android SDK, run Gradle in a container:
  `podman run --rm --userns=keep-id -v "$PWD:/work:Z" -w /work ghcr.io/cirruslabs/android-sdk:34 ./gradlew assembleDebug lint test`.

## Releases

Conventional Commits are required (checked by `committed`). The `release` job
of the CI runs semantic-release on `main`: `scripts/release.sh` sets
`appVersionName`, builds the APK signed with the keystore of the
`KEYSTORE_BASE64` secret, and the GitHub release gets
`calendar-bridge-vX.Y.Z.apk`. The release commit carries `gradle.properties`
and `CHANGELOG.md`.
