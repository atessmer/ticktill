# Countdown

Countdown is an Android app for creating countdowns with optional skipped weekdays and date ranges. It shows wall clock and active time remaining, and includes a configurable home screen widget.

## Requirements

- Android SDK with API 37.2 installed
- JDK 17

The Android SDK location can be set through `ANDROID_HOME` or a local `local.properties` file. The latter is ignored by Git.
The Gradle wrapper downloads and uses Gradle 9.6.0 automatically.

## Build

From the repository root, run:

```sh
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

The APKs are written to:

- Debug: `app/build/outputs/apk/debug/app-debug.apk`
- Release: `app/build/outputs/apk/release/app-release-unsigned.apk`

The release build is unsigned. Configure release signing before distributing it.
