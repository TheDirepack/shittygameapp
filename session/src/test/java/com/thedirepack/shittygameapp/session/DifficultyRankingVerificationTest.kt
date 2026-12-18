package com.thedirepack.shittygameapp.session

import com.thedirepack.shittygameapp.core.GameMode
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.ModeState
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.levelgen.MonotonicDifficultyCurve
import com.thedirepack.shittygameapp.levelgen.RankedLevelGenerator
import com.thedirepack.shittygameapp.modes.arrowescape.ArrowEscapeLevelConfig
import com.thedirepack.shittygameapp.modes.arrowescape.ArrowEscapeMode
import com.thedirepack.shittygameapp.modes.blockexit.BlockExitMode
import com.thedirepack.shittygameapp.modes.cargosort.CargoSortMode
import com.thedirepack.shittygameapp.modes.connectpairs.ConnectPairsMode
import com.thedirepack.shittygameapp.modes.mergedrop.MergeDropMode
import com.thedirepack.shittygameapp.modes.mergedrop.MergeDropSolver
import com.thedirepack.shittygameapp.modes.nodecapture.NodeCaptureMode
import com.thedirepack.shittygameapp.modes.parkingloop.ParkingLoopMode
import com.thedirepack.shittygameapp.modes.pixelblaster.PixelBlasterMode
import com.thedirepack.shittygameapp.modes.regionlogic.RegionLogicMode
import com.thedirepack.shittygameapp.modes.regionlogic.RegionLogicSolver
import com.thedirepack.shittygameapp.modes.roperelease.RopeReleaseGenerator
import com.thedirepack.shittygameapp.modes.roperelease.RopeReleaseMode
import com.thedirepack.shittygameapp.modes.scenefix.SceneFixMode
import com.thedirepack.shittygameapp.modes.shapeboard.ShapeBoardMode
import com.thedirepack.shittygameapp.modes.shapeboard.ShapeBoardPlacer
import com.thedirepack.shittygameapp.modes.traytriples.TrayTriplesGenerator
import com.thedirepack.shittygameapp.modes.traytriples.TrayTriplesMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Cross-mode verification of programmatic difficulty evaluation and ranked level generation.
 * Ensures every ranked level replays its witness to WON, that simulation-verified endless
 * levels survive their mode's solver, and that difficulty scores rise meaningfully from
 * early onboarding levels to later levels.
 */
class DifficultyRankingVerificationTest {

    private companion object {
        /** Greedy merge_drop survival depth every generated level must exceed. */
        const val SURVIVE_MIN_STEPS = 8
    }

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

    @Test
    fun arrowEscapeFreezesArrowsOnLaterRankedLevels() {
        val ranked = ModeDifficultyEvaluators.rankedArrowEscapeGenerator(MonotonicDifficultyCurve(), poolSize = 6)
        val iceLevel = ranked.generateRanked(8008L, ArrowEscapeLevelConfig.ICE_START)
        assertTrue(
            "expected frozen arrows at the first ice level",
            iceLevel.level.initialState.arrows.any { it.isFrozen },
        )
        assertTrue("expected 'frozen' tag", "frozen" in iceLevel.metrics.tags)
        val plain = ranked.generateRanked(8008L, 0)
        assertTrue("early levels have no ice", plain.level.initialState.arrows.none { it.isFrozen })
    }

    @Test
    fun trayTriplesLocksTilesOnLaterRankedLevels() {
        val ranked = ModeDifficultyEvaluators.rankedTrayTriplesGenerator(MonotonicDifficultyCurve(), poolSize = 6)
        val locked = ranked.generateRanked(9009L, TrayTriplesGenerator.LOCK_START + 3)
        assertTrue(
            "expected locked tiles at the lock level",
            locked.level.initialState.boardItems.any { it.isLocked },
        )
        assertTrue("expected 'locked' tag", "locked" in locked.metrics.tags)
        val plain = ranked.generateRanked(9009L, 0)
        assertTrue("early levels have no locks", plain.level.initialState.boardItems.none { it.isLocked })
    }

    @Test
    fun mergeDropRankedLevelsStayPlayableUnderSimulation() {
        val ranked = ModeDifficultyEvaluators.rankedMergeDropGenerator(MonotonicDifficultyCurve(), poolSize = 6)
        for (levelIndex in 0..7) {
            val first = ranked.generateRanked(4242L, levelIndex)
            val second = ranked.generateRanked(4242L, levelIndex)
            assertEquals("Determinism failed for merge_drop lv=$levelIndex", first, second)
            assertTrue(first.metrics.score in 0.0..1.0)
            val report = MergeDropSolver.simulator({ level -> MergeDropMode().create(level, null) })
                .simulate(first.level)
            assertTrue(
                "merge_drop lv=$levelIndex must survive the greedy solver, got $report",
                report.steps.size >= SURVIVE_MIN_STEPS,
            )
        }
        val early = (0..2).map { ranked.generateRanked(4242L, it).metrics.score }.average()
        val late = (7..9).map { ranked.generateRanked(4242L, it).metrics.score }.average()
        assertTrue("Expected late merge_drop difficulty ($late) > early ($early)", late > early)
    }

