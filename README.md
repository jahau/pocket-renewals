# Pocket Renewals

[![CI](https://github.com/jahau/pocket-renewals/actions/workflows/ci.yml/badge.svg)](https://github.com/jahau/pocket-renewals/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/jahau/pocket-renewals)](https://github.com/jahau/pocket-renewals/releases)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)

An offline Android app (Kotlin, Jetpack Compose, Room, WorkManager) for keeping track of personal
subscriptions, memberships and other recurring payments: when they renew, what they cost per month
and per year, and a reminder before the next payment. Everything stays on the phone.

| Subscriptions | Calendar | Spending | Edit |
|---|---|---|---|
| ![List of subscriptions with next renewal dates](docs/screenshots/subscriptions.png) | ![Month calendar with renewal days marked](docs/screenshots/calendar.png) | ![Monthly, yearly and average spending per currency](docs/screenshots/summary.png) | ![Edit form of a subscription](docs/screenshots/edit.png) |

Dark theme and Finnish: [dark](docs/screenshots/subscriptions-dark.png),
[Finnish](docs/screenshots/subscriptions-fi.png). The screenshots are rendered from the app's real
Compose screens with synthetic sample data (Robolectric and Roborazzi, see
[Screenshots](#screenshots)).

## Features

- **Subscriptions and memberships** with a price, currency, renewal date, optional end date,
  category, notes and an active/paused switch.
- **Monthly, yearly and custom intervals**: every N days, weeks, months or years.
- **Correct calendar maths.** A renewal on 31 January falls on 28 February (29 in leap years) and
  on 31 March again; a yearly renewal on 29 February falls on 28 February in common years. Every
  date is computed from the original date, so it never drifts. See
  [docs/recurrence.md](docs/recurrence.md).
- **Upcoming renewal calendar** with a month view, the renewals of each day and the month total.
- **Spending summaries**: what is due in a month and in a year, and the average cost per month.
- **Multiple currencies, never converted.** Totals are shown per currency; the app has no exchange
  rates and does not add euros to dollars.
- **Reminders** a configurable number of days before a renewal, at a time of day you choose.
- **Categories and search** over names, notes and categories.
- **JSON backup and restore** through the system file picker, with a schema version and full
  validation before anything is replaced. See [docs/backup-format.md](docs/backup-format.md).
- **English and Finnish**, light and dark theme (or follow the system).

## Privacy

- No account, no registration, no bank credentials, no bank connections.
- **No network access at all**: the app does not request the `INTERNET` permission.
- No ads, analytics, crash reporting or telemetry, and no Google Play Services.
- Android cloud backup and device-to-device transfer are turned off for the app's data
  (`allowBackup="false"` plus data-extraction rules that exclude everything): subscription data is
  personal financial information and should not leave the phone without you deciding so.
- **Backups you export contain personal financial information** (names, prices, dates, notes) in
  plain, unencrypted JSON. The app shows this warning before every export. Store backup files
  where only you can read them.

Details: [docs/privacy.md](docs/privacy.md).

### Permissions

| Permission | Why |
|---|---|
| `POST_NOTIFICATIONS` | Reminder notifications. A runtime permission on Android 13+, asked only when you turn on a reminder. |
| `RECEIVE_BOOT_COMPLETED`, `WAKE_LOCK` | Declared by WorkManager so scheduled reminders survive a reboot and can finish their work. |

`ACCESS_NETWORK_STATE` and `FOREGROUND_SERVICE`, which WorkManager would add, are removed from the
merged manifest because the app uses neither network constraints nor foreground work. No storage
permission is needed: backups use the Storage Access Framework. CI fails if the release APK asks
for `INTERNET`, network state, storage or exact-alarm permissions.

## Reminders and their limits

Reminders are scheduled with WorkManager, the supported Android API for deferrable background
work. The app keeps at most one pending job: it wakes up at the next reminder time, posts every
reminder that has become due since the previous run and schedules the next run. WorkManager keeps
the job across reboots and app updates; the schedule is also recalculated when you edit a record,
change the reminder time, open the app, or when the time zone or clock changes.

What this means in practice:

- **Reminders can be late, never early.** Android batches background work in Doze and app standby,
  so a 9:00 reminder may arrive later in the morning, or when you next pick up the phone.
- **Exact alarms are not used.** `SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM` are reserved for
  alarm-clock and calendar apps and would add a permission; a renewal reminder does not need
  minute precision.
- **Manufacturer battery savers** (aggressive task killers on some phones) can postpone or drop
  background work. If reminders do not arrive, allow the app to run in the background in the
  phone's battery settings.
- **Force-stopping the app** cancels its scheduled work until you open it again.
- **Notifications must be allowed.** On Android 13+ you grant `POST_NOTIFICATIONS` when you turn
  on the first reminder; Settings shows whether notifications are currently allowed.
- A late run still delivers reminders for renewals that are today or later. Reminders whose
  renewal date has already passed are skipped, and reminders whose time had already passed when
  you saved the record are not sent retroactively.

Always check renewals that matter in the calendar too.

## Install

[Release v0.1.0](https://github.com/jahau/pocket-renewals/releases/tag/v0.1.0) is source only:
no APK is attached yet, because an installable APK has to be signed with the release key, and
the app is not in an app store. Build an APK from source (below) and install it with
`adb install`. Release signing is documented in [docs/signed-release.md](docs/signed-release.md);
the [release notes](docs/release-notes/v0.1.0.md) list what the release contains and its limits.

Requires Android 8.0 (API 26) or later.

## Build from source

Requirements: JDK 17 or later (CI uses 21) and the Android SDK with the platform for API 37.2
(the Android Gradle plugin downloads missing SDK packages when the licences are accepted). The
Gradle wrapper downloads Gradle 9.9.4 and verifies its SHA-256 checksum.

```console
git clone https://github.com/jahau/pocket-renewals.git
cd pocket-renewals
./gradlew :core:test :app:testDebugUnitTest   # all tests, on the JVM (no emulator needed)
./gradlew :app:lintDebug                      # Android lint, warnings are errors
./gradlew :app:assembleDebug                  # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:assembleRelease                # unsigned app-release-unsigned.apk unless signing is configured
```

On Windows use `gradlew.bat`. Point Gradle at the SDK with `ANDROID_HOME` or a `local.properties`
file (`sdk.dir=...`, not committed).

The debug build has the application id `io.github.jahau.pocketrenewals.debug`, so it can be
installed next to a release build.

### Screenshots

`docs/screenshots` is produced by `ScreenshotTest`, which renders the real screens with the
synthetic data in `TestData` on Robolectric's native graphics:

```console
./gradlew :app:recordRoborazziDebug
```

## Project layout

| Path | Contents |
|---|---|
| `core/` | Pure Kotlin/JVM module without Android dependencies: recurrence rules, money and currency handling, spending summaries, reminder planning and the backup format, with exhaustive unit tests. |
| `app/src/main/kotlin/.../data` | Room database, entities, DAOs, repository and settings. |
| `app/src/main/kotlin/.../reminders` | WorkManager scheduling, the reminder worker, notifications and the time-change receiver. |
| `app/src/main/kotlin/.../backup` | Storage Access Framework export and restore. |
| `app/src/main/kotlin/.../ui` | Compose screens and view models. |
| `app/schemas/` | Exported Room schemas, one JSON file per database version (committed). |

## Testing

- `core`: recurrence (month ends, leap years, custom intervals, brute-force cross-checks), money
  parsing and rounding, per-currency totals, reminder planning across DST gaps, overlaps and time
  zones, backup round trip, golden file and validation errors.
- `app` (Robolectric on the JVM): Room repository, backup restore round trip, Room migration test
  setup from schema version 1, WorkManager scheduling and notification delivery, Compose UI tests
  of the list, edit and settings screens, and the screenshot rendering.

There are no instrumented (emulator) tests yet; everything runs on the JVM locally and in CI.

## Alternatives

- Subz on F-Droid: an open-source subscription tracker; its last update on F-Droid was in 2021.
- WallosMobile: a mobile app for Wallos, which needs a self-hosted Wallos server.
- Several closed-source subscription trackers on Google Play.

Pocket Renewals aims at a small, offline-only, permission-light app with correct date handling,
per-currency totals and an open backup format.

## Contributing and security

See [CONTRIBUTING.md](CONTRIBUTING.md) and [SECURITY.md](SECURITY.md). Dependencies and their
licences, and the F-Droid assessment, are in [docs/license-review.md](docs/license-review.md).

## Licence

MIT, see [LICENSE](LICENSE).
