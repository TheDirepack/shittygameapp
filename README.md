<img src="assets/icon.svg" width="64" height="64" alt="">

# Shitty Game App

A native Android game app built with Kotlin and Jetpack Compose Material 3.

## Getting started

### Prerequisites

- A full JDK 17 or newer (including `javac`, not just a Java runtime). Gradle 9.9.4 supports JDK 17–27.
- Android SDK Platform 37.2 and Build Tools 36.0.0.
- Android Studio, or the Android command-line tools with `adb` for device installs.

Set `ANDROID_HOME` to your SDK directory, or create the ignored `local.properties` file:

```properties
sdk.dir=/absolute/path/to/Android/Sdk
```

No application secrets or `.env` file are required.

### Build and verify

```bash
./gradlew lintDebug assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

### Run on a device

Enable USB debugging on an Android 8.0+ device (API 26), connect it, then run:

```bash
adb devices
./gradlew installDebug
adb shell am start -n com.thedirepack.shittygameapp/.MainActivity
```

## Project layout

- `app/` — Android application and resources.
- `gradle/libs.versions.toml` — canonical dependency and plugin versions.
- `.github/workflows/android.yml` — lint and debug build CI.
- `AGENTS.md` — project-specific agent conventions and verification commands.

## Agent skills and memory

The repository is registered with the shared `~/.agents/library`. The `infra-devops` and `testing` categories are enabled in `.agents/library.json`; `.agents`, `.claude`, `.codex`, and `.opencode` use committed symlinks rather than copies.

Project memory is indexed at `.agents/memory/MEMORY.md`. Search it with `aglib recall "<question>"` and save durable decisions with `aglib remember "<claim>" --type decision`.
