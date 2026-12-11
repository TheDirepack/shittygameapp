# shittygameapp agent guide

Native Android app. Keep the implementation in Kotlin and Jetpack Compose Material 3; do not introduce a second UI stack or a cross-platform shell.

## Project context

- Read `.agents/memory/MEMORY.md` before changing established decisions.
- Application ID and root package: `com.thedirepack.shittygameapp`.
- Compile SDK: 37.2 (required by the current Compose BOM). Target SDK: 36. Minimum SDK: 26.
- AGP 9 built-in Kotlin is enabled; do not add `org.jetbrains.kotlin.android`.
- Dependency and plugin versions belong in `gradle/libs.versions.toml`.

## Scope and verification

Keep the frontend minimal until the user supplies the project plan. Do not create placeholder backend modules, tests, or gameplay systems.

Verify the starter shell with:

```bash
./gradlew lintDebug assembleDebug
```

## Subagents

For delegated work, prefer `nvidia/thinkingmachines/inkling-2-small` and `nvidia/z-ai/glm-5.3-flash` through the NVIDIA provider.

## Agent library and memory

`.agents`, `.claude`, `.codex`, and `.opencode` contain committed symlinks into the shared agent library. Do not replace them with copied skills or edit generated `compiled` directories. This project loads the `infra-devops` and `testing` skill categories through `.agents/library.json`.

Store durable project decisions and verified facts with `aglib remember "<claim>" --type <type>`. Use `aglib recall "<question>"` before reopening an earlier decision. Commit changes to the agent configuration and project memory index with the related project work.
