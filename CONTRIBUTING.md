# Contributing

Thanks for helping. Issues and pull requests are welcome.

## Ground rules

- **Offline and private.** Do not add the `INTERNET` permission, analytics, crash reporting, ads,
  Google Play Services, Firebase or any other proprietary or network library. New permissions need
  a reason in the pull request and an entry in the README permission table.
- **Keep the layers apart.** Date, money, summary, reminder-planning and backup rules belong in
  `core` (pure Kotlin, no Android imports) with unit tests. `app` holds persistence (Room),
  scheduling (WorkManager) and UI (Compose) only.
- **Dates are `LocalDate`, money is `Long` minor units.** Never use `Double` or `Float` for money
  and never add amounts of different currencies. Compute renewals from the anchor
  (`Recurrence.occurrence`), never from the previous renewal.
- **Database changes need a migration.** Bump `AppDatabase.VERSION`, add a `Migration` to
  `AppDatabase.MIGRATIONS`, commit the new schema file that the build writes to `app/schemas/`, and
  extend `MigrationTest` with rows in the old schema. Destructive fallback is not allowed: the
  database is the user's only copy.
- **Backup format changes** follow [docs/backup-format.md](docs/backup-format.md): new fields mean a
  new `schemaVersion`, and older files must keep restoring.
- **Translations.** Every string exists in `values/strings.xml` (English) and
  `values-fi/strings.xml` (Finnish).
- **Dependencies.** Free software from Maven Central or Google's Maven repository only, pinned in
  `gradle/libs.versions.toml`; update [docs/license-review.md](docs/license-review.md).

## Development

Requires JDK 17+ (CI uses 21) and the Android SDK (see the README).

```console
./gradlew :core:test :app:testDebugUnitTest   # unit, Robolectric and Compose UI tests
./gradlew :app:lintDebug                      # warnings are errors
./gradlew :app:assembleDebug :app:assembleRelease
./gradlew :app:recordRoborazziDebug           # after UI changes: re-render docs/screenshots
```

All tests run on the JVM; no emulator is needed.

## Commits and pull requests

Small, focused commits with a conventional prefix (`feat:`, `fix:`, `docs:`, `test:`, `build:`,
`ci:`). Update `CHANGELOG.md` under `[Unreleased]`. CI must pass.

By contributing you agree that your contribution is licensed under the [MIT licence](LICENSE).
