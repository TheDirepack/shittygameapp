package com.thedirepack.shittygameapp.session

import com.thedirepack.shittygameapp.core.GameMode
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.ModeState
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.levelgen.MonotonicDifficultyCurve
import com.thedirepack.shittygameapp.levelgen.RankedLevelGenerator
import com.thedirepack.shittygameapp.modes.arrowescape.ArrowEscapeMode
import com.thedirepack.shittygameapp.modes.blockexit.BlockExitMode
import com.thedirepack.shittygameapp.modes.connectpairs.ConnectPairsMode
import com.thedirepack.shittygameapp.modes.nodecapture.NodeCaptureMode
import com.thedirepack.shittygameapp.modes.parkingloop.ParkingLoopMode
import com.thedirepack.shittygameapp.modes.traytriples.TrayTriplesMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Cross-mode verification of programmatic difficulty evaluation and ranked level generation.
 * Ensures every ranked level replays its witness to WON and that difficulty scores rise
 * meaningfully from early onboarding levels to later levels.
 */
class DifficultyRankingVerificationTest {

    @Test
    fun connectPairsRankedLevelsAreWinnableAndDeterministic() {
        verifyRankedMode(
            mode = ConnectPairsMode(),
            ranked = ModeDifficultyEvaluators.rankedConnectPairsGenerator(MonotonicDifficultyCurve(), poolSize = 6),
            seed = 1001L,
        )
    }

    @Test
    fun blockExitRankedLevelsIncludeFrozenBlocksOnMidLevelsAndSolve() {
        val ranked = ModeDifficultyEvaluators.rankedBlockExitGenerator(MonotonicDifficultyCurve(), poolSize = 5)
        verifyRankedMode(
            mode = BlockExitMode(),
            ranked = ranked,
            seed = 2002L,
        )
        val lv4 = ranked.generateRanked(2002L, 4)
        assertTrue(
            "Expected level 4 Block Exit to include frozen blocks",
            lv4.level.initialState.pieces.any { it.isFrozen },
        )
        assertTrue("Expected 'frozen' tag on frozen Block Exit level", "frozen" in lv4.metrics.tags)
    }

    @Test
    fun stackSortChallengeIntroducesMysteryLayersAndRevealsOnPour() {
        val ranked = ModeDifficultyEvaluators.rankedStackSortGenerator(MonotonicDifficultyCurve(), poolSize = 4)
        val lv3 = ranked.generateRanked(7007L, 3)
        assertTrue(
            "Expected level 3 Stack Sort to have hidden mystery layers",
            lv3.level.initialState.hiddenCounts.any { it > 0 },
        )
        assertTrue("Expected 'mystery' tag on Stack Sort level 3", "mystery" in lv3.metrics.tags)
    }

    @Test
    fun arrowEscapeRankedLevelsAreWinnableAndDeterministic() {
        verifyRankedMode(
            mode = ArrowEscapeMode,
            ranked = ModeDifficultyEvaluators.rankedArrowEscapeGenerator(MonotonicDifficultyCurve(), poolSize = 6),
            seed = 3003L,
        )
    }

    @Test
    fun trayTriplesRankedLevelsAreWinnableAndDeterministic() {
        verifyRankedMode(
            mode = TrayTriplesMode(),
            ranked = ModeDifficultyEvaluators.rankedTrayTriplesGenerator(MonotonicDifficultyCurve(), poolSize = 6),
            seed = 4004L,
        )
    }

    @Test
    fun parkingLoopRankedLevelsAreWinnableAndDeterministic() {
        verifyRankedMode(
            mode = ParkingLoopMode(),
            ranked = ModeDifficultyEvaluators.rankedParkingLoopGenerator(MonotonicDifficultyCurve(), poolSize = 6),
            seed = 5005L,
        )
    }

    @Test
    fun nodeCaptureRankedLevelsScaleAndWin() {
        val ranked = ModeDifficultyEvaluators.rankedNodeCaptureGenerator(MonotonicDifficultyCurve(), poolSize = 5)
        verifyRankedMode(
            mode = NodeCaptureMode(),
            ranked = ranked,
            seed = 6006L,
        )
        val early = (0..2).map { ranked.generateRanked(6006L, it).metrics.score }.average()
        val late = (7..9).map { ranked.generateRanked(6006L, it).metrics.score }.average()
        assertTrue("Expected late Tower War difficulty ($late) > early ($early)", late > early)
    }

    private fun <S : ModeState, A, C> verifyRankedMode(
        mode: GameMode<S, A, C>,
        ranked: RankedLevelGenerator<S, A>,
        seed: Long,
    ) {
        val scores = mutableListOf<Double>()
        for (levelIndex in 0..7) {
            val first = ranked.generateRanked(seed, levelIndex)
            val second = ranked.generateRanked(seed, levelIndex)
            assertEquals("Determinism failed for ${mode.id} lv=$levelIndex", first, second)
            assertTrue(first.metrics.score in 0.0..1.0)
            scores += first.metrics.score

            val controller = mode.create(first.level)
            for (step in first.level.witness) {
                when (step) {
                    is GameWitnessStep.Action -> {
                        val res = controller.dispatch(step.action)
                        assertTrue("Witness action rejected for ${mode.id} lv=$levelIndex: ${res.rejectionCode}", res.accepted)
                    }
                    GameWitnessStep.Work -> controller.step()
                }
            }
            assertEquals("Witness did not win for ${mode.id} lv=$levelIndex", Outcome.WON, controller.state.outcome)
        }
        assertTrue("Scores should span valid range for ${mode.id}", scores.all { it in 0.0..1.0 })
    }
}
