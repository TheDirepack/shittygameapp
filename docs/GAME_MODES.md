# Game-mode implementation contracts

All modes implement the generic contracts in `game-core`: `GameMode`, `GameController`, `ModeLevelGenerator`, `ModeState`, and their typed level/action/step/snapshot models. These contracts intentionally do not prescribe a universal board, entity, or action schema. Grid, drop, and merge behavior must use the canonical modules in `docs/MECHANICS_API.md` during integration; game code owns only its policies and composition.

## Common requirements

- Use immutable externally visible state and atomic rejected actions. Terminal states reject new gameplay actions without mutation.
- `GameMode.create(level, restoredState)` must preserve a supplied state and its future RNG/clock behavior exactly. Do not recompute terminal outcomes during restore.
- `dispatch` handles domain intents, not screen coordinates. `step` advances automatic work in stable order or is a documented no-op for fully discrete games.
- Return explicit outcome changes and stable change records. Win takes precedence when win and loss occur together.
- Generators are deterministic by `(ID, version, seed, levelIndex)`, bounded, and independent of platform-global random. Source IDs and resolution order are stable.
- Finite puzzle generators provide an action/work witness that reaches a legal win using the real controller. Endless games instead provide deterministic spawn/action regression tests; no universal solvability claim.
- Test invalid actions, capacity/occupancy, terminal boundaries, restore, and at least 100 seeds per generator. Keep each model, rule helper, controller, and generator in separate files.
- Every mode entry point uses `rulesVersion = 1` and its generator uses `version = 1`.

## rules-board packages and games

### `modes.stacksort` — `stack_sort`

Entry points: `StackSortMode`, `StackSortGenerator`.

Ordered stacks of colored items, default capacity four and two empty buffers. Selecting a source and destination transfers the top contiguous same-color run up to available capacity only when the destination is empty or has the same top color. Reject self, empty, mismatched, and full transfers without mutation. Win when every nonempty stack is full and homogeneous. Include undo in state history if implemented; restore must include it. Generate from checked legal predecessor states and validate forward witnesses; naive shuffling is insufficient.

### `modes.arrowescape` — `arrow_escape`

Entry points: `ArrowEscapeMode`, `ArrowEscapeGenerator`.

Grid arrows have a direction and optional multi-cell footprint. Tapping an arrow removes it only if every cell in its swept path to the boundary is empty. Invalid taps do nothing. From `ArrowEscapeLevelConfig.ICE_START` the earliest-placed arrows carry `iceRemaining` layers: a tap on a frozen arrow is accepted but only cracks one layer (emitting `IceCracked`), and the arrow stays on the board until the last layer is gone. A frozen arrow still occupies its cells and still blocks other sweeps; the witness taps a frozen arrow once per layer plus once to remove it, so replay stays a win. Generate by reverse legal removal placement and replay the witness. Test mutual blockers, long footprints, edges, exposure after removal, and ice-crack taps.

### `modes.blockexit` — `block_exit`

Entry points: `BlockExitMode`, `BlockExitGenerator`.

Colored multi-cell pieces slide through completely empty swept cells and leave only through compatible exits. Movement is atomic; no clipping or partial exit. Win when all required pieces have exited. Reversible ordinary slides may support undo. Generate checked predecessor/solution paths and test narrow doors, wrong colors, long moves, and blockers.

### `modes.shapeboard` — `shape_board`

Entry points: `ShapeBoardMode`, `ShapeBoardGenerator`.

Square grid with a deterministic offered bag of shapes. Place a shape only when its complete transformed footprint fits. Clear complete rows and columns simultaneously, count overlapping cells once, and refill offers deterministically. Default endless score mode loses only when none of the offered shapes fit. Preserve bag/RNG state on restore. A finite-target variant may provide a win witness. Test line intersections, rotations, no-fit detection, and no-op rejection.

### `modes.traytriples` — `tray_triples`

Entry points: `TrayTriplesMode`, `TrayTriplesGenerator`.

Tap an exposed item into a capacity-seven tray and clear exact category triples before overflow failure. Recompute exposure after each removal/clear. From `TrayTriplesGenerator.LOCK_START` an item may carry `lockRemaining`: a locked item refuses taps (`ITEM_LOCKED`) and every completed triple thaws every still-locked board item by one. The generator caps each lock at the item's own triple index, so the witness always finds every lock thawed. Win only when board and tray are empty. Generate triples with a valid exposure/dispatch order and a real witness. Test the last tray slot completing a triple, two pending triples, hidden reveals, rejected inaccessible items, and locked items thawing in time.

