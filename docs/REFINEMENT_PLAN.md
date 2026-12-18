# Gameplay refinement plan

## Goal and evidence

Build a small set of complete, original offline minigames around distinct interactions, using the existing Kotlin rules and Compose shell. Keep `ant_art` as the initial playable prototype and prioritize finishing a few vertical slices before exposing more modes.

The reference studies inform design choices, not a claim of complete rule coverage:

- [Cut the Rope](reference/cut-the-rope.md): three tutorial puzzles attempted. Swiping cuts a rope, and remaining ropes constrain the payload. One three-star result and one two-star retry were observed. Collision and failure details remain open.
- [Hole.io](reference/hole-io.md): part of one level played. Drag steering, collection, score, a size bar, a target and a countdown were visible. No growth transition or level outcome was observed.
- [Mob Control](reference/mob-control.md): the first tutorial tower was destroyed. Holding fires units, horizontal movement directs them, multiplier gates enlarge a crowd, and a crowd pushes a barrier. Exact rates and damage remain open.
- [Water Sort](reference/water-sort.md): one reported level. The record describes selecting containers, transferring matching top runs, and full homogeneous containers. Its broader conclusions about undo, timing, special containers and progression need confirmation.
- [Flow Free](reference/flow-free.md): menus only. No gameplay rules were observed.
- [2048 source review](VERIFICATION.md): the documented source review provides merge and spawn behavior for comparison with `merge_drop`. The implementation's tile cap and endless outcome are explicit design choices.

The reference experiments used a limited set of levels and versions. Choose original layouts, presentation and tuning. Treat any suggested mechanics below as project design choices until independently validated.

## Current baseline

- `MainActivity` opens `AntArtScreen`; `GameViewModel` directly owns `AntArtGame`. The generic session registry contains additional rule implementations, but these are not presently exposed as playable Compose screens.
- `ant_art` has seeded generation, a dispatch/work loop and local snapshot persistence. Complete its normal touch and progression loop first, as specified in [PROTOTYPE_API.md](PROTOTYPE_API.md).
- `rope_release`, `collect_run`, `gate_battle`, `stack_sort` and `merge_drop` have domain implementations and generators. Their present contracts are in [GAME_MODES.md](GAME_MODES.md); their presence in the registry alone does not establish end-to-end playability.
- Shared grid, transfer, dispatch and transport behavior belongs in the canonical modules described in [MECHANICS_API.md](MECHANICS_API.md). UI maps gestures to domain actions and does not own game rules.
- The verification report describes a successful build and tests on 2026-12-11. It predates these gameplay observations and does not verify a new refinement.

## Phase 1 — Complete the playable foundation

1. Play the existing ant-art app end to end on an emulator. Record friction in source selection, work progression, feedback, completion, next level, strategy switching and interruption/restore.
2. Refine the normal interaction loop using the existing controller and seeded generators. Make legal actions, active work, remaining objectives and outcomes legible with simple Compose shapes. Keep deterministic state authoritative and persist it across recreation.
3. Establish a minimal route from a mode selector into a finished mode and back. Connect only modes with a usable screen and a complete loop. Preserve existing ant-art saves when integrating session state.

**Done when** a player can launch, understand, complete, advance, leave and restore a generated ant-art level on Android, including a run after process recreation. Existing generator witnesses and project verification pass.

## Phase 2 — Rope puzzle vertical slice

1. Extend the existing `rope_release` model with deterministic constrained motion while at least one support remains. The present controller releases the payload after all joints are cut, so merely drawing a rope cannot provide the observed swing interaction.
2. Map a swipe crossing a visible rope to its joint ID. Define how a single swipe crossing multiple ropes resolves, and make the choice consistent in input handling and replay.
3. Add optional collectible targets and a clearly defined receiver objective as original game policies. Define retry, bounds and scoring explicitly rather than assuming the reference's unobserved failure rule.
4. Update generated templates and their witnesses for the new motion and objectives. Keep simulation steps bounded and persist all position, velocity, joint and collectible state needed to resume mid-flight.

**Done when** several generated puzzles can be solved by touch, a partial cut visibly changes constrained motion, collectibles and the receiver resolve once, and a restored mid-swing session produces the same future. Exercise multi-rope gestures, collisions, bounds and witness replay.

## Phase 3 — Collector vertical slice

1. Extend `collect_run` with a continuous directional intent derived from drag input and consumed by fixed simulation steps. Current direction actions are cardinal. Design the movement and collision representation so identical input sequences replay deterministically.
2. Introduce an explicitly designed score-target and countdown variant with readable score, remaining time and size progress. Retain the existing finite pickup objective as a supported policy.
3. Define original pickup eligibility, point values and growth thresholds, then test the threshold boundaries and accessible pickup distribution. Rival behavior is a separate later decision because it was not tested.
4. Add a simple top-down Compose playfield and save the timer, intent, growth and collected items. Verify pause, backgrounding and restore semantics.

