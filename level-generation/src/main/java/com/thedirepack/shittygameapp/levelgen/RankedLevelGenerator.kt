package com.thedirepack.shittygameapp.levelgen

import com.thedirepack.shittygameapp.core.DifficultyMetrics
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.LevelDifficultyEvaluator
import com.thedirepack.shittygameapp.core.ModeLevelGenerator
import com.thedirepack.shittygameapp.core.ModeState
import kotlin.math.abs

/** Generated level paired with its programmatic [DifficultyMetrics]. */
data class RankedGameLevel<S : ModeState, A>(
    val level: GameLevel<S, A>,
    val metrics: DifficultyMetrics,
    val targetDifficulty: Double,
    val candidatesEvaluated: Int,
)

/**
 * Deterministic [ModeLevelGenerator] decorator that programmatically evaluates a bounded
 * candidate pool using [evaluator] and selects the level whose difficulty score best matches
 * [curve] for `(seed, levelIndex)`.
 *
 * Works with any existing mode generator without modifying its controller or rules, and keeps
 * every generated level's verified witness intact.
 */
class RankedLevelGenerator<S : ModeState, A>(
    private val delegate: ModeLevelGenerator<S, A>,
    private val evaluator: LevelDifficultyEvaluator<S, A>,
    private val curve: DifficultyCurve = SawtoothDifficultyCurve(),
    private val candidatePoolSize: Int = DEFAULT_CANDIDATE_POOL_SIZE,
) : ModeLevelGenerator<S, A> {
    init {
        require(candidatePoolSize >= 1) { "candidatePoolSize must be >= 1" }
    }

    override val id: String = delegate.id
    override val version: Int = delegate.version

    override fun generate(seed: Long, levelIndex: Int): GameLevel<S, A> =
        generateRanked(seed, levelIndex).level

    /** Generates, ranks, and returns both the selected [GameLevel] and its [DifficultyMetrics]. */
    fun generateRanked(seed: Long, levelIndex: Int): RankedGameLevel<S, A> {
        require(levelIndex >= 0) { "levelIndex must be >= 0" }
        val target = curve.targetDifficulty(levelIndex)

        var bestLevel: GameLevel<S, A>? = null
        var bestMetrics: DifficultyMetrics? = null
        var bestDelta = Double.POSITIVE_INFINITY

        for (candidateIdx in 0 until candidatePoolSize) {
            val candidateSeed = mixCandidateSeed(seed, levelIndex, candidateIdx)
            val candidate = delegate.generate(candidateSeed, levelIndex)
            val metrics = evaluator.evaluate(candidate)
            val delta = abs(metrics.score - target)
            if (delta < bestDelta) {
                bestDelta = delta
                bestLevel = candidate
                bestMetrics = metrics
            }
        }

        val chosen = requireNotNull(bestLevel)
        val chosenMetrics = requireNotNull(bestMetrics)
        return RankedGameLevel(
            level = chosen.copy(seed = seed, levelIndex = levelIndex),
            metrics = chosenMetrics,
            targetDifficulty = target,
            candidatesEvaluated = candidatePoolSize,
        )
    }

    private fun mixCandidateSeed(seed: Long, levelIndex: Int, candidateIdx: Int): Long {
        var z = seed +
            levelIndex.toLong() * SPLITMIX_GAMMA +
            candidateIdx.toLong() * CANDIDATE_SALT
        z = (z xor (z ushr 30)) * -4658895280553007687L
        z = (z xor (z ushr 27)) * -7723592293110705685L
        return z xor (z ushr 31)
    }

    companion object {
        const val DEFAULT_CANDIDATE_POOL_SIZE = 10
        private const val SPLITMIX_GAMMA = -7046029254386353131L
        private const val CANDIDATE_SALT = 2685821657736338717L
    }
}
