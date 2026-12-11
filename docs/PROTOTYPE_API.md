# Prototype implementation contracts

The prototype is one offline `ant_art` game with unlimited seeded levels. All production modules use the immutable API types under `game-core/src/main/java/com/thedirepack/shittygameapp/core/`. Keep each implementation in the named file; do not merge unrelated capabilities into a large file.

## Module ownership

- `game-core`: state transitions, source access, work, outcomes, and witness replay tests. No Android or generation dependencies.
- `level-generation`: interchangeable procedural art strategies, shared level construction, and basic grid physics. Depends only on `game-core`.
- `app`: Compose presentation, lifecycle, strategy selection, and local persistence. No game-rule reimplementation in the UI.

## Required concrete implementations

### game-core

- `com.thedirepack.shittygameapp.core.AntArtGame`
  - Constructors: `AntArtGame(levelSpec: LevelSpec)` and `AntArtGame(levelSpec: LevelSpec, restoredState: GameState)` (a default optional constructor parameter is also acceptable).
  - Implements `AntArtController` with immutable `state` snapshots.
- Keep target exposure, outcome evaluation, and other real helper logic in separate files rather than putting everything in `AntArtGame.kt`.

### level-generation

Concrete classes use the `com.thedirepack.shittygameapp.levelgen` package.

- `SymmetricArtGenerator()` implements `LevelGenerator`; `id = "symmetric"`, `version = 1`. Produce seeded, horizontally symmetric generic pixel art.
- `FallingArtGenerator()` implements `LevelGenerator`; `id = "falling"`, `version = 1`. Produce seeded scattered art, then settle it using the physics implementation.
- `FallingPixelPhysics()` implements `GridPhysics`; `id = "falling-pixels"`. Basic deterministic falling/settling, conserving every color and preventing overlap. Lateral/diagonal settling is optional and must also be deterministic.
- `LevelSeeds.forLevel(baseSeed: Long, levelIndex: Int): Long` provides stable, distinct level seeds.
- Shared quota/source/witness construction belongs in its own file, not duplicated in both strategies.

### app

- Instantiate both generators through the `LevelGenerator` interface and allow switching strategies by ID.
- Use `LevelSeeds.forLevel` for an unbounded level index. A completed level advances to the next generated level; no finite level list or authored levels.
- Draw the grid and sources with simple Compose shapes/vector-like geometry and one generic palette. No per-game bitmap assets.
- Save the current `GameSnapshot` locally, including active jobs and target removals. Restore by regenerating the level from generator ID/version/seed and constructing `AntArtGame(levelSpec, restoredState)`.
- Keep JSON codecs, storage, view state, and UI components in separate files. `org.json` and `SharedPreferences` are acceptable; no network or database is needed.

## Controller behavior

1. Only the first queued source is accessible. `dispatch(sourceId)` rejects any other source with `SOURCE_INACCESSIBLE`.
2. Reject dispatch after a terminal outcome or when all active slots are occupied. Rejection must leave the complete state unchanged. When multiple conditions apply, precedence is `GAME_FINISHED`, then `SLOTS_FULL`, then `SOURCE_INACCESSIBLE`.
3. Accepted dispatch atomically moves the first queued source into an active job. A source exists in exactly one place. Outcomes are evaluated after every accepted dispatch and every step.
4. `step()` visits active jobs in stable job-list order. For each job, find the first currently exposed matching target pixel in row-major order, remove exactly one pixel, and decrement that job's quota. Recompute exposure after every removal so two jobs cannot consume the same pixel.
5. Exposure is four-neighbor adjacency to empty/outside space. Removed pixels are null. A completed job is removed immediately.
6. Return every removal in `StepResult` for presentation. A step with no eligible work returns no removals and does not mutate target, jobs, sources, or RNG.
7. Win only when the target is empty and no queued sources or active jobs remain. Win takes precedence over loss in the same step.
8. Lose only when no win exists, no legal dispatch exists, and no active job can currently do work. A full slot area with pending work is not a loss. A no-op step alone is not proof of loss.
9. Restoring a snapshot must preserve the exact future behavior and retain the supplied `GameState` verbatim, including a terminal outcome; do not re-derive its outcome during construction. Generator output contains no hidden runtime RNG.

## Generator behavior

- The same `(generator ID, version, seed, config)` must return an identical `LevelSpec`.
- `fullArt` must contain a nontrivial number of pixels and use only palette IDs `1..config.colorCount`.
- Initial per-color source quotas sum exactly to the per-color target mass. `maxQuota` bounds each source quota.
- Sources are ordered front-to-back and have stable unique IDs.
- Construct a legal target removal sequence, derive source quotas/order from it, and emit a witness of `Dispatch` plus enough `Work` steps to clear each job sequentially. Shuffling sources after deriving the witness is not allowed.
- The witness must win by replaying `AntArtGame.dispatch` and `AntArtGame.step` without bypassing slots, access, quotas, or exposure. A generated level that clears without player dispatch is invalid.
- Generators must return within bounded work and must not loop indefinitely retrying random layouts.
- Strategy modules should test determinism, mass/quotas, config bounds, and witness replay for at least 100 seeds per strategy. Core tests should cover rejection atomicity, exposure, contention, slot lifecycle, terminal states, and restore.

## Basic physics boundary

Physics is only a reusable level-art generation strategy in this prototype. It is deterministic grid settling, not a rigid-body engine and not part of authoritative ant-art runtime rules. Keep it interchangeable through `GridPhysics` so sand/material games can build on it later.
