package com.thedirepack.shittygameapp.session

import com.thedirepack.shittygameapp.core.LevelDifficultyEvaluator
import com.thedirepack.shittygameapp.core.SimulationOutcome
import com.thedirepack.shittygameapp.core.WitnessDifficultyEvaluator
import com.thedirepack.shittygameapp.levelgen.DifficultyCurve
import com.thedirepack.shittygameapp.levelgen.RankedLevelGenerator
import com.thedirepack.shittygameapp.levelgen.SawtoothDifficultyCurve
import com.thedirepack.shittygameapp.modes.arrowescape.ArrowEscapeAction
import com.thedirepack.shittygameapp.modes.arrowescape.ArrowEscapeGenerator
import com.thedirepack.shittygameapp.modes.arrowescape.ArrowEscapeState
import com.thedirepack.shittygameapp.modes.blockexit.BlockExitAction
import com.thedirepack.shittygameapp.modes.blockexit.BlockExitGenerator
import com.thedirepack.shittygameapp.modes.blockexit.BlockExitState
import com.thedirepack.shittygameapp.modes.connectpairs.ConnectPairsAction
import com.thedirepack.shittygameapp.modes.connectpairs.ConnectPairsGenerator
import com.thedirepack.shittygameapp.modes.connectpairs.ConnectPairsState
import com.thedirepack.shittygameapp.modes.cargosort.CargoSortAction
import com.thedirepack.shittygameapp.modes.cargosort.CargoSortGenerator
import com.thedirepack.shittygameapp.modes.cargosort.CargoSortState
import com.thedirepack.shittygameapp.modes.nodecapture.NodeCaptureAction
import com.thedirepack.shittygameapp.modes.nodecapture.NodeCaptureGenerator
import com.thedirepack.shittygameapp.modes.nodecapture.NodeCaptureOwner
import com.thedirepack.shittygameapp.modes.nodecapture.NodeCaptureState
import com.thedirepack.shittygameapp.modes.parkingloop.ParkingLoopAction
import com.thedirepack.shittygameapp.modes.parkingloop.ParkingLoopGenerator
import com.thedirepack.shittygameapp.modes.parkingloop.ParkingLoopState
import com.thedirepack.shittygameapp.modes.pixelblaster.PixelBlasterAction
import com.thedirepack.shittygameapp.modes.pixelblaster.PixelBlasterGenerator
import com.thedirepack.shittygameapp.modes.pixelblaster.PixelBlasterState
import com.thedirepack.shittygameapp.modes.regionlogic.REGION_LOGIC_CELLS
import com.thedirepack.shittygameapp.modes.regionlogic.RegionLogicAction
import com.thedirepack.shittygameapp.modes.regionlogic.RegionLogicGenerator
import com.thedirepack.shittygameapp.modes.regionlogic.RegionLogicState
import com.thedirepack.shittygameapp.modes.mergedrop.MergeDropAction
import com.thedirepack.shittygameapp.modes.mergedrop.MergeDropGenerator
import com.thedirepack.shittygameapp.modes.mergedrop.MergeDropMode
import com.thedirepack.shittygameapp.modes.mergedrop.MergeDropSolver
import com.thedirepack.shittygameapp.modes.mergedrop.MergeDropState
import com.thedirepack.shittygameapp.modes.roperelease.RopeReleaseAction
import com.thedirepack.shittygameapp.modes.roperelease.RopeReleaseGenerator
import com.thedirepack.shittygameapp.modes.roperelease.RopeReleaseState
import com.thedirepack.shittygameapp.modes.scenefix.SceneFixAction
import com.thedirepack.shittygameapp.modes.scenefix.SceneFixGenerator
import com.thedirepack.shittygameapp.modes.scenefix.SceneFixState
import com.thedirepack.shittygameapp.modes.shapeboard.ShapeBoardAction
import com.thedirepack.shittygameapp.modes.shapeboard.ShapeBoardGenerator
import com.thedirepack.shittygameapp.modes.shapeboard.ShapeBoardMode
import com.thedirepack.shittygameapp.modes.shapeboard.ShapeBoardPlacer
import com.thedirepack.shittygameapp.modes.shapeboard.ShapeBoardState
import com.thedirepack.shittygameapp.modes.stacksort.StackSortAction
import com.thedirepack.shittygameapp.modes.stacksort.StackSortChallengeGenerator
import com.thedirepack.shittygameapp.modes.stacksort.StackSortState
import com.thedirepack.shittygameapp.modes.traytriples.TrayTriplesAction
import com.thedirepack.shittygameapp.modes.traytriples.TrayTriplesGenerator
import com.thedirepack.shittygameapp.modes.traytriples.TrayTriplesState

