# Shared mechanics contracts

Game modes compose these modules. They must not implement a second copy of the same grid, drop, merge, transfer, dispatch, or transport behavior. Game-specific code supplies typed values and policies; mechanic modules own occupancy, movement, and resolution invariants.

## `mechanics-grid`

Required concrete class: `GridOccupancyEngine(initialBoard: GridBoard<T>)` implementing `GridOccupancy<T>`.

- Own placement, removal, and movement of stable item IDs and multi-cell footprints.
- Validate complete footprints before every commit, including bounds, obstacles, duplicate IDs, and other items' cells.
- Rejections leave the original board unchanged. A move may not overlap its own previous cells unless those cells are also in the destination footprint.
- Keep query helpers separate from mutation logic. No dependency on any game mode.

## `mechanics-drop`

Required concrete class: `GridDropMechanic()` implementing `DropMechanic`.

- Move every eligible body one cell per logical step in the requested direction, using stable front-to-back order so chains never overlap or duplicate.
- Check the entire multi-cell footprint after each individual body move.
- `settled` is true only when no movable body can advance. `settle` is bounded by `maxSteps`, accumulates changes in stable order, and never loops indefinitely.
- Preserve item IDs, values, footprints, and total item count. Direction and movability are the only game policies.

Composition: a game calls drop first, then applies any merge/refill policy itself. Drop never merges, scores, spawns, or clears rows.

## `mechanics-merge`

Required concrete class: `GridMergeMechanic()` implementing `MergeMechanic`.

- Apply the policy's proposed candidates atomically in stable order.
- Reject overlapping candidates, missing input IDs, output ID collisions, invalid output footprints, or attempts to reuse an input in the same resolution step.
- Remove all inputs and insert each output once. Return input IDs and complete output items as changes.
- The game policy decides compatibility, pair/group formation, output value, and output cells; the mechanic owns commit safety only.

Composition examples:

- Falling shapes: occupancy placement → line/row policy; no merge required.
- 2048-like movement: directional drop/slide policy → pair merge policy → seeded spawn.
- Physics-style merge: contact candidate policy → merge commit → next fixed step.
- Sand: granular movement policy; matching/receiver logic remains a separate policy.

## Transfer, dispatch, and transport

### `mechanics-transfer`

`ContainerTransferMechanic` owns atomic container moves. It rejects self-transfer, invalid amounts, insufficient content, incompatible items, full destinations, and disallowed partial moves without mutating either endpoint. Game policies decide compatibility and whether partial transfer is legal.

### `mechanics-dispatch`

`SlotDispatchMechanic` owns first-free-slot assignment, duplicate-job rejection, full-slot rejection, and exactly-once release. It does not choose targets or perform game-specific work; active job payloads remain typed by the consumer.

### `mechanics-transport`

`SynchronousTransportMechanic` owns old-state synchronous movement. It rotates full loops without duplication and stops non-loop movement before a terminal-position collision. Receiver matching, port order, cargo demand, and win/loss rules stay in the game controllers.

## Integration requirement

When mode controllers integrate, relevant games must call these modules instead of retaining duplicate private drop/merge/occupancy algorithms. A different policy is welcome; a second canonical implementation is not. Tests should include two distinct consumer policies per mechanic to prove reuse without changing either consumer's rules. Block Exit and Shape Board use `GridOccupancyEngine` for footprint commits; Merge Drop composes drop, merge, and spawn policies through the same modules. Stack Sort adapts its stack endpoints to `ContainerTransferMechanic` for atomic capped transfers.
