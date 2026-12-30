# TickTill

TickTill is an Android app for creating countdowns with optional skipped weekdays and date ranges. It shows wall clock and active time remaining, and includes a configurable home screen widget.

## Requirements

- Android SDK with API 37.2 installed
- JDK 17

The Android SDK location can be set through `ANDROID_HOME` or a local `local.properties` file. The latter is ignored by Git.
The Gradle wrapper downloads and uses Gradle 9.6.0 automatically.

## Build

From the repository root, run:

```sh
# Debug APK
./gradlew :app:assembleDebug

# Release AAB for publishing to Play Store
printf "Keystore password: " && read -s ANDROID_KEYSTORE_PASS && echo "" && ANDROID_KEYSTORE_PASS="$ANDROID_KEYSTORE_PASS" ./gradlew :app:bundleRelease; unset ANDROID_KEYSTORE_PASS
```

The APKs are written to:

- Debug: `app/build/outputs/apk/debug/app-debug.apk`
- Release: `app/build/outputs/bundle/release/app-release.aab`

## Versioning

`versionName` uses the format `<major>.<minor>.<patch>`, with each component represented by three digits when forming `versionCode`. `versionCode` is the concatenation of the three components with leading zeros removed. For example, `versionName` `0.1.0` corresponds to `versionCode` `1000`.

Keep `versionCode` and `versionName` in sync when updating the app version.