/**
 * Canonical programmatic difficulty evaluators and ranked generator factories across modes.
 * Shared by both `:app` (live progression & difficulty badges) and `:verification`.
 */
object ModeDifficultyEvaluators {

    val connectPairsEvaluator: LevelDifficultyEvaluator<ConnectPairsState, ConnectPairsAction> =
        WitnessDifficultyEvaluator(
            actionScale = 45.0,
            actionWeight = 0.45,
            workWeight = 0.0,
            complexityWeight = 0.55,
            stateComplexity = { st ->
                val boardFactor = ((st.width * st.height) - 25.0) / 39.0
                val pairFactor = (st.pairCount - 2.0) / 6.0
                val wallFactor = st.blockedCells.size.toDouble() / (st.width * st.height).coerceAtLeast(1)
                (boardFactor * 0.45 + pairFactor * 0.40 + wallFactor * 0.15).coerceIn(0.0, 1.0)
            },
        )

    val blockExitEvaluator: LevelDifficultyEvaluator<BlockExitState, BlockExitAction> =
        WitnessDifficultyEvaluator(
            actionScale = 18.0,
            actionWeight = 0.50,
            workWeight = 0.0,
            complexityWeight = 0.50,
            stateComplexity = { st ->
                val pieceFactor = (st.pieces.size - 2.0) / 7.0
                val blockerFactor = st.pieces.count { !it.required } / 4.0
                val frozenFactor = st.pieces.sumOf { it.freezeRemaining } / 5.0
                val exitFactor = (st.exits.size - 1.0) / 5.0
                (pieceFactor * 0.35 + blockerFactor * 0.25 + frozenFactor * 0.25 + exitFactor * 0.15).coerceIn(0.0, 1.0)
            },
            tagExtractor = { st, _ ->
                if (st.pieces.any { it.isFrozen }) setOf("frozen") else emptySet()
            },
        )

    val arrowEscapeEvaluator: LevelDifficultyEvaluator<ArrowEscapeState, ArrowEscapeAction> =
        WitnessDifficultyEvaluator(
            actionScale = 16.0,
            actionWeight = 0.50,
            workWeight = 0.0,
            complexityWeight = 0.50,
            stateComplexity = { st ->
                val arrowFactor = (st.arrows.size - 3.0) / 14.0
                val multiCellRatio = if (st.arrows.isEmpty()) 0.0 else {
                    st.arrows.count { it.cells.size >= 2 }.toDouble() / st.arrows.size
                }
                val sizeFactor = ((st.width * st.height) - 25.0) / 24.0
                val iceFactor = if (st.arrows.isEmpty()) 0.0 else {
                    st.arrows.count { it.isFrozen }.toDouble() / st.arrows.size
                }
                (arrowFactor * 0.40 + multiCellRatio * 0.20 + sizeFactor * 0.20 + iceFactor * 0.20)
                    .coerceIn(0.0, 1.0)
            },
            tagExtractor = { st, _ ->
                if (st.arrows.any { it.isFrozen }) setOf("frozen") else emptySet()
            },
        )

