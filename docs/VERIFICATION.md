# Verification report — 2026-12-13

## Result

- **1138 tests completed, 0 failures, 0 errors, 0 skipped.**
- `:app:lintDebug` completed successfully.
- `:app:assembleDebug` completed successfully and produced `app/build/outputs/apk/debug/app-debug.apk`.

The test total was computed from the JUnit XML reports in each module's `build/test-results/test` (and `app/build/test-results/testDebugUnitTest`) directory after a complete repository run on the current checkout. Per module: game-core 37, level-generation 39, media 55, wfc 22, mechanics-grid 53, mechanics-drop 51, mechanics-merge 37, mechanics-transfer 10, mechanics-dispatch 11, mechanics-transport 12, rules-board 297, rules-flow 132, rules-action 271, session 41, verification 64, app 6.

## Command

Run serially from the repository root with a full JDK (not only a JRE):

```bash
JAVA_HOME=/home/max/.local/share/jdks/jdk-21.0.13.1+2 ./gradlew :game-core:test :level-generation:test :media:test :wfc:test :mechanics-grid:test :mechanics-drop:test :mechanics-merge:test :mechanics-transfer:test :mechanics-dispatch:test :mechanics-transport:test :rules-board:test :rules-flow:test :rules-action:test :session:test :verification:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

On this machine, the build used JDK 21.0.13.1 at `/home/max/.local/share/jdks/jdk-21.0.13.1+2`.

## Coverage

- Core ant-art rules, exposure, slot lifecycle, atomic rejection, restore, and `SegmentIntersections` swipe-crossing geometry (`game-core`)
- Symmetric and falling-art generators, deterministic seeds, and witness replay (`level-generation`)
- Media quantization and bounded wave-function collapse (`media`, `wfc`)
- Grid occupancy, directional drop, merge resolution, container transfer, active slots, and synchronous transport (`mechanics-*`)
- Board, flow, and action game controllers and their generators (`rules-*`), including `rope_release` simultaneous tether+barrier re-projection, collectibles, `RopeSwipe`, and `PendulumSwingTemplate` interleaved swing witnesses; `collect_run` vector sliding and `CollectRunTimedGenerator`; and multi-lane/multi-stage `CrowdLaneGenerator`
- Registry/session creation, snapshot restore, finite witness replay, and idempotent progress (`session`, `verification`)
- App JSON snapshot codecs and envelope round-trips across all 6 exposed vertical slices (`app`)

The standard registry contains 19 working modes: `ant_art`, `stack_sort`, `arrow_escape`, `block_exit`, `shape_board`, `tray_triples`, `connect_pairs`, `region_logic`, `merge_drop`, `parking_loop`, `pixel_blaster`, `cargo_sort`, `sand_pits`, `rope_release`, `collect_run`, `gate_battle`, `crowd_lanes`, `scene_fix`, and `node_capture`. `collect_run` also exposes the `CollectRunTimedGenerator` (`collect_run_timed`) strategy inside the app's strategy selector.

## Emulator

`app/build/outputs/apk/debug/app-debug.apk` was installed and exercised live on the local Android emulator (`ConstructionCalc_API_36`, `emulator-5554`, Android 16.0, x86_64, 1080x2340) through `device_open`, `agent-device`, and `device_screenshot`:

- **Mode Selector**: lists the 6 finished playable slices (`Ant Art`, `Rope Release`, `Collect Run`, `Crowd Lanes`, `Stack Sort`, `Merge Drop`) with no placeholders.
- **Ant Art**: front source dispatch reduced pixels left from 51 to 47 and queue count from 14 to 13; switching to `Falling` generated a 58-pixel, 15-source board.
- **Rope Release**: cutting `j1` entered `Swinging`; cutting `j2` and `j3` entered `Falling`, collected `Stars: 3/3`, reached `Captured!`, and displayed `Cleared!` / `Next level`.
- **Collect Run**: verified `Collect All` directional controls, switching to `Timed Score`, timeout handling (`Time ran out`), and post-restart steering (`Down`) with live score and countdown progression (`Score: 1/7`, `Time: 24t`).
- **Crowd Lanes**: aiming `Lane 2` and toggling fire routed groups through `×3` and `+2` gates, breached the barrier (`Barrier: OPEN`), reduced `Target HP` from `11/11` to `0/11`, and displayed `Cleared!` / `Next level`.
- **Stack Sort**: selecting Stack 1 and transferring to empty Stack 3 updated counts (`Stack 1: 3 -> 2`, `Stack 3: 0 -> 1`), and `Undo` reverted the move cleanly.
- **Merge Drop & process recreation**: slid `Left` and `Down` (enabling `Undo`), then ran `adb -s emulator-5554 shell am force-stop com.thedirepack.shittygameapp` and relaunched via `agent-device open com.thedirepack.shittygameapp`. The app restored directly into `Merge Drop Lv 1` with `Max tile: 4`, all 4 tiles (`2, 4, 2, 2`), and `Undo` enabled, and `ModeTopBar` (`← Modes`, title/level, `Restart`) cleared the status bar with no overlap.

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
