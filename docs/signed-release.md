# Signed release builds

CI builds an **unsigned** release APK (`app-release-unsigned.apk`). Signing happens on a machine
you control, with a key that is never part of this repository. Nothing here publishes to an app
store.

## 1. Create a key (once)

Keep the keystore **outside the repository** and back it up safely: an app update must be signed
with the same key, and a lost key cannot be recovered.

```console
keytool -genkeypair -v \
  -keystore ~/keys/pocket-renewals-release.jks \
  -alias pocket-renewals \
  -keyalg RSA -keysize 4096 -validity 10000
```

`.gitignore` ignores `*.jks`, `*.keystore` and `keystore.properties` as a safety net, but do not
rely on it: never put signing material in the working tree.

## 2. Provide the signing values to Gradle

`app/build.gradle.kts` reads four values, each from a Gradle property or an environment variable.
When `storeFile` is not set, the release build stays unsigned.

| Gradle property | Environment variable |
|---|---|
| `pocketRenewals.storeFile` | `POCKET_RENEWALS_STORE_FILE` |
| `pocketRenewals.storePassword` | `POCKET_RENEWALS_STORE_PASSWORD` |
| `pocketRenewals.keyAlias` | `POCKET_RENEWALS_KEY_ALIAS` |
| `pocketRenewals.keyPassword` | `POCKET_RENEWALS_KEY_PASSWORD` |

Either put them in your **user-level** `~/.gradle/gradle.properties` (never the project's
`gradle.properties`):

```properties
pocketRenewals.storeFile=/home/me/keys/pocket-renewals-release.jks
pocketRenewals.storePassword=...
pocketRenewals.keyAlias=pocket-renewals
pocketRenewals.keyPassword=...
```

or export the environment variables in the shell or CI secret store that runs the build. If you
sign in CI, store the keystore as a base64-encoded secret, decode it to a temporary file outside
the checkout, and delete it after the build; do not echo the values.

## 3. Build and verify

```console
./gradlew clean :app:assembleRelease
$ANDROID_HOME/build-tools/<version>/apksigner verify --verbose --print-certs \
  app/build/outputs/apk/release/app-release.apk
```

Check that `apksigner` reports `Verifies`, that the v2/v3 schemes are used, and that the
certificate digest is the one you expect. Record the SHA-256 certificate digest in the release
notes so that users and F-Droid can pin it.

Alternatively, build unsigned and sign afterwards:

```console
$ANDROID_HOME/build-tools/<version>/zipalign -p -f 4 app-release-unsigned.apk app-release-aligned.apk
$ANDROID_HOME/build-tools/<version>/apksigner sign --ks ~/keys/pocket-renewals-release.jks \
  --ks-key-alias pocket-renewals --out app-release.apk app-release-aligned.apk
```

## Reproducible builds and F-Droid

The build is set up to be reproducible: all versions are pinned in `gradle/libs.versions.toml`,
the Gradle wrapper verifies the distribution checksum, the dependency-metadata block is not
written into the APK (`dependenciesInfo`), and VCS information is left out (`vcsInfo`). F-Droid
can therefore rebuild the unsigned APK from a tag and, if the bytes match, ship it with the
developer's signature ("reproducible builds" mode). Building with the same JDK major version as CI
(21) helps. Reproducibility has not yet been verified with a second build environment.

Before tagging a release: update `versionCode`/`versionName` in `app/build.gradle.kts` and
`CHANGELOG.md`.