### `modes.connectpairs` — `connect_pairs`

Entry points: `ConnectPairsMode`, `ConnectPairsGenerator`.

Draw ordered orthogonal paths between matching endpoints without sharing cells or crossing another color. Support erase/retrace and reject broken paths. Win when every pair is connected and all required cells are covered. Generate disjoint covering paths and derive endpoints. Test mismatched endpoints, crossings, blocked cells, retrace, and exact save/restore.

### `modes.regionlogic` — `region_logic`

Entry points: `RegionLogicMode`, `RegionLogicGenerator`.

Implement a small deterministic constraint puzzle, defaulting to 4x4 Sudoku with rows, columns, and 2x2 regions. Clues are immutable; assigning a legal value is atomic; conflicts are reported without corrupting state. Generate a solved board, remove clues under a bounded uniqueness check, and verify the solution using the same constraints. The removal budget grows with the level index (`RegionLogicGenerator.MIN_REMOVALS` upward), and both the solved grid and the removal order derive from the seed alone, so the empty-cell count rises monotonically with the level index while every level stays uniquely solvable. Test contradictions, multiple solutions where clues are insufficient, invalid assignments, 100 generated unique puzzles, and monotone clue scaling.

### `modes.mergedrop` — `merge_drop`

Entry points: `MergeDropMode`, `MergeDropGenerator`.

Implement 4x4 2048-style discrete movement. A slide moves every tile, merges each equal adjacent pair at most once per action, and spawns one seeded tile only when the board changed. Endless score continues until no move or merge is legal. State includes spawn RNG and score; restore must preserve both. Levels may carry static obstacle cells (`GridBoard.obstacles`): tiles never occupy them, slides never enter them, and spawns never target them. The starting tile count grows with the level index, and the generator only commits obstacle sets that leave at least one legal slide, so no level is born terminal. Because the mode is endless, playability is proven by simulation (`MergeDropSolver` greedy solver) rather than a witness. Test (2,2,2,2), no-op actions, full board with a legal merge, obstacle-blocked slides and spawns, maximum-tier policy, and deterministic undo/restore.

## rules-flow packages and games

### `modes.parkingloop` — `parking_loop`

Entry points: `ParkingLoopMode`, `ParkingLoopGenerator`.

Finite colored source cars, access predicate, ordered circular slots, and colored destination ports with finite demand. Dispatch into a free entrance, then advance all cars synchronously, including a full ring. Ports consume matching cars exactly once in stable port order. Win when all demand and supply are delivered; full circulation alone is not a loss. Generate compatible demand and an entry schedule, and validate using the real tick/order rules.

### `modes.pixelblaster` — `pixel_blaster`

Entry points: `PixelBlasterMode`, `PixelBlasterGenerator`.

Ordered colored blasters with finite ammo enter a moving belt. Each logical step moves slots and fires at the first exposed matching target in the configured lane; consume ammo only on an actual hit and remove exhausted blasters. Start with a continuous loop and no reserve. Recompute target exposure after every hit, prevent double hits, and generate ammo/target mass plus a legal dispatch witness. Dispatching loads the first queued blaster into the lowest free belt slot; the level is won when the target, the queue and the belt are all empty, and lost when no legal dispatch exists and no belt blaster can fire. Levels scale pixel mass with the level index and are ranked by the pixel-mass-to-dispatch ratio, color count and belt occupancy.

### `modes.cargosort` — `cargo_sort`

Entry points: `CargoSortMode`, `CargoSortGenerator`.

Cargo moves through a loop while receiving boxes remain fixed. Source queues release bounded batches; receivers accept only matching cargo up to remaining demand. Begin with loop-only behavior, no dock. Preserve per-color conservation and capacity at every tick, and generate a feasible release schedule and witness. A full but moving loop is not a failure. Levels vary loop size, batch size, color count and source count within seeded bounds; difficulty ranking uses remaining receiver demand, color count and loop size, with the ranked generator selecting the candidate closest to the curve target.

### `modes.sandpits` — `sand_pits`

Entry points: `SandPitsMode`, `SandPitsGenerator`.

Bounded integer grid of empty/wall/colored grains and separate movable receivers. Each deterministic step moves a grain at most once, bottom-up, with a documented lateral tie-break. Compatible open receiver mouths remove field grains and increment fill atomically; wrong colors never enter or fill a receiver. Incompatible or otherwise uncollectible exits are removed and counted as declared loss. Conserve `initial = field + in-flight + received + declared_loss`. Generate simple reachable chambers and replay bounded input/settle witnesses without rigid bodies.