    val trayTriplesEvaluator: LevelDifficultyEvaluator<TrayTriplesState, TrayTriplesAction> =
        WitnessDifficultyEvaluator(
            actionScale = 36.0,
            actionWeight = 0.45,
            workWeight = 0.0,
            complexityWeight = 0.55,
            stateComplexity = { st ->
                val countFactor = (st.boardItems.size - 12.0) / 36.0
                val maxLayer = (st.boardItems.maxOfOrNull { it.layer } ?: 0).toDouble()
                val layerFactor = maxLayer / 3.0
                val categories = st.boardItems.map { it.category }.distinct().size
                val catFactor = (categories - 2.0) / 7.0
                val locked = st.boardItems.filter { it.isLocked }
                val lockFactor = if (st.boardItems.isEmpty()) 0.0 else {
                    (locked.size.toDouble() / st.boardItems.size) * 0.5 +
                        (locked.maxOfOrNull { it.lockRemaining } ?: 0) / 4.0
                }
                (countFactor * 0.30 + layerFactor * 0.20 + catFactor * 0.25 + lockFactor * 0.25)
                    .coerceIn(0.0, 1.0)
            },
            tagExtractor = { st, _ ->
                if (st.boardItems.any { it.isLocked }) setOf("locked") else emptySet()
            },
        )

/**
 * Simulation-informed merge_drop difficulty. merge_drop is endless, so the simulation
 * measures *slack* (see `WitnessDifficultyEvaluator.slackMetric`): a board where the
 * greedy solver survives deep is easy, a board that kills it early is hard. The static
 * obstacle/fill complexity keeps its weight, and the witness action count is not a
 * difficulty signal here (it is a regression probe), so it carries no weight.
 */
val mergeDropEvaluator: LevelDifficultyEvaluator<MergeDropState, MergeDropAction> =
    WitnessDifficultyEvaluator(
        actionScale = 12.0,
        actionWeight = 0.0,
        workWeight = 0.0,
        complexityWeight = 0.45,
        simulator = MergeDropSolver.simulator(
            controllerFactory = { level -> MergeDropMode().create(level, null) },
            stepBudget = MergeDropSolver.DEFAULT_MERGE_SIMULATION_STEPS,
        ),
        simulationWeight = 0.55,
        simulationMetric = { WitnessDifficultyEvaluator.slackMetric(it, MERGE_SIMULATION_SCALE) },
        stateComplexity = { st ->
            val cells = (st.board.width * st.board.height).coerceAtLeast(1)
            val obstacleFactor = st.board.obstacles.size.toDouble() / cells
            val filled = st.board.items.sumOf { it.cells.size }.toDouble() / cells
            (obstacleFactor * 0.6 + filled * 0.4).coerceIn(0.0, 1.0)
        },
        tagExtractor = { st, report ->
            buildSet {
                if (st.board.obstacles.isNotEmpty()) add("obstacles")
                if (report != null && report.outcome == SimulationOutcome.LOST) add("simulated-loss")
            }
        },
    )

/**
 * Simulation-informed shape_board difficulty, same slack semantics as merge_drop: a
 * hand that survives many greedy placements is easy, a hand that jams early is hard.
 */
val shapeBoardEvaluator: LevelDifficultyEvaluator<ShapeBoardState, ShapeBoardAction> =
    WitnessDifficultyEvaluator(
        actionScale = 30.0,
        actionWeight = 0.0,
        workWeight = 0.0,
        complexityWeight = 0.45,
        simulator = ShapeBoardPlacer.simulator(
            controllerFactory = { level -> ShapeBoardMode().create(level, null) },
            stepBudget = ShapeBoardPlacer.DEFAULT_SHAPE_SIMULATION_STEPS,
        ),
        simulationWeight = 0.55,
        simulationMetric = { WitnessDifficultyEvaluator.slackMetric(it, SHAPE_SIMULATION_SCALE) },
        stateComplexity = { st ->
            val cells = (st.grid.size * st.grid.size).coerceAtLeast(1)
            val filled = st.grid.occupied.size.toDouble() / cells
            val offerFactor = ((st.offers.size - 1) / 2.0).coerceIn(0.0, 1.0)
            (filled * 0.7 + offerFactor * 0.3).coerceIn(0.0, 1.0)
        },
    )

/** Greedy merge_drop survival depth that counts as zero slack. */
const val MERGE_SIMULATION_SCALE = 60.0

/** Greedy shape_board placement depth that counts as zero slack. */
const val SHAPE_SIMULATION_SCALE = 40.0

/**
 * region_logic difficulty: the share of cells the player must fill. Every level is
 * uniquely solvable and its witness replays, so the empty ratio is the whole signal.
 */
val regionLogicEvaluator: LevelDifficultyEvaluator<RegionLogicState, RegionLogicAction> =
    WitnessDifficultyEvaluator(
        actionScale = 16.0,
        actionWeight = 0.40,
        workWeight = 0.0,
        complexityWeight = 0.60,
        stateComplexity = { st ->
            val empty = st.cells.count { it == 0 }.toDouble()
            (empty / REGION_LOGIC_CELLS).coerceIn(0.0, 1.0)
        },
    )

/**
 * scene_fix difficulty: fixes to complete relative to the mistakes the player may
 * make, plus the number of decoy tools and regions on offer. The witness is verified
 * by the generator (a failed template fails fast), so the decoy/ratio signals are the
 * whole story.
 */
val sceneFixEvaluator: LevelDifficultyEvaluator<SceneFixState, SceneFixAction> =
    WitnessDifficultyEvaluator(
        actionScale = 8.0,
        actionWeight = 0.40,
        workWeight = 0.0,
        complexityWeight = 0.60,
        stateComplexity = { st ->
            val fixFactor = (st.fixes.size - 2.0) / 5.0
            val mistakeTightness = (3.0 - st.maxMistakes) / 2.0
            val decoyFactor = ((st.tools.size + st.regions.size - st.fixes.size * 2) / 6.0)
                .coerceIn(0.0, 1.0)
            (fixFactor.coerceIn(0.0, 1.0) * 0.35 +
                mistakeTightness.coerceIn(0.0, 1.0) * 0.35 +
                decoyFactor * 0.30).coerceIn(0.0, 1.0)
        },
    )

/**
 * cargo_sort difficulty: total remaining receiver demand relative to the number of
 * release decisions, plus color count and loop length. The witness is verified by the
 * generator, so the demand/release ratio is the signal.
 */
val cargoSortEvaluator: LevelDifficultyEvaluator<CargoSortState, CargoSortAction> =
    WitnessDifficultyEvaluator(
        actionScale = 16.0,
        actionWeight = 0.40,
        workWeight = 0.0,
        complexityWeight = 0.60,
        stateComplexity = { st ->
            val demand = st.receivers.sumOf { it.demand - it.delivered }
            val colors = st.receivers.map { it.color }.distinct().size
            val colorFactor = ((colors - 1) / 3.0).coerceIn(0.0, 1.0)
            val demandFactor = (demand - 8.0) / 24.0
            val loopFactor = (st.loopSize - 8.0) / 4.0
            (demandFactor.coerceIn(0.0, 1.0) * 0.55 + colorFactor * 0.25 + loopFactor.coerceIn(0.0, 1.0) * 0.20)
                .coerceIn(0.0, 1.0)
        },
    )

/**
 * pixel_blaster difficulty: how much pixel mass the belt must clear relative to the
 * number of dispatch decisions, plus the color count. The witness is verified by the
 * generator, so the mass/dispatch ratio is the signal.
 */
val pixelBlasterEvaluator: LevelDifficultyEvaluator<PixelBlasterState, PixelBlasterAction> =
    WitnessDifficultyEvaluator(
        actionScale = 24.0,
        actionWeight = 0.45,
        workWeight = 0.0,
        complexityWeight = 0.55,
        stateComplexity = { st ->
            val pixels = st.target.pixels.count { it != null }
            val colors = st.target.pixels.filterNotNull().map { it.value }.distinct().size
            val colorFactor = ((colors - 3) / 2.0).coerceIn(0.0, 1.0)
            val massFactor = (pixels - 24.0) / 40.0
            val beltFactor = (st.belt.count { it != null } / (st.belt.size / 2.0)).coerceIn(0.0, 1.0)
            (massFactor.coerceIn(0.0, 1.0) * 0.45 + colorFactor * 0.30 + beltFactor * 0.25)
                .coerceIn(0.0, 1.0)
        },
    )

val ropeReleaseEvaluator: LevelDifficultyEvaluator<RopeReleaseState, RopeReleaseAction> =
        WitnessDifficultyEvaluator(
            actionScale = 3.0,
            workScale = 400.0,
            actionWeight = 0.30,
            workWeight = 0.20,
            complexityWeight = 0.50,
            stateComplexity = { st ->
                val spikeFactor = (st.world.spikes.size / 4.0).coerceAtMost(1.0)
                val bubbleFactor = (st.world.bubbles.size / 3.0).coerceAtMost(1.0)
                val jointFactor = ((st.joints.size - 1) / 2.0).coerceIn(0.0, 1.0)
                val starFactor = (st.world.collectibles.size / 3.0).coerceIn(0.0, 1.0)
                (spikeFactor * 0.35 + bubbleFactor * 0.25 + jointFactor * 0.20 + starFactor * 0.20)
                    .coerceIn(0.0, 1.0)
            },
            tagExtractor = { st, _ ->
                buildSet {
                    if (st.world.spikes.isNotEmpty()) add("spikes")
                    if (st.world.bubbles.isNotEmpty()) add("floaters")
                }
            },
        )

