# Security and privacy

## Design boundaries

- **Offline only.** The app has no `INTERNET` permission; CI fails if the release APK requests it.
- **Minimal permissions.** `POST_NOTIFICATIONS` (asked only when a reminder is turned on) plus
  WorkManager's `RECEIVE_BOOT_COMPLETED` and `WAKE_LOCK`. No storage, exact-alarm, contacts,
  calendar or location permission.
- **Data stays on the device.** Room database and preferences in app-private storage; Android
  cloud backup and device-to-device transfer are disabled for all of it.
- **Backups are explicit and validated.** Export and restore go through the Storage Access
  Framework. A backup is parsed strictly (size limit, UTF-8 only, unknown fields rejected, every
  value range-checked, references checked) before anything is replaced, and the replacement is a
  single database transaction. Exported backups are unencrypted; the app warns before every export.
- **No financial credentials.** The app never asks for bank credentials or card numbers and has no
  integration with banks or payment providers.
- **Exported components.** Only the launcher activity is exported. The time-change receiver and the
  WorkManager components are not exported; notification intents are immutable.

See [docs/privacy.md](docs/privacy.md) for details.

## Reporting a vulnerability

Please report security issues privately through
[GitHub Security Advisories](https://github.com/jahau/pocket-renewals/security/advisories/new)
rather than in a public issue.
