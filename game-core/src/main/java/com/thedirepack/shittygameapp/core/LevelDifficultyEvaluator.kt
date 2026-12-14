package com.thedirepack.shittygameapp.core

/** Pure programmatic evaluator that ranks a generated [GameLevel] by difficulty. */
fun interface LevelDifficultyEvaluator<S : ModeState, A> {
    fun evaluate(level: GameLevel<S, A>): DifficultyMetrics
}

/**
 * Universal witness-plus-complexity evaluator usable with any [GameLevel].
 *
 * Combines:
 * - normalized witness action count (`witnessActions / actionScale`),
 * - normalized witness work steps (`witnessWorkSteps / workScale`), and
 * - an optional mode-specific [stateComplexity] extractor returning `0.0..1.0`.
 */
class WitnessDifficultyEvaluator<S : ModeState, A>(
    private val actionScale: Double = 24.0,
    private val workScale: Double = 60.0,
    private val actionWeight: Double = 0.45,
    private val workWeight: Double = 0.10,
    private val complexityWeight: Double = 0.45,
    private val stateComplexity: (S) -> Double = { 0.5 },
    private val tagExtractor: (S, Int) -> Set<String> = { _, _ -> emptySet() },
) : LevelDifficultyEvaluator<S, A> {
    init {
        require(actionScale > 0.0) { "actionScale must be > 0" }
        require(workScale > 0.0) { "workScale must be > 0" }
        val totalWeight = actionWeight + workWeight + complexityWeight
        require(totalWeight > 0.0) { "weights must sum to > 0" }
    }

    override fun evaluate(level: GameLevel<S, A>): DifficultyMetrics {
        var actions = 0
        var work = 0
        for (step in level.witness) {
            when (step) {
                is GameWitnessStep.Action -> actions++
                GameWitnessStep.Work -> work++
            }
        }
        val normActions = (actions.toDouble() / actionScale).coerceIn(0.0, 1.0)
        val normWork = (work.toDouble() / workScale).coerceIn(0.0, 1.0)
        val complexity = stateComplexity(level.initialState).coerceIn(0.0, 1.0)

        val totalWeight = actionWeight + workWeight + complexityWeight
        val score = (
            (normActions * actionWeight) +
                (normWork * workWeight) +
                (complexity * complexityWeight)
            ) / totalWeight
        val clampedScore = score.coerceIn(0.0, 1.0)
        return DifficultyMetrics(
            score = clampedScore,
            tier = DifficultyTier.fromScore(clampedScore),
            witnessActions = actions,
            witnessWorkSteps = work,
            stateComplexity = complexity,
            tags = tagExtractor(level.initialState, actions),
        )
    }
}
