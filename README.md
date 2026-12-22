<img src="assets/icon.svg" width="64" height="64" alt="">

# Shitty Game App

A native Android minigame app built with Kotlin and Jetpack Compose Material 3. The hub offers 19 playable offline games, from the original `ant_art` prototype to Scene Fix, each with seeded procedural levels and generic vector/pixel presentation. The rules live in pure Kotlin modules with shared mechanics, deterministic generation, restore, and session replay.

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
./gradlew :game-core:test :level-generation:test :media:test :wfc:test :mechanics-grid:test :mechanics-drop:test :mechanics-merge:test :mechanics-transfer:test :mechanics-dispatch:test :mechanics-transport:test :rules-board:test :rules-flow:test :rules-action:test :session:test :verification:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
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

- `app/` — Minimal Android UI, lifecycle, and local persistence.
- `game-core/` — Pure Kotlin game state and rule implementations.
- `level-generation/` — Interchangeable seeded generators and grid physics.
- `media/` — Deterministic source-image quantization into configurable palettes.
- `wfc/` — Bounded wave-function-collapse engine.
- `mechanics-grid/`, `mechanics-drop/`, `mechanics-merge/` — Canonical grid, gravity, and merge mechanics composed by game policies.
- `mechanics-transfer/`, `mechanics-dispatch/`, `mechanics-transport/` — Atomic container transfer, active-slot lifecycle, and synchronous transport.
- `rules-board/`, `rules-flow/`, `rules-action/` — Typed game-mode controllers and generators.
- `session/` — Explicit game registry, sessions, restore, and progress integration.
- `verification/` — Independent black-box contract and seed-corpus tests.
- `docs/PROTOTYPE_API.md` — Contracts between the independently implemented modules.
- `docs/REFINEMENT_PLAN.md` — Delivered phases, current status, and known gaps.
- `docs/VERIFICATION.md` — Latest test totals and per-game emulator checks.
- `docs/reference/` — Gameplay observations from reference games.
- `docs/ASSET_REQUESTS.md` — Optional image-generation prompts; no assets are required for the prototype.
- `docs/MEDIA_API.md` and `docs/WFC_API.md` — Media conversion and WFC contracts.
- `gradle/libs.versions.toml` — canonical dependency and plugin versions.
- `.github/workflows/android.yml` — lint, unit tests, and debug build CI.
- `AGENTS.md` — project-specific agent conventions and verification commands.

## Agent skills and memory

The repository is registered with the shared `~/.agents/library`. The `infra-devops` and `testing` categories are enabled in `.agents/library.json`; `.agents`, `.claude`, `.codex`, and `.opencode` use committed symlinks rather than copies.

Project memory is indexed at `.agents/memory/MEMORY.md`. Search it with `aglib recall "<question>"` and save durable decisions with `aglib remember "<claim>" --type decision`.
