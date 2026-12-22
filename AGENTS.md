# shittygameapp agent guide

Native Android app. Keep the implementation in Kotlin and Jetpack Compose Material 3; do not introduce a second UI stack or a cross-platform shell.

## Project context

- Read `.agents/memory/MEMORY.md` before changing established decisions.
- Application ID and root package: `com.thedirepack.shittygameapp`.
- Compile SDK: 37.2 (required by the current Compose BOM). Target SDK: 36. Minimum SDK: 26.
- AGP 9 built-in Kotlin is enabled; do not add `org.jetbrains.kotlin.android`.
- Dependency and plugin versions belong in `gradle/libs.versions.toml`.

## Scope and verification

Keep the frontend minimal. Put deterministic game rules and generation in pure Kotlin modules, with one capability per file and interchangeable strategies behind the contracts in `docs/PROTOTYPE_API.md`. Canonical mechanics are shared: `docs/MECHANICS_API.md` owns grid/drop/merge and transfer/dispatch/transport boundaries, and game modes provide only policies and composition. `docs/GAME_MODES.md` and `docs/SESSION_API.md` define mode and registry contracts. Do not create duplicate private implementations of a shared mechanic or placeholder menu entries.

Verify the prototype with:

```bash
./gradlew :game-core:test :level-generation:test :media:test :wfc:test :mechanics-grid:test :mechanics-drop:test :mechanics-merge:test :mechanics-transfer:test :mechanics-dispatch:test :mechanics-transport:test :rules-board:test :rules-flow:test :rules-action:test :session:test :verification:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

## Subagents

For delegated work, prefer `nvidia/thinkingmachines/inkling-2-small` and `nvidia/z-ai/glm-5.3-flash` through the NVIDIA provider.

## Agent library and memory

`.agents`, `.claude`, `.codex`, and `.opencode` contain committed symlinks into the shared agent library. Do not replace them with copied skills or edit generated `compiled` directories. This project loads the `infra-devops` and `testing` skill categories through `.agents/library.json`.

Store durable project decisions and verified facts with `aglib remember "<claim>" --type <type>`. Use `aglib recall "<question>"` before reopening an earlier decision. Commit changes to the agent configuration and project memory index with the related project work.
