# Calendar Bridge

[![CI](https://github.com/Aohzan/calendar-intent-bridge/actions/workflows/ci.yml/badge.svg)](https://github.com/Aohzan/calendar-intent-bridge/actions/workflows/ci.yml)

Small Android app that adds the "Add to calendar" button of other apps to
calendar apps that do not support it.

Apps such as SNCF Connect or Doctolib add events with Android's standard
calendar intent (`ACTION_INSERT` / `ACTION_EDIT` on `vnd.android.cursor.*/event`).
Some calendar apps do not handle that intent, so the button does nothing useful
with them. Calendar Bridge receives the intent, converts the event into an
iCalendar (`.ics`) file and hands that file over to any app that can read it.

It was written for Nine (Exchange client), which
does not handle the calendar intent, but it works with any calendar app that
opens `.ics` files, or any app that can receive them (email, messaging).

## Installation

1. Download `calendar-bridge-vX.Y.Z.apk` from the
   [latest release](https://github.com/Aohzan/calendar-intent-bridge/releases/latest).
2. Open it on the phone and allow your browser or file manager to install apps
   if Android asks.

Later updates: **Check for updates** in the app downloads the latest APK from
the GitHub releases.

## Usage

1. In SNCF Connect, Doctolib or any other app, tap "Add to calendar".
2. Pick **Add as .ics file** (Calendar Bridge).
3. Choose:
   - **Open in calendar**: opens the `.ics` file in the app that handles
     `text/calendar` (your calendar app, if it supports it);
   - **Share…**: sends the file to any app, for example an email to yourself
     that your calendar app shows as an invitation.

The app's home screen has a **Test with a sample event** button that sends the
same intent as those apps. The app is available in English and French, following
the phone's language.

## How it works

- `BridgeActivity` declares the `INSERT` / `EDIT` intent filter for calendar
  events, reads the extras leniently (each app sends longs, ints or strings)
  and shows the dialog.
- `Ics` builds an RFC 5545 file: escaped text, lines folded at 75 octets
  without splitting UTF-8 characters, times in UTC, all-day events as dates.
- The file is written to the app cache and shared through a `FileProvider`.
- The only network access is the update check against the GitHub API.

## Limitations

- Calendar Bridge does not write to any calendar: the result depends on how
  the target app imports `.ics` files.
- Editing an existing event (`ACTION_EDIT` with only the event URI) is not
  supported.
- Only one event per intent; attendees, reminders and time zones other than
  UTC are not transferred.

## Development

Requirements: JDK 17 and either the Android SDK (`ANDROID_HOME`, see
`mise.local.toml.example`) or Podman/Docker; tools come from `mise.toml`.

```sh
mise run install   # semantic-release tooling and git hooks
mise run lint      # prek: YAML, Markdown, spelling, workflows, commit messages, Android lint and tests
mise run test      # debug APK, Android lint and unit tests (scripts/gradle.sh)
```

Releases are automatic: merging Conventional Commits to `main` runs
semantic-release, which sets the version, builds the signed APK and publishes
it in a GitHub release.

## License

[GNU Affero General Public License v3.0](LICENSE).
