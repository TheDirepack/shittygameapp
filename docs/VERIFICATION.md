# Verification report — 2026-12-11

## Result

- **1108 tests completed, 0 failures, 0 errors, 0 skipped.**
- `:app:lintDebug` completed successfully.
- `:app:assembleDebug` completed successfully and produced `app/build/outputs/apk/debug/app-debug.apk`.

The test total was computed from the JUnit XML reports in each module's `build/test-results/test` directory after a complete repository run. The 1108-test run used the committed sources in the main checkout. Per module: game-core 32, level-generation 39, media 55, wfc 22, mechanics-grid 53, mechanics-drop 51, mechanics-merge 37, mechanics-transfer 10, mechanics-dispatch 11, mechanics-transport 12, rules-board 297, rules-flow 132, rules-action 252, session 41, verification 64.

## Command

Run from the repository root with a full JDK (not only a JRE):

```bash
./gradlew :game-core:test :level-generation:test :media:test :wfc:test :mechanics-grid:test :mechanics-drop:test :mechanics-merge:test :mechanics-transfer:test :mechanics-dispatch:test :mechanics-transport:test :rules-board:test :rules-flow:test :rules-action:test :session:test :verification:test :app:lintDebug :app:assembleDebug
```

On this machine, the build used JDK 21.0.13.1 at `/home/max/.local/share/jdks/jdk-21.0.13.1+2`.

## Coverage

- Core ant-art rules, exposure, slot lifecycle, atomic rejection, and restore
- Symmetric and falling-art generators, deterministic seeds, and witness replay
- Media quantization and bounded wave-function collapse
- Grid occupancy, directional drop, merge resolution, container transfer, active slots, and synchronous transport
- Board, flow, and action game controllers and their generators
- Registry/session creation, snapshot restore, finite witness replay, and idempotent progress

The standard registry contains 18 working modes: `ant_art`, `stack_sort`, `arrow_escape`, `block_exit`, `shape_board`, `tray_triples`, `connect_pairs`, `region_logic`, `merge_drop`, `parking_loop`, `pixel_blaster`, `cargo_sort`, `sand_pits`, `rope_release`, `collect_run`, `gate_battle`, `scene_fix`, and `node_capture`.

## Emulator

The app was installed and played on the local Android emulator after repairing it:

- AVD `ConstructionCalc_API_36` (Android 16, x86_64, AOSP default image, 1080x2340).
- The AVD's userdata image was corrupt (`EIO` reading `/data/.../runtime-permissions.xml`, `fs-verity FILE CORRUPTED`), which kept `system_server` from finishing boot and made the device hub time out. Deleting the qcow2 overlays and letting the hub boot a clean userdata fixed it; `sys.boot_completed` is now `1` and `device_screenshot` succeeds.
- `app-debug.apk` installs and runs. Launching `com.thedirepack.shittygameapp` shows the ant-art board; tapping a queued source and `Step` placed the art and reduced "pixels left" from 55 to 51.

## Reference games

The reference pack's store listings were downloaded from APKPure and could not be run on this emulator. The AVD reports `ro.product.cpu.abilist=x86_64` only, with no 32-bit or ARM translation, and no Play Store (`PlayStore.enabled=no`, default image). Every listing's APKPure bundle declares a required ABI split and offers only an ARM one, so the base APK refuses to install alone and the full bundle fails the ABI check:

| Game | Package | ABI split | Install result |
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

The ABI split column was read from each APKPure bundle's zip central directory, so it is observed rather than inferred for all eleven. No reference game package is installed on the device; only the app under test and the agent-device helpers are present.

So no Android reference gameplay was observed. An ARM-capable image or physical device is required; this machine's only system image is `android-36/default/x86_64`. A Step 5 Preview delegate reproduced the two install failures independently and reached the same verdict.

The one reference that does not need Android is **2048** (the pack's `S72`, a browser game). Its official source was read instead of played: `gabrielecirulli/2048` `js/game_manager.js`.

- Matches `merge_drop`: one seeded spawn per changed move, 2 with probability 0.9 and 4 with 0.1, 2 starting tiles, each tile merges at most once per action, front-most pair merges first, score adds the merged tier, no-op slides do nothing, game over when neither a move nor a merge exists.
- Deliberate differences: `merge_drop` caps tiles at 2048 (2048+2048 does not merge; `MergeDropTierPolicy`) and never reports `WON`, because it is an endless score mode. The reference merges past 2048 after "keep playing". `merge_drop` also has a one-level undo, which the reference lacks.

No performance or reference-fidelity claim is made for the games that could not run.