## rules-action packages and games

### `modes.roperelease` — `rope_release`

Entry points: `RopeReleaseMode`, `RopeReleaseGenerator`.

Use a minimal fixed-step point-payload physics model: anchors/joints suspend the payload until the player cuts a selected joint; then gravity and simple barrier collision determine movement toward a receiver. No engine or full rigid-body system. Use deterministic numeric types, bounded steps, explicit tolerance, and authored topology templates with seeded bounded variation. Worlds may also carry buoyancy bubbles (`RopeBubble`: lift capped at gravity, so the payload always keeps descending) and spike hazards (`RopeSpike`: loss with `RopeLossReason.SPIKED` on contact, with a receiver hit in the same tick still winning). Templates place hazards off the authored winning line and the hazard tier rises once every `RopeReleaseGenerator.HAZARD_CYCLE` passes, so every emitted layout stays solvable by construction and its witness replay still wins. Test multi-support cuts, obstacle collision, buoyancy, spike loss, win-over-spike precedence, loss after leaving bounds, and restore mid-flight.

After a partial cut, uncut tethers constrain the payload using the shared `DistanceConstraints` projection, with bounded re-projection if a barrier and active tether conflict in the same tick. Cutting the last tether preserves current velocity. Initial uncut suspensions remain stationary. Worlds may declare optional `RopeCollectible` items collected once on contact, and `RopeSwipe` deterministically maps a `LineSegment` swipe onto crossed uncut joints in traversal order. Authored templates include a pendulum swing-and-release layout with an interleaved cut-swing-cut witness.

### `modes.collectrun` — `collect_run`

Entry points: `CollectRunMode`, `CollectRunGenerator`, `CollectRunTimedGenerator`.

Local fixed-step 2D collector with movement intent, obstacles, pickups, and explicit absorption/growth thresholds. Input changes intent; logical movement happens only in `step`, independent of frame rate. Win a finite collection objective or end a declared timed score mode. Generate reachable pickup distributions and test pause/no-op steps, threshold equality, impossible spawns, and restore.

Cardinal intent remains supported. Vector intent uses `VectorMotion` with caller-provided collision policy and horizontal-then-vertical sliding. `CollectRunGenerator` produces collect-all levels; `CollectRunTimedGenerator` produces timed score levels with tiered point values and a witness-calibrated step deadline. Timed steps resolve collection and victory before the deadline loss.

### `modes.gatebattle` — `gate_battle`

Entry points: `GateBattleMode`, `GateBattleGenerator`.

Player selects arithmetic modifier gates and firing intents. Produced integer groups advance on a fixed tick and damage finite target defense exactly once. Define gate order, rounding, caps, zero-strength, and simultaneous end conditions. Generate bounded gate/wave layouts and a scripted action/tick witness. No online economy or multiplayer.

### `modes.gatebattle` — `crowd_lanes`

Entry points: `CrowdLaneMode`, `CrowdLaneGenerator`. This separate mode composes fixed lane gates, held firing at a logical-tick cadence, bounded groups, a barrier and target health using `CrowdLaneMechanic` and the existing gate arithmetic. Groups resolve in creation order, consume barrier capacity before dealing target damage, and victory takes precedence over ammunition exhaustion. `CrowdLaneGenerator` scales across 2–3 lanes and 3–4 stages with winning and decoy gates, and validates its witness through the controller. Mode state includes input, cooldown, groups and progress for restoration.

### `modes.scenefix` — `scene_fix`

Entry points: `SceneFixMode`, `SceneFixGenerator`.

Authored local scene templates provide tools, target regions, and explicit outcomes for draw/erase/place actions. Recognition is a simple region/shape tolerance, not semantic AI. Seeded generation may vary template geometry within validated bounds. Test accepted alternate actions, wrong tools/regions, threshold boundaries, repeated actions, and reset/restore.

### `modes.nodecapture` — `node_capture`

Entry points: `NodeCaptureMode`, `NodeCaptureGenerator`.

Local graph nodes have owner, strength/cap, production cadence, and bounded outgoing directed links. Owned nodes produce; each active link launches one integer unit on cadence only when source strength is greater than one. Packets survive cancellation and have integer arrival ticks. Resolve arrivals by launch sequence: friendly reinforce to cap, hostile subtract, exact zero becomes neutral, excess hostile strength captures. Clear outgoing links on source loss. A deterministic local rival submits only legal actions. Generate connected maps and test simultaneous arrivals, route cancellation, source capture, production cap, final-packet victory, and save/replay. No networking.
