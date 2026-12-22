# Verification report — 2026-12-22

## Result

- **1378 tests completed, 0 failures, 0 errors, 0 skipped.**
- `:app:lintDebug` completed successfully.
- `:app:assembleDebug` completed successfully and produced `app/build/outputs/apk/debug/app-debug.apk`.

The test total was computed from the JUnit XML reports in each module's `build/test-results/test` (and `app/build/test-results/testDebugUnitTest`) directory after a complete repository run on the current checkout. Per module: game-core 75, level-generation 62, media 55, wfc 22, mechanics-grid 53, mechanics-drop 51, mechanics-merge 37, mechanics-transfer 10, mechanics-dispatch 11, mechanics-transport 12, rules-board 364, rules-flow 178, rules-action 317, session 59, verification 64, app 8. The emulator checks below are from 2026-12-14 to 2026-12-19 and were not repeated for this run.

## Command

Run serially from the repository root with a full JDK (not only a JRE):

```bash
JAVA_HOME=/home/max/.local/share/jdks/jdk-21.0.13.1+2 ./gradlew :game-core:test :level-generation:test :media:test :wfc:test :mechanics-grid:test :mechanics-drop:test :mechanics-merge:test :mechanics-transfer:test :mechanics-dispatch:test :mechanics-transport:test :rules-board:test :rules-flow:test :rules-action:test :session:test :verification:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

On this machine, the build used JDK 21.0.13.1 at `/home/max/.local/share/jdks/jdk-21.0.13.1+2`.

## Coverage

- Core ant-art rules, multi-lane source dispatch, bottom-up perimeter BFS reachability (`AntArtPhysicsMode.PERIMETER_BOTTOM_UP`), shared `GranularSandPhysics`, exposure, slot lifecycle, atomic rejection, restore, and `SegmentIntersections` swipe-crossing geometry (`game-core`)
- Simulation-verified generation: `LevelSimulator` / `WitnessSimulator` (canonical witness replay), `BoundedActionSearch` + `LevelSearchSpace` (bounded BFS that finds shortest wins and proves dead ends), `GreedyPolicySimulator`, `VerifiedLevelGenerator` with `SolvabilityRequirement.WinRequired` / `SurviveSteps`, and the simulation-informed `WitnessDifficultyEvaluator` (`survivalMetric` / `slackMetric`) (`game-core`, `level-generation`)
- `:media`-quantized 12-template `ArtCatalog` / `MediaArtGenerator`, symmetric and falling-art generators, lane-striped source queues, deterministic seeds, and witness replay (`level-generation`)
- Media quantization and bounded wave-function collapse (`media`, `wfc`)
- Grid occupancy, directional drop, merge resolution, container transfer, active slots, and synchronous transport (`mechanics-*`)
- Board, flow, and action game controllers and their generators (`rules-*`), including `StackSortChallengeGenerator` (4–9 colors, high-entropy mixing); `SandBlocksController` composing `GranularSandPhysics`; `rope_release` simultaneous tether+barrier re-projection, collectibles, `RopeSwipe`, and `PendulumSwingTemplate`; `collect_run` vector sliding, size-gated `CollectRunPickup.requiredLevel`, `CollectRunTimedGenerator`, and `CollectRunArenaGenerator`; and `CrowdLaneGenerator` plus `CrowdArenaMechanic` / `CrowdArenaGenerator`
- Second-wave difficulty mechanics: frozen arrows (`iceRemaining`, crack-then-remove taps, `IceCracked` changes) in `arrow_escape`; locked tiles (`lockRemaining`, thaw-on-triple-clear, `ITEM_LOCKED`) in `tray_triples`; static obstacle cells (never occupied, never slid into, never spawned on) plus level-scaled starting tile counts in `merge_drop`; and buoyancy bubbles (lift capped at gravity) plus spike hazards (`RopeLossReason.SPIKED`, win-takes-precedence) with per-template hazard tiers in `rope_release`
- Mode-owned solvers used by generation-time simulation: `MergeDropSolver` (greedy slide policy + search space) and `ShapeBoardPlacer` (greedy placement policy + legal placement enumeration)
- Registry/session creation, snapshot restore, finite witness replay, and idempotent progress (`session`, `verification`)
- App JSON snapshot codecs (including multi-lane `ant_art`, size-gated `collect_run`, and `CrowdArenaCodec`) and envelope round-trips across all 6 exposed vertical slices (`app`)

The standard registry contains 19 working modes: `ant_art`, `stack_sort`, `arrow_escape`, `block_exit`, `shape_board`, `tray_triples`, `connect_pairs`, `region_logic`, `merge_drop`, `parking_loop`, `pixel_blaster`, `cargo_sort`, `sand_pits`, `rope_release`, `collect_run`, `gate_battle`, `crowd_lanes`, `scene_fix`, and `node_capture`. `collect_run` also exposes the `CollectRunTimedGenerator` (`collect_run_timed`) strategy inside the app's strategy selector.

## Simulation-verified generation and difficulty mechanics (2026-12-17)

- `game-core` gained the simulation contracts (`LevelSimulationReport`, `LevelSimulator`, `WitnessSimulator`, `LevelSearchSpace`, `BoundedActionSearch`, `GreedyPolicySimulator`) and `WitnessDifficultyEvaluator` gained an optional simulation term with `survivalMetric` (finite modes) and `slackMetric` (endless modes: a level the solver barely survives is hard).
- `level-generation` gained `VerifiedLevelGenerator` + `SolvabilityRequirement`, which only emits levels the simulator proves playable and fails loudly when no candidate verifies.
- `session` `ModeDifficultyEvaluators` now scores `merge_drop` and `shape_board` from simulated slack and exposes ranked generators for both plus `rope_release`; `DifficultyRankingVerificationTest` asserts endless levels survive their solver, ranked generation stays deterministic, and difficulty rises with level index.
- Difficulty mechanics: `arrow_escape` frozen arrows, `tray_triples` locked tiles, `merge_drop` obstacle cells + level-scaled starting tiles, `rope_release` bubbles and spikes. Each generator keeps every emitted level solvable by construction (ice/lock counts capped by witness position, obstacles off the winning line and only committed while a legal slide remains, hazard tiers by template pass).
- Live emulator checks on `emulator-5554` (APK built from this checkout): **Merge Drop** — obstacle cells render as immovable steel blocks, a slide merges and scores normally while the obstacle never receives a tile; **Arrow Escape** — level 5 (`Medium`, 6×6) shows a frozen arrow with the `❄ 1` badge, one tap cracks the ice (badge clears, arrow remains and still blocks other sweeps), and the arrow is removed only after its swept path is clear.
- Not yet observed live: rope bubbles/spikes (level 17+ requires 13 consecutive rope wins; hazard placement, witness solvability and tier scheduling are covered by `RopeHazardTest` across 40 levels × 3 seeds plus the generator's own witness replay).
- Tray Triples locked tiles verified live on `emulator-5554` at Lv 5 (`Hard`): exactly the locked exposed tiles carry the frost shell + `❄ N` badge (17 badges for 17 locked of 20 exposed tiles, the three unlocked tiles of the first triple render plain), a tap on a locked tile is refused with the red flash and no state change, and a tap on an unlocked tile moves it into the tray (`Tiles left: 36 → 35`, `Tray: 0/7 → 1/7`).

## Region Logic slice (2026-12-17)

- `region_logic` is wired through `AppGameRegistry` as the 16th playable game (`Puzzle` category) with `RegionLogicViewModel` + `RegionLogicScreen`, `ModeDifficultyEvaluators.regionLogicEvaluator` / `rankedRegionLogicGenerator`, and a level-scaled removal budget in `RegionLogicGenerator` (`MIN_REMOVALS` upward, with the solved grid and removal order derived from the seed alone so the empty-cell count rises monotonically while every level stays uniquely solvable).
- Live emulator checks on `emulator-5554`: **Region Logic** — Lv 1 renders with 11 clues / 5 empty cells, the full puzzle solves through cell-tap + digit-tap to `16/16` with the "Cleared!" banner and a working Next level; Lv 2 opens with 6 empty cells (level scaling); assigning a digit that duplicates a row value turns both cells red (accepted-and-flagged, never corrupting state, matching `RegionLogicConstraints.conflicts`); Erase clears the assignment and the conflict highlight; a tap on a clue cell followed by a digit is refused with no mutation.

## Emulator

`app/build/outputs/apk/debug/app-debug.apk` was installed and exercised live on the local Android emulator (`ConstructionCalc_API_36`, `emulator-5554`, Android 16.0, x86_64, 1080x2340) through `device_open`, `agent-device`, and `device_screenshot`:

- **Mode Selector & Extensible Plugin Backend (`AppGameRegistry` + `HubProgressStore`)**: 2-column visual grid driven by `AppGamePlugin` / `AppGameRegistry` (`MainActivity` delegates lifecycle pause/resume and rendering directly to the active plugin) with unified `HubProgressStore` persistence (`Lv N` / `Best N` hub badges across all games). Features a `19 games` header pill, scrollable category `FilterChip` bar (`All`, `Puzzle`, `Physics`, `Strategy`, `Action`), per-card category tags, and custom Compose `Canvas` artwork previews for all 19 playable games (`Ant Art`, `Stack Sort`, `Sand Blocks`, `Sandtrix`, `Tower War`, `Flow Connect`, `Block Exit`, `Arrow Escape`, `Shape Board`, `Tray Triples`, `Parking Loop`, `Rope Release`, `Collect Run`, `Crowd Lanes`, `Merge Drop`, `Region Logic`, `Pixel Blaster`, `Cargo Sort`, `Scene Fix`).
- **Scene Fix** — On Android 16, Green and Pink applied at the same overlapping cell repaired the stem and bloom separately. Eraser and Pot completed the remaining repairs and exposed Next level.
- **Pixel Blaster (`pixel_blaster`)**: 8x8 pixel target, colored ammo blasters riding a rotating belt (one slot per lane), `Dispatch blaster` / `Step` / `Auto` controls backed by `PixelBlasterMode` + `ModeDifficultyEvaluators.rankedPixelBlasterGenerator()`, with per-color ammo exactly covering per-color pixel mass so an honest player can clear the board. Verified live on `emulator-5554`: dispatch loads the first queued blaster (Queue 8→7), Step fires the belt (Pixels 31→26 over six steps as the blaster spent its 5 ammo), the blaster is removed on exhaustion, and Auto runs the belt continuously (Pixels 26→11 after loading three more blasters).
- **Cargo Sort (`cargo_sort`)**: circular conveyor loop backed by `CargoSortMode` + `ModeDifficultyEvaluators.rankedCargoSortGenerator()`, with colored boxes riding the loop, fixed source queues releasing bounded batches, and fixed receivers consuming matching boxes up to remaining demand. Verified live on `emulator-5554`: the ring renders with box/source/receiver pads, releases place batches (Queued 8→5), Auto rotates the loop and delivers (Demand 8→5→4→1→0), blocked releases are refused while an entrance is occupied, and the level ends `Demand left: 0 • Queued: 0` with the Next level button.
- **Region Logic (`region_logic`)**: 4x4 Sudoku-style constraint puzzle backed by `RegionLogicMode` + `ModeDifficultyEvaluators.rankedRegionLogicGenerator()` with immutable clues, rules-derived conflict highlighting, a digit pad with erase, and level-scaled clue removal (the removal budget grows with the level index, so the empty-cell count rises monotonically while every level stays uniquely solvable).
- **Flow Connect (`connect_pairs`)**: dark neon pipe-linking board backed by `ConnectPairsMode` + `ConnectPairsGenerator` with continuous finger-drag path drawing, automatic backtracking (`Retrace`), endpoint/body erase, wall tiles, and `Pairs` + `Board %` HUD. Verified live on `emulator-5554` (`5×5`, 3 pairs).
- **Block Exit (`block_exit`)**: colored-gate sliding block puzzle backed by `BlockExitMode` + `BlockExitGenerator` with riveted blocker bars, glowing perimeter exit gates, continuous cardinal finger-drag sliding, and `Undo`. Verified live on `emulator-5554` (`6×6 • 4 gates`, 3 required blocks).
- **Arrow Escape (`arrow_escape`)**: tap-to-clear directional arrow maze backed by `ArrowEscapeMode` + `ArrowEscapeGenerator` with direction-coded tiles, blocked-tap red flash feedback, and `Arrows left` + `Cleared` HUD. Verified live on `emulator-5554` (`5×5`, 4 arrows).
- **Shape Board (`shape_board`)**: Woodoku-style 9×9 board backed by `ShapeBoardMode` + `ShapeBoardGenerator` with 3×3 sub-box shading, live valid/invalid ghost placement preview, 3-offer tray, `Rotate` button, and persistent `Best` score. Verified live on `emulator-5554`.
- **Tray Triples (`tray_triples`)**: layered tile-matching puzzle backed by `TrayTriplesMode` + `TrayTriplesGenerator` with exposed-tile highlighting, distinct color + geometric symbols (`●`, `◆`, `▲`), and a 7-slot wooden tray dock. Verified live on `emulator-5554` (`Tiles left: 18 • Tray: 0/7`).
- **Parking Loop (`parking_loop`)**: circular conveyor ring management backed by `ParkingLoopMode` + `ParkingLoopGenerator` with green entrance pads, outer color-matched demand ports, live tick-driven car circulation, and a bottom dispatch queue. Verified live on `emulator-5554` (`Deliveries left: 3 • Queue: 3`).
- **Programmatic Difficulty Ranking & Advanced Mechanics**: added `DifficultyTier`, `DifficultyMetrics`, and `WitnessDifficultyEvaluator` (`game-core`), `DifficultyCurve` (`SawtoothDifficultyCurve` / `MonotonicDifficultyCurve`) and `RankedLevelGenerator` (`level-generation`), canonical per-mode evaluators in `ModeDifficultyEvaluators` (`session`) with cross-mode witness & scaling verification (`DifficultyRankingVerificationTest`), level-scaled rival/node progression in `NodeCaptureGenerator` (`rules-action`), **Frozen Blocks** (`freezeRemaining` + thaw-on-exit + icy frost shell & `❄ N` badge) in **Block Exit**, **Frozen Trays** (`freezeRemaining` + thaw-on-clear + icy frost overlay & `❄ N` badge) in **Sand Blocks**, **Mystery Hidden Layers** (`hiddenCounts` + auto-reveal on pour + `?` bands) in **Stack Sort**, and live color-coded `DifficultyTier` pills in `ModeTopBar`.
- **Ant Art**: renders a crisp gapless 16×16 `Canvas` pixel-art `Apple` (`Art Maps` default, no gray empty-cell grid) with 3 distinct colors on top of the 4-column crate grid (`4`, `8`, `7`, `8`); each active slot targets the perimeter-reachable matching pixel nearest in Euclidean distance to that slot's horizontal node position while keeping the Apple silhouette intact, with fading color trails behind returning worker ants.
- **Sand Blocks**: dedicated **Drop Puzzle** mode with zero-GC `IntArray` fluid sand physics (±1/±2 shallow slide + generous funnel pull), 4 distinct multi-tank / variable-grid archetypes (`6×7` through `8×8`, 1–2 tanks, mixed `1×2`/`2×1`/`2×2`/`3×1` trays with area-proportional capacities), and zero-slop continuous 2D dragging (`awaitEachGesture` + sub-cell visual glide with `0.58` hysteresis).
- **Sandtrix**: split out as its own playable game mode (`100×160` fine-grained `Bitmap` sand tetrominoes at 60fps with full-width color-bridge clears).
- **Tower War (`node_capture`)**: off-grid continuous 2D grassy meadow conquest game with force-relaxed organic tower placement (no grid forcing), 3D-shaded Blue/Red/Neutral towers with garrison counts and route-slot dots, glowing active lanes, smoothly interpolated marching troops, drag tower-to-tower route creation/toggling, and swipe-to-cut routes via `SegmentIntersections`. Verified live on `emulator-5554` (`Blue: 1 • Red: 1 • Total: 8`).
- **Stack Sort**: starts Level 1 on a thoroughly mixed 4-color + 2-empty-buffer challenge board (`StackSortChallengeGenerator`) using the upgraded 12-color high-contrast `ArtPalette` with glossy liquid gradients, animated bottle lift/tilt, smooth per-layer liquid fill transitions, sine-faded pouring arc + droplet trail, and async IO saves.
- **Merge Drop & process recreation**: swipe-only 4×4 board with `Undo` and `Next level` (earlier force-stop/relaunch check verified process-recreation restore and `ModeTopBar` status-bar clearance).

## Remote ARM pool bootstrap & verification

Leased an ARM64 compute board (`aglib` `pool_lease`, lease `l_4d3ad6`; kept active for ongoing builds) running Debian 13 (`aarch64`, 4 cores, 15 GiB RAM, 47 GiB free disk, `/opt/java/21`, `/dev/kvm`, Docker 29.10.2, 16 KB kernel page size):

- Bootstrapped native `adb`, mounted `/dev/binderfs`, and installed Android SDK `cmdline-tools` + `platforms;android-36`, `platforms;android-37.2`, and `build-tools;36.0.0` under `/opt/android-sdk`.
- Verified all 15 pure-Kotlin Gradle test modules (**1,176 tests**) run and pass **BUILD SUCCESSFUL** natively on ARM64 (`./gradlew :game-core:test ... :verification:test`).
- Note on containerized Android (`redroid:14.0.0_64only-latest`): exited with `139` (`SIGSEGV`) because the board's kernel uses 16 KB pages (`getconf PAGESIZE` = 16384), whereas Android 14 `/init` requires 4 KB pages. Android APK builds (`aapt2` is x86_64) and live emulator checks continue on the local host (`emulator-5554`), while pure-Kotlin test suites run natively on the ARM board.

## Reference games (historical ABI & 2048 baseline)

Earlier `ConstructionCalc_API_36` (`ro.product.cpu.abilist=x86_64`, no Play Store) ABI checks and APKPure bundle inspection (2026-12-11) recorded why ARM-only reference APKs cannot run on that x86_64 AOSP image without ARM translation (`RefGames_X86` with `libndk_translation` was later used for the observations in `docs/reference/`):

| Game | Package | ABI split | Install result on API 36 x86_64 |
|---|---|---|---|
| Water Sort | `com.gma.water.sort.puzzle` | `arm64-v8a` | `INSTALL_FAILED_NO_MATCHING_ABIS` |
| Ball Sort | `com.GMA.Ball.Sort.Puzzle` | `arm64-v8a` | not attempted (same split) |
| Flow Free | `com.bigduckgames.flow` | `armeabi-v7a` | `MISSING_SPLIT` without it, `NO_MATCHING_ABIS` with it |
| Color Block Jam | `com.GybeGames.ColorBlockJam` | `armeabi-v7a` | `INSTALL_FAILED_MISSING_SPLIT` |
| Sand Loop | `com.pc.sand.loop` | `arm64-v8a` | `INSTALL_FAILED_MISSING_SPLIT` |
| Hole.io | `io.voodoo.holeio` | `armeabi-v7a` | `INSTALL_FAILED_MISSING_SPLIT` |
| Mob Control | `com.vincentb.MobControl` | `armeabi-v7a` | `INSTALL_FAILED_MISSING_SPLIT` |
| Tower War | `games.vaveda.militaryoverturn` | `arm64-v8a` | not attempted (same split) |
| Parking Loop | `com.loop.packedloop` | `arm64-v8a` | not attempted (same split) |
| Pixel Flow | `com.loomgames.pixelflow` | `arm64-v8a` | `INSTALL_FAILED_MISSING_SPLIT` |
| Cut the Rope | `com.zeptolab.ctr.ads` | `armeabi-v7a` | not attempted (same split) |

The browser reference **2048** (`gabrielecirulli/2048` `js/game_manager.js`) matches `merge_drop` on spawn probabilities (`0.9` for 2, `0.1` for 4), 2 starting tiles, one-merge-per-tile, score accumulation, no-op rejection, and game-over conditions, while `merge_drop` intentionally caps at 2048 (`Outcome.LOST` only) and supports single-level undo.