    val parkingLoopEvaluator: LevelDifficultyEvaluator<ParkingLoopState, ParkingLoopAction> =
        WitnessDifficultyEvaluator(
            actionScale = 14.0,
            workScale = 60.0,
            actionWeight = 0.35,
            workWeight = 0.20,
            complexityWeight = 0.45,
            stateComplexity = { st ->
                val demand = st.ports.sumOf { it.remainingDemand }
                val demandFactor = (demand - 3.0) / 15.0
                val colorCount = st.ports.map { it.color }.distinct().size
                val colorFactor = (colorCount - 1.0) / 4.0
                val slotFactor = (st.slotCount - 6.0) / 10.0
                (demandFactor * 0.45 + colorFactor * 0.35 + slotFactor * 0.20).coerceIn(0.0, 1.0)
            },
        )

    val nodeCaptureEvaluator: LevelDifficultyEvaluator<NodeCaptureState, NodeCaptureAction> =
        WitnessDifficultyEvaluator(
            actionScale = 18.0,
            workScale = 160.0,
            actionWeight = 0.35,
            workWeight = 0.20,
            complexityWeight = 0.45,
            stateComplexity = { st ->
                val nodeFactor = (st.nodes.size - 6.0) / 4.0
                val enemyStrength = st.nodes
                    .filter { it.owner != NodeCaptureOwner.PLAYER }
                    .sumOf { it.strength }
                val strengthFactor = (enemyStrength - 4.0) / 20.0
                val rivalCount = st.nodes.count { it.owner == NodeCaptureOwner.RIVAL }
                val rivalFactor = (rivalCount - 1.0) / 2.0
                (nodeFactor * 0.45 + strengthFactor * 0.45 + rivalFactor * 0.10).coerceIn(0.0, 1.0)
            },
        )

