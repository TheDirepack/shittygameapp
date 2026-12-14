package com.thedirepack.shittygameapp.levelgen

import com.thedirepack.shittygameapp.core.DifficultyTier
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.ModeLevelGenerator
import com.thedirepack.shittygameapp.core.ModeState
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.core.WitnessDifficultyEvaluator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class RankedLevelGeneratorTest {
    private data class DummyState(
        val complexity: Double,
        override val outcome: Outcome = Outcome.RUNNING,
    ) : ModeState

    private class DummyGenerator : ModeLevelGenerator<DummyState, Int> {
        override val id: String = "dummy"
        override val version: Int = 1

        override fun generate(seed: Long, levelIndex: Int): GameLevel<DummyState, Int> {
            val rng = Random(seed)
            val complexity = rng.nextDouble()
            val actionCount = 1 + rng.nextInt(30)
            return GameLevel(
                gameId = "dummy",
                rulesVersion = 1,
                generatorId = id,
                generatorVersion = version,
                seed = seed,
                levelIndex = levelIndex,
                initialState = DummyState(complexity),
                witness = List(actionCount) { GameWitnessStep.Action(it) },
            )
        }
    }

    @Test
    fun rankedGeneratorIsDeterministicAndTracksTargetCurve() {
        val evaluator = WitnessDifficultyEvaluator<DummyState, Int>(
            actionScale = 30.0,
            actionWeight = 0.5,
            workWeight = 0.0,
            complexityWeight = 0.5,
            stateComplexity = { it.complexity },
        )
        val ranked = RankedLevelGenerator(
            delegate = DummyGenerator(),
            evaluator = evaluator,
            curve = MonotonicDifficultyCurve(),
            candidatePoolSize = 16,
        )

        val first0 = ranked.generateRanked(seed = 42L, levelIndex = 0)
        val second0 = ranked.generateRanked(seed = 42L, levelIndex = 0)
        assertEquals(first0, second0)
        assertEquals(0, first0.level.levelIndex)
        assertEquals(42L, first0.level.seed)

        val earlyAvg = (0..3).map { ranked.generateRanked(42L, it).metrics.score }.average()
        val lateAvg = (15..20).map { ranked.generateRanked(42L, it).metrics.score }.average()
        assertTrue("Expected late average ($lateAvg) > early average ($earlyAvg)", lateAvg > earlyAvg + 0.3)
    }

    @Test
    fun sawtoothCurveDipsOnBreatherLevels() {
        val curve = SawtoothDifficultyCurve()
        val lv4 = curve.targetDifficulty(4)
        val lv5 = curve.targetDifficulty(5)
        val lv6 = curve.targetDifficulty(6)
        assertTrue("Expected breather dip at level 5 ($lv5 < $lv4)", lv5 < lv4)
        assertTrue("Expected level 6 ($lv6) to resume above level 5 ($lv5)", lv6 > lv5)
        assertEquals(DifficultyTier.TUTORIAL, DifficultyTier.fromScore(curve.targetDifficulty(0)))
    }
}
