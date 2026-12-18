# Dependency, licence and F-Droid review

Reviewed for the MVP (version 0.1.0, unreleased) on 2026-12-18. Pocket Renewals is MIT-licensed.
All versions are pinned in [`gradle/libs.versions.toml`](../gradle/libs.versions.toml).

## Shipped in the APK (`releaseRuntimeClasspath`)

| Library | Version | Licence |
|---|---|---|
| AndroidX: activity, annotation, arch-core, autofill, collection, concurrent-futures, core, customview, emoji2, graphics, interpolator, lifecycle, navigation, navigationevent, profileinstaller, savedstate, sqlite, startup, tracing, versionedparcelable, window | as resolved by the versions below | Apache-2.0 |
| AndroidX Compose BOM (ui, foundation, animation, runtime, material3, material-ripple, material-icons-core 1.7.8) | 2026.12.00 (ui 1.13.1, material3 1.5.0) | Apache-2.0 |
| androidx.navigation:navigation-compose | 2.10.2 | Apache-2.0 |
| androidx.room:room-runtime, room-ktx | 2.8.5 | Apache-2.0 |
| androidx.work:work-runtime, work-runtime-ktx | 2.12.0 | Apache-2.0 |
| org.jetbrains.kotlin:kotlin-stdlib | 2.5.0 | Apache-2.0 |
| org.jetbrains.kotlinx:kotlinx-coroutines-core, -android | 1.9.0 | Apache-2.0 |
| org.jetbrains.kotlinx:kotlinx-serialization-core, -json | 1.13.0 | Apache-2.0 |
| org.jetbrains:annotations | 23.0.0 | Apache-2.0 |
| org.jspecify:jspecify | 1.0.0 | Apache-2.0 |
| com.google.guava:listenablefuture | 1.0 (empty placeholder artefact) | Apache-2.0 |

All are Apache-2.0, which is compatible with distributing the app under MIT; none of them ships a
`NOTICE` file that would need to be reproduced. No Google Play Services, Firebase, analytics, ads,
crash-reporting or other proprietary library is included. Launcher, notification and tab icons are
drawn for this project; the other icons come from `material-icons-core` (Apache-2.0).

## Test only (not distributed)

| Library | Licence |
|---|---|
| junit:junit 4.13.2 (with org.hamcrest:hamcrest-core 1.3) | EPL-1.0 (Hamcrest: BSD-3-Clause) |
| org.jetbrains.kotlin:kotlin-test-junit | Apache-2.0 |
| org.robolectric:robolectric 4.18.1 and its android-all runtime jars | MIT; Android platform jars Apache-2.0 |
| io.github.takahirom.roborazzi 1.82.0 | Apache-2.0 |
| androidx.test core/ext-junit, compose ui-test, room-testing, work-testing | Apache-2.0 |
| kotlinx-coroutines-test 1.11.0 | Apache-2.0 |

Test libraries run only during the build and place no obligations on the app or its users.

## Build tooling

| Tool | Licence |
|---|---|
| Gradle 9.9.4 (wrapper; `gradle-wrapper.jar` is the official 9.9.4 jar, SHA-256 `621008af…cdaf8`) | Apache-2.0 |
| Android Gradle plugin 9.5.3 | Apache-2.0 |
| Kotlin Gradle plugin, Compose compiler and serialization plugins 2.5.0 | Apache-2.0 |
| KSP 2.3.16, Room Gradle plugin 2.8.5, Roborazzi Gradle plugin 1.82.0 | Apache-2.0 |
| GitHub Actions: actions/checkout, actions/setup-java, actions/upload-artifact, gradle/actions | MIT, pinned to commit SHAs |

The Android SDK platform and build tools are used under the Android SDK licence, as for every
Android app; F-Droid builds with its own SDK installation.

## F-Droid inclusion criteria

| Criterion | Status |
|---|---|
| Free licence for the app (MIT) | Yes. |
| All dependencies free software, available from Maven Central or Google's Maven repository | Yes, see above. Repositories are restricted to `google()` (AndroidX and Android tooling groups only) and `mavenCentral()`. |
| No proprietary libraries (Play Services, Firebase, Crashlytics, proprietary analytics or ads) | None. |
| Buildable from source with Gradle, no prebuilt binaries in the repository | Only `gradle/wrapper/gradle-wrapper.jar`, which F-Droid handles (it uses its own Gradle). |
| No tracking, no network | The app has no `INTERNET` permission. |
| `dependenciesInfo` block (encrypted with a Google key) | Disabled for APK and bundle. |
| Reproducible-build friendly | Pinned versions, wrapper checksum, no VCS info in the APK; not yet verified with an independent rebuild. |
| Anti-features | None expected. |
| Metadata | `fastlane/metadata/android/{en-US,fi-FI}` contains title and descriptions in the structure F-Droid reads. |

Not done yet: a tagged, signed release and an F-Droid metadata merge request (both need a human
decision).

## Re-checking

```console
./gradlew :app:dependencies --configuration releaseRuntimeClasspath
./gradlew :app:dependencies --configuration debugUnitTestRuntimeClasspath
```

Update this page whenever a dependency is added or a major version changes.