    val stackSortEvaluator: LevelDifficultyEvaluator<StackSortState, StackSortAction> =
        WitnessDifficultyEvaluator(
            actionScale = 40.0,
            actionWeight = 0.45,
            workWeight = 0.0,
            complexityWeight = 0.55,
            stateComplexity = { st ->
                val nonEmpty = st.stacks.filter { it.isNotEmpty() }
                val colorCount = nonEmpty.flatten().distinct().size
                val colorFactor = (colorCount - 3.0) / 6.0
                var transitions = 0
                for (stack in nonEmpty) {
                    for (i in 1 until stack.size) {
                        if (stack[i] != stack[i - 1]) transitions++
                    }
                }
                val maxTransitions = (nonEmpty.size * 3).coerceAtLeast(1)
                val entropyFactor = transitions.toDouble() / maxTransitions
                val hiddenFactor = st.hiddenCounts.sum().toDouble() / (nonEmpty.size * 2).coerceAtLeast(1)
                (colorFactor * 0.45 + entropyFactor * 0.35 + hiddenFactor * 0.20).coerceIn(0.0, 1.0)
            },
            tagExtractor = { st, _ ->
                if (st.hiddenCounts.any { it > 0 }) setOf("mystery") else emptySet()
            },
        )

    fun rankedConnectPairsGenerator(
        curve: DifficultyCurve = SawtoothDifficultyCurve(),
        poolSize: Int = 10,
    ): RankedLevelGenerator<ConnectPairsState, ConnectPairsAction> =
        RankedLevelGenerator(ConnectPairsGenerator(), connectPairsEvaluator, curve, poolSize)

    fun rankedBlockExitGenerator(
        curve: DifficultyCurve = SawtoothDifficultyCurve(),
        poolSize: Int = 8,
    ): RankedLevelGenerator<BlockExitState, BlockExitAction> =
        RankedLevelGenerator(BlockExitGenerator(), blockExitEvaluator, curve, poolSize)