**Done when** a player can steer, collect, grow, win by reaching the chosen target, and encounter a defined timeout outcome. Runs at different presentation frame rates must produce the same result for the same fixed-step inputs.

## Phase 4 — Crowd and gate vertical slice

1. Design a lane-routing variant around a cannon that moves horizontally while firing, fixed arithmetic gates, moving groups and a destination. Existing `gate_battle` selects gates and fires bounded shots, so assess a separate policy or mode contract that preserves existing callers.
2. Specify emission cadence, gate crossing order, multiplication and caps, group representation, target damage and simultaneous outcomes before implementation. Design these values for this app rather than inferring unseen reference values.
3. Add a barrier that accumulates arriving units and moves after a declared threshold. Decide explicitly how units contribute, how the barrier interacts with the target, and how the player wins or loses.
4. Generate bounded layouts with a reproducible successful action/tick witness. Provide touch controls and readable feedback for firing, gate effects, barrier progress and target health.

**Done when** a generated field can be played through to a defined outcome, sustained input and release behave consistently, each gate and hit resolves once, and saving during a moving crowd restores the same future.

## Phase 5 — Board modes and further research

1. Bring `stack_sort` to a playable screen using the existing capped transfer mechanic. Validate source selection, compatible destinations, partial capacity, rejection and completion against the project's rules. Revisit reference claims about special containers and undo only after targeted observations.
2. Bring `merge_drop` to a playable screen using the shared drop and merge modules. Confirm the existing cap and endless outcome remain intentional product choices, and validate changed moves, one-merge-per-tile, spawn, no-op and game-over boundaries.
3. Revisit Flow Free with actual board play before drawing conclusions about its gestures or rules. For the other blocked references, record launch outcomes and pursue compatible legitimate installations when available. Prioritize tests that answer a specific unresolved gameplay question.

**Done when** each exposed board mode has a complete touch-to-outcome loop and restore coverage, and new reference findings cite the attempted version, actions, observations and unresolved cases.

## Verification for every slice

- Exercise input, outcomes, progression, background/restore and accessibility of essential controls on the Android emulator. Save evidence of representative states and report the exact levels reached.
- Cover the changed rules with focused tests for invalid actions, boundary conditions, terminal states, deterministic replay and snapshots. Replay finite generator witnesses through the real controller over the project's required seed range.
- Run the full project verification command in [AGENTS.md](../AGENTS.md) before considering integration complete. Report any failure and distinguish automated tests from actual device play.
- Reassess priorities after each playable slice. Keep the selector limited to modes whose full loop is usable.

## Status — 2026-12-18

Phases 1–5 are delivered: every mode in `StandardGameRegistry` now has a playable Compose
slice, so the selector is no longer limited to a subset.

- **19 playable games** through `AppGameRegistry`: Ant Art, Stack Sort, Sand Blocks, Sandtrix, Tower War, Flow Connect, Block Exit, Arrow Escape, Shape Board, Tray Triples, Parking Loop, Rope Release, Collect Run, Crowd Lanes, Merge Drop, Region Logic, Pixel Blaster, Cargo Sort, Scene Fix.
- **Programmatic difficulty**: `DifficultyCurve` + `RankedLevelGenerator` evaluate a bounded candidate pool and select the level closest to the curve target; `WitnessDifficultyEvaluator` combines witness shape, mode-specific state complexity and, where it matters, an actual simulation (`LevelSimulator` / `BoundedActionSearch` / `GreedyPolicySimulator`, with `slackMetric` for endless modes). Live tier pills render in `ModeTopBar`.
- **Playability proof**: `VerifiedLevelGenerator` only emits levels its simulator proves playable (`WinRequired` for finite modes, `SurviveSteps` for endless ones); the access path is documented in [SESSION_API.md](SESSION_API.md).
- **Difficulty mechanics**: frozen arrows (`arrow_escape`), locked tiles (`tray_triples`), frozen blocks/trays (`block_exit`, `sand_blocks`), mystery layers (`stack_sort`), obstacle cells and level-scaled starting tiles (`merge_drop`), buoyancy bubbles and spike hazards (`rope_release`), level-scaled clue removal (`region_logic`).
- **Verification**: 1262+ tests across 16 modules plus `:app:lintDebug` and `:app:assembleDebug`; live emulator checks per game are recorded in [VERIFICATION.md](VERIFICATION.md).

Remaining known gaps (tracked, not blocking):

- Rope Release bubbles/spikes have not been observed live (reaching the hazard tier needs 13 consecutive rope wins); the rules, tier scheduling and witness solvability are covered by tests.
- Mid-run snapshot codecs exist for the early slices; newer games rely on level restart plus the session factory rather than a mid-run codec.
