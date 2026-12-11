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

## Not verified

Reference games were not installed or observed in the emulator. The emulator booted, but `agent-device` failed with `Daemon request timed out` on `apps` and `open com.android.vending --foreground`; `device_screenshot` then failed because the device hub could not complete the request. No emulator-based gameplay, performance, or reference-fidelity claim is made.
