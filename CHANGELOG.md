# Changelog

All notable changes are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and versions follow
[Semantic Versioning](https://semver.org/). The backup file has its own `schemaVersion`; see
[docs/backup-format.md](docs/backup-format.md).

## [Unreleased]

## [0.1.0] - 2026-12-18

First release. Source only: no APK is attached; see
[docs/release-notes/v0.1.0.md](docs/release-notes/v0.1.0.md).

### Added

- First version of the app: subscription and membership records with
  price, ISO 4217 currency, monthly, yearly or custom (days, weeks, months, years) intervals,
  renewal and end dates, categories, notes and a paused state.
- `core` module without Android dependencies: anchor-based recurrence with month-end and leap-year
  handling, integer minor-unit money with a fixed per-currency minor-unit table and strict input
  parsing, per-currency spending totals and half-even averages, DST- and time-zone-aware reminder
  planning, and the version 1 JSON backup format with strict validation.
- Subscriptions list with search and category filter, month calendar of renewals, spending summary
  (month, year, average per month, per currency), edit screen and settings.
- Reminder notifications through WorkManager, configurable days before and time of day, with
  rescheduling on data, setting, time-zone and clock changes.
- JSON backup and restore through the Storage Access Framework, with a personal-data warning
  before export and a confirmation before replacing data.
- English and Finnish, light and dark theme.
- Room database version 1 with the exported schema and a migration test setup.
- Robolectric, Compose UI and screenshot tests; GitHub Actions CI with lint, tests, debug and
  unsigned release builds and an aggregate `ci` check.
- Documentation: privacy, recurrence and money rules, backup format, signed-release guidance and a
  dependency, licence and F-Droid review.

[Unreleased]: https://github.com/jahau/pocket-renewals/compare/v0.1.0...HEAD
[0.1.0]: https://github.com/jahau/pocket-renewals/releases/tag/v0.1.0
