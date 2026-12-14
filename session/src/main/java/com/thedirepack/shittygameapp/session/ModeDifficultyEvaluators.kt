package com.thedirepack.shittygameapp.session

import com.thedirepack.shittygameapp.core.LevelDifficultyEvaluator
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
import com.thedirepack.shittygameapp.modes.nodecapture.NodeCaptureAction
import com.thedirepack.shittygameapp.modes.nodecapture.NodeCaptureGenerator
import com.thedirepack.shittygameapp.modes.nodecapture.NodeCaptureOwner
import com.thedirepack.shittygameapp.modes.nodecapture.NodeCaptureState
import com.thedirepack.shittygameapp.modes.parkingloop.ParkingLoopAction
import com.thedirepack.shittygameapp.modes.parkingloop.ParkingLoopGenerator
import com.thedirepack.shittygameapp.modes.parkingloop.ParkingLoopState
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
                (arrowFactor * 0.50 + multiCellRatio * 0.25 + sizeFactor * 0.25).coerceIn(0.0, 1.0)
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
                (countFactor * 0.40 + layerFactor * 0.30 + catFactor * 0.30).coerceIn(0.0, 1.0)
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