    fun rankedArrowEscapeGenerator(
        curve: DifficultyCurve = SawtoothDifficultyCurve(),
        poolSize: Int = 10,
    ): RankedLevelGenerator<ArrowEscapeState, ArrowEscapeAction> =
        RankedLevelGenerator(ArrowEscapeGenerator(), arrowEscapeEvaluator, curve, poolSize)

    fun rankedTrayTriplesGenerator(
        curve: DifficultyCurve = SawtoothDifficultyCurve(),
        poolSize: Int = 10,
    ): RankedLevelGenerator<TrayTriplesState, TrayTriplesAction> =
        RankedLevelGenerator(TrayTriplesGenerator(), trayTriplesEvaluator, curve, poolSize)

    fun rankedMergeDropGenerator(
        curve: DifficultyCurve = SawtoothDifficultyCurve(),
        poolSize: Int = 10,
    ): RankedLevelGenerator<MergeDropState, MergeDropAction> =
        RankedLevelGenerator(MergeDropGenerator(), mergeDropEvaluator, curve, poolSize)

    fun rankedRopeReleaseGenerator(
        curve: DifficultyCurve = SawtoothDifficultyCurve(),
        poolSize: Int = 8,
    ): RankedLevelGenerator<RopeReleaseState, RopeReleaseAction> =
        RankedLevelGenerator(RopeReleaseGenerator(), ropeReleaseEvaluator, curve, poolSize)

    fun rankedShapeBoardGenerator(
        curve: DifficultyCurve = SawtoothDifficultyCurve(),
        poolSize: Int = 10,
    ): RankedLevelGenerator<ShapeBoardState, ShapeBoardAction> =
        RankedLevelGenerator(ShapeBoardGenerator(), shapeBoardEvaluator, curve, poolSize)

    fun rankedRegionLogicGenerator(
        curve: DifficultyCurve = SawtoothDifficultyCurve(),
        poolSize: Int = 10,
    ): RankedLevelGenerator<RegionLogicState, RegionLogicAction> =
        RankedLevelGenerator(RegionLogicGenerator(), regionLogicEvaluator, curve, poolSize)

    fun rankedPixelBlasterGenerator(
        curve: DifficultyCurve = SawtoothDifficultyCurve(),
        poolSize: Int = 8,
    ): RankedLevelGenerator<PixelBlasterState, PixelBlasterAction> =
        RankedLevelGenerator(PixelBlasterGenerator(), pixelBlasterEvaluator, curve, poolSize)

    fun rankedCargoSortGenerator(
        curve: DifficultyCurve = SawtoothDifficultyCurve(),
        poolSize: Int = 8,
    ): RankedLevelGenerator<CargoSortState, CargoSortAction> =
        RankedLevelGenerator(CargoSortGenerator(), cargoSortEvaluator, curve, poolSize)

    fun rankedSceneFixGenerator(
        curve: DifficultyCurve = SawtoothDifficultyCurve(),
        poolSize: Int = 10,
    ): RankedLevelGenerator<SceneFixState, SceneFixAction> =
        RankedLevelGenerator(SceneFixGenerator(), sceneFixEvaluator, curve, poolSize)

    fun rankedParkingLoopGenerator(
        curve: DifficultyCurve = SawtoothDifficultyCurve(),
        poolSize: Int = 10,
    ): RankedLevelGenerator<ParkingLoopState, ParkingLoopAction> =
        RankedLevelGenerator(ParkingLoopGenerator(), parkingLoopEvaluator, curve, poolSize)

    fun rankedNodeCaptureGenerator(
        curve: DifficultyCurve = SawtoothDifficultyCurve(),
        poolSize: Int = 6,
    ): RankedLevelGenerator<NodeCaptureState, NodeCaptureAction> =
        RankedLevelGenerator(NodeCaptureGenerator(), nodeCaptureEvaluator, curve, poolSize)

    fun rankedStackSortGenerator(
        curve: DifficultyCurve = SawtoothDifficultyCurve(),
        poolSize: Int = 8,
    ): RankedLevelGenerator<StackSortState, StackSortAction> =
        RankedLevelGenerator(StackSortChallengeGenerator(), stackSortEvaluator, curve, poolSize)
}
