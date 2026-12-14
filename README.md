# Countdown

Countdown is an Android app for creating countdowns with optional skipped weekdays and date ranges. It shows wall clock and active time remaining, and includes a configurable home screen widget.

## Requirements

- Android SDK with API 35 installed
- JDK 17
- Gradle 8.10.2 or a compatible Gradle 8.x release

The Android SDK location can be set through `ANDROID_HOME` or a local `local.properties` file. The latter is ignored by Git.

## Build

From the repository root, run:

```sh
gradle :app:assembleDebug
gradle :app:assembleRelease
```

The APKs are written to:

- Debug: `app/build/outputs/apk/debug/app-debug.apk`
- Release: `app/build/outputs/apk/release/app-release-unsigned.apk`

The release build is unsigned. Configure release signing before distributing it.
