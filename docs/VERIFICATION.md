# Verification report — 2026-12-13

## Result

- **1182 tests completed, 0 failures, 0 errors, 0 skipped.**
- `:app:lintDebug` completed successfully.
- `:app:assembleDebug` completed successfully and produced `app/build/outputs/apk/debug/app-debug.apk`.

The test total was computed from the JUnit XML reports in each module's `build/test-results/test` (and `app/build/test-results/testDebugUnitTest`) directory after a complete repository run on the current checkout. Per module: game-core 49, level-generation 47, media 55, wfc 22, mechanics-grid 53, mechanics-drop 51, mechanics-merge 37, mechanics-transfer 10, mechanics-dispatch 11, mechanics-transport 12, rules-board 303, rules-flow 146, rules-action 275, session 41, verification 64, app 6.

## Command

Run serially from the repository root with a full JDK (not only a JRE):

```bash
JAVA_HOME=/home/max/.local/share/jdks/jdk-21.0.13.1+2 ./gradlew :game-core:test :level-generation:test :media:test :wfc:test :mechanics-grid:test :mechanics-drop:test :mechanics-merge:test :mechanics-transfer:test :mechanics-dispatch:test :mechanics-transport:test :rules-board:test :rules-flow:test :rules-action:test :session:test :verification:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

On this machine, the build used JDK 21.0.13.1 at `/home/max/.local/share/jdks/jdk-21.0.13.1+2`.

## Coverage

- Core ant-art rules, multi-lane source dispatch, bottom-up perimeter BFS reachability (`AntArtPhysicsMode.PERIMETER_BOTTOM_UP`), shared `GranularSandPhysics`, exposure, slot lifecycle, atomic rejection, restore, and `SegmentIntersections` swipe-crossing geometry (`game-core`)
- `:media`-quantized 12-template `ArtCatalog` / `MediaArtGenerator`, symmetric and falling-art generators, lane-striped source queues, deterministic seeds, and witness replay (`level-generation`)
- Media quantization and bounded wave-function collapse (`media`, `wfc`)
- Grid occupancy, directional drop, merge resolution, container transfer, active slots, and synchronous transport (`mechanics-*`)
- Board, flow, and action game controllers and their generators (`rules-*`), including `StackSortChallengeGenerator` (4–9 colors, high-entropy mixing); `SandBlocksController` composing `GranularSandPhysics`; `rope_release` simultaneous tether+barrier re-projection, collectibles, `RopeSwipe`, and `PendulumSwingTemplate`; `collect_run` vector sliding, size-gated `CollectRunPickup.requiredLevel`, `CollectRunTimedGenerator`, and `CollectRunArenaGenerator`; and `CrowdLaneGenerator` plus `CrowdArenaMechanic` / `CrowdArenaGenerator`
- Registry/session creation, snapshot restore, finite witness replay, and idempotent progress (`session`, `verification`)
- App JSON snapshot codecs (including multi-lane `ant_art`, size-gated `collect_run`, and `CrowdArenaCodec`) and envelope round-trips across all 6 exposed vertical slices (`app`)

The standard registry contains 19 working modes: `ant_art`, `stack_sort`, `arrow_escape`, `block_exit`, `shape_board`, `tray_triples`, `connect_pairs`, `region_logic`, `merge_drop`, `parking_loop`, `pixel_blaster`, `cargo_sort`, `sand_pits`, `rope_release`, `collect_run`, `gate_battle`, `crowd_lanes`, `scene_fix`, and `node_capture`. `collect_run` also exposes the `CollectRunTimedGenerator` (`collect_run_timed`) strategy inside the app's strategy selector.

## Emulator

`app/build/outputs/apk/debug/app-debug.apk` was installed and exercised live on the local Android emulator (`ConstructionCalc_API_36`, `emulator-5554`, Android 16.0, x86_64, 1080x2340) through `device_open`, `agent-device`, and `device_screenshot`:

- **Mode Selector**: renders a 2-column visual grid with custom Compose `Canvas` artwork previews for the playable games (`Ant Art`, `Stack Sort`, `Sand Blocks`, `Rope Release`, `Collect Run`, `Crowd Lanes`, `Merge Drop`), whole-card navigation, and no placeholders.
- **Ant Art**: renders a crisp gapless 16×16 `Canvas` pixel-art `Apple` (`Art Maps` default, no gray empty-cell grid) with 3 distinct colors on top of the 4-column crate grid (`4`, `8`, `7`, `8`); each active slot targets the perimeter-reachable matching pixel nearest in Euclidean distance to that slot's horizontal node position while keeping the Apple silhouette intact.
- **Sand Blocks**: reworked **Drop Puzzle** to match Rollic's Play Store layout — deep-purple backdrop, lavender rounded board frame, compact fine-sand tank at the top (`96×40` `Bitmap` pixel buffer driven by `GranularSandPhysics`), and a dark-indigo 2D tiled sliding-tray grid below (`6×5` / `6×6`) with non-overlapping 3D-beveled hollow colored trays, uninterrupted 2D dragging (`rememberUpdatedState`), optional axis locks (`↔`), bottom-right `%` pill badges, and live pouring sand particles. Verified live on `emulator-5554`: blue tray at row 0 drained blue sand out of the tank (`66%` filled) while upper yellow/green sand layers slumped downward. Also retains **Endless** (`100×160` fine sand).
- **Stack Sort**: starts Level 1 on a thoroughly mixed 4-color + 2-empty-buffer challenge board (`StackSortChallengeGenerator`) using the upgraded 12-color high-contrast `ArtPalette` with glossy liquid gradients, animated bottle lift/tilt + liquid pour arc, and async IO saves.
- **Merge Drop & process recreation**: swipe-only 4×4 board with `Undo` and `Next level` (earlier force-stop/relaunch check verified process-recreation restore and `ModeTopBar` status-bar clearance).

## Remote ARM pool probe

Probed one leased ARM compute board (`aglib` `pool_lease` / `pool_exec`; lease `l_f07311` released immediately afterward): `aarch64` Linux host with `/dev/kvm`, 15 GiB RAM, 46 GiB free disk on `/`, `/usr/bin/adb`, and `/usr/bin/qemu-system-aarch64`, with no Android SDK `emulator` binary or `waydroid` installed. No remote emulator was started there.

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
