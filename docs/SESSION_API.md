# Registry, session, and progress contract

The `session` module integrates completed game modes without forcing their state or action types into a universal schema. It uses the generic contracts in `game-core`.

Required implementations after the mode agents land:

- `DefaultGameRegistry`: explicit bindings only, no dynamic discovery or menu stubs. Every registered game must have a working mode and generator. Duplicate IDs and missing dependencies fail at registration.
- `DefaultModeSession`: owns one controller and creates a `ModeSnapshot` containing all metadata needed to regenerate and restore it.
- `DefaultSessionFactory`: derives deterministic seeds when none are supplied, rejects generator/rules/version mismatches, and restores through `GameMode.create(level, restoredState)`.
- `AntArtMode` and `AntArtLevelGeneratorAdapter`: adapt the existing ant-art controller and `LevelSpec` generator to the generic mode contracts without changing their semantics.
- `WitnessReplayer`: replays `GameWitnessStep.Action` and `Work` through the real controller, rejects illegal actions, and returns a `WitnessReport`; finite puzzle witnesses must end `WON`.
- `InMemoryProgressStore`: starts progress per game and applies completion IDs idempotently. It is the test/default adapter, not a second persistent storage path.
- `StandardGameRegistry`: one canonical assembly of all completed modes, including the ant-art adapter. No catalog/research entries may be registered as placeholders.

Tests must prove registry lookup, deterministic session seeds, version mismatch rejection, exact snapshot/restore, ant-art adaptation, witness success/failure reporting, and idempotent completion. Add cross-mode witness tests for every registered finite game once its package lands. Keep serialization game-specific through `ModeStateCodec`; do not serialize arbitrary controller graphs.

## Programmatic difficulty ranking and simulation-verified generation

Difficulty is measured, not guessed. `game-core` owns the contracts, `level-generation` owns the generators, and `session` (`ModeDifficultyEvaluators`) owns the per-mode wiring the app uses.

- `DifficultyCurve` (`SawtoothDifficultyCurve`, `MonotonicDifficultyCurve`): maps `levelIndex` to a target normalized difficulty in `0.0..1.0`.
- `WitnessDifficultyEvaluator`: combines normalized witness action count, witness work steps, mode-specific `stateComplexity`, and an optional simulation term into `DifficultyMetrics` (score, `DifficultyTier`, tags). Without a simulator it is exactly the witness-plus-complexity form.
  - `WitnessDifficultyEvaluator.slackMetric` inverts survival for endless modes: a level where the simulation dies immediately is hard, a level it plays deep is easy.
- `LevelSimulator` (`game-core`): actually plays one `GameLevel` and returns a `LevelSimulationReport` (outcome, found script, nodes visited, whether the search was exhausted).
  - `WitnessSimulator`: the canonical witness replay, used as the solvability proof for every finite mode.
  - `BoundedActionSearch` + `LevelSearchSpace`: deterministic bounded breadth-first search that finds a winning script or proves a dead end within a node budget; a `BUDGET_EXHAUSTED` report proves nothing.
  - `GreedyPolicySimulator`: a mode-owned deterministic policy plays the level; endless modes (`merge_drop`, `shape_board`) use it to report survival depth, terminal outcome and simulated score.
- `RankedLevelGenerator` (`level-generation`): generates a bounded candidate pool and selects the level whose evaluated difficulty best matches the curve for `(seed, levelIndex)`, deterministically.
- `VerifiedLevelGenerator` (`level-generation`): decorator that only emits levels its simulator proves playable — `SolvabilityRequirement.WinRequired` for finite modes, `SolvabilityRequirement.SurviveSteps` for endless ones — retrying bounded candidates on independent seeds and failing loudly rather than shipping an unplayable level.
- Mode-owned solvers (`MergeDropSolver` in `rules-board`, `ShapeBoardPlacer` in `rules-board`) own only the policy and legality surfacing; the shared search/simulator own traversal, budget and reporting.

Tests (`game-core` simulation suite, `level-generation` `VerifiedLevelGeneratorTest`, `session` `DifficultyRankingVerificationTest`) must prove: search finds shortest wins and proves dead ends, a truncated search proves nothing, witness replay wins every finite mode, endless levels survive their solver, ranked generation is deterministic and rising in difficulty, and verification fails loudly when no candidate is playable.