    @Test
    fun shapeBoardRankedLevelsStayPlayableUnderSimulation() {
        val ranked = ModeDifficultyEvaluators.rankedShapeBoardGenerator(MonotonicDifficultyCurve(), poolSize = 6)
        for (levelIndex in 0..7) {
            val first = ranked.generateRanked(5150L, levelIndex)
            assertEquals(
                "Determinism failed for shape_board lv=$levelIndex",
                first,
                ranked.generateRanked(5150L, levelIndex),
            )
            val report = ShapeBoardPlacer.simulator({ level -> ShapeBoardMode().create(level, null) })
                .simulate(first.level)
            assertTrue(
                "shape_board lv=$levelIndex must accept at least one placement, got $report",
                report.steps.size >= 1,
            )
        }
    }

    @Test
    fun ropeReleaseRankedLevelsReplayWitnessWinsWithHazards() {
        val ranked = ModeDifficultyEvaluators.rankedRopeReleaseGenerator(MonotonicDifficultyCurve(), poolSize = 5)
        verifyRankedMode(
            mode = RopeReleaseMode(),
            ranked = ranked,
            seed = 6161L,
        )
        val hazardLevel = ranked.generateRanked(6161L, 4 * RopeReleaseGenerator.HAZARD_CYCLE)
        val world = hazardLevel.level.initialState.world
        assertTrue(
            "hazard cycle adds bubbles or spikes",
            world.bubbles.isNotEmpty() || world.spikes.isNotEmpty(),
        )
        val tags = hazardLevel.metrics.tags
        assertTrue("expected 'floaters' or 'spikes' tag, got $tags", "floaters" in tags || "spikes" in tags)
    }

    @Test
    fun regionLogicRankedLevelsAreUniquelySolvableAndDeterministic() {
        val ranked = ModeDifficultyEvaluators.rankedRegionLogicGenerator(MonotonicDifficultyCurve(), poolSize = 6)
        val emptyCounts = mutableListOf<Int>()
        for (levelIndex in 0..7) {
            val first = ranked.generateRanked(7202L, levelIndex)
            val second = ranked.generateRanked(7202L, levelIndex)
            assertEquals("Determinism failed for region_logic lv=$levelIndex", first, second)
            assertTrue(first.metrics.score in 0.0..1.0)
            val puzzle = first.level.initialState.cells
            assertTrue(
                "region_logic lv=$levelIndex must stay uniquely solvable",
                RegionLogicSolver.countSolutions(puzzle, limit = 2) == 1,
            )
            val controller = RegionLogicMode().create(first.level)
            for (step in first.level.witness) {
                when (step) {
                    is GameWitnessStep.Action -> {
                        val res = controller.dispatch(step.action)
                        assertTrue("Witness rejected for region_logic lv=$levelIndex: ${res.rejectionCode}", res.accepted)
                    }
                    GameWitnessStep.Work -> controller.step()
                }
            }
            assertEquals("Witness did not win for region_logic lv=$levelIndex", Outcome.WON, controller.state.outcome)
            emptyCounts += puzzle.count { it == 0 }
        }
        assertTrue(
            "empty-cell count must not fall as levels rise: $emptyCounts",
            emptyCounts.zipWithNext().all { (a, b) -> b >= a },
        )
    }

    @Test
    fun pixelBlasterRankedLevelsReplayWinsAndAreDeterministic() {
        val ranked = ModeDifficultyEvaluators.rankedPixelBlasterGenerator(MonotonicDifficultyCurve(), poolSize = 5)
        verifyRankedMode(
            mode = PixelBlasterMode(),
            ranked = ranked,
            seed = 8203L,
        )
    }

    @Test
    fun pixelBlasterDifficultyRisesWithTheLevelIndex() {
        val ranked = ModeDifficultyEvaluators.rankedPixelBlasterGenerator(MonotonicDifficultyCurve(), poolSize = 6)
        val early = (0..2).map { ranked.generateRanked(8203L, it).metrics.score }.average()
        val late = (7..9).map { ranked.generateRanked(8203L, it).metrics.score }.average()
        assertTrue("Expected late pixel_blaster difficulty ($late) > early ($early)", late > early)
    }

    @Test
    fun cargoSortRankedLevelsReplayWinsAndAreDeterministic() {
        val ranked = ModeDifficultyEvaluators.rankedCargoSortGenerator(MonotonicDifficultyCurve(), poolSize = 6)
        verifyRankedMode(
            mode = CargoSortMode(),
            ranked = ranked,
            seed = 9304L,
        )
    }

    @Test
    fun cargoSortDifficultyRisesWithTheLevelIndex() {
        val ranked = ModeDifficultyEvaluators.rankedCargoSortGenerator(MonotonicDifficultyCurve(), poolSize = 6)
        val early = (0..2).map { ranked.generateRanked(9304L, it).metrics.score }.average()
        val late = (7..9).map { ranked.generateRanked(9304L, it).metrics.score }.average()
        assertTrue("Expected late cargo_sort difficulty ($late) > early ($early)", late > early)
    }

    @Test
    fun sceneFixRankedLevelsReplayWinsAndAreDeterministic() {
        val ranked = ModeDifficultyEvaluators.rankedSceneFixGenerator(MonotonicDifficultyCurve(), poolSize = 6)
        verifyRankedMode(
            mode = SceneFixMode(),
            ranked = ranked,
            seed = 10405L,
        )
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
