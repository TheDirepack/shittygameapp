package com.thedirepack.shittygameapp.core

/**
 * Programmatic difficulty analysis for a generated [GameLevel].
 *
 * [score] is normalized to `0.0..1.0` (0 = trivial onboarding, 1 = expert).
 * [witnessActions] and [witnessWorkSteps] are measured directly from the level's verified witness.
 * [stateComplexity] is a normalized `0.0..1.0` structural complexity signal of the initial state.
 */
data class DifficultyMetrics(
    val score: Double,
    val tier: DifficultyTier,
    val witnessActions: Int,
    val witnessWorkSteps: Int,
    val stateComplexity: Double,
    val tags: Set<String> = emptySet(),
) {
    init {
        require(score in 0.0..1.0) { "difficulty score must be in 0.0..1.0, was $score" }
        require(witnessActions >= 0) { "witnessActions must be >= 0" }
        require(witnessWorkSteps >= 0) { "witnessWorkSteps must be >= 0" }
        require(stateComplexity in 0.0..1.0) { "stateComplexity must be in 0.0..1.0" }
    }
}
