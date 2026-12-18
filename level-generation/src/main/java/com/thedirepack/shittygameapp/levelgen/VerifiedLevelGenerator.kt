package com.thedirepack.shittygameapp.levelgen

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.LevelSimulationReport
import com.thedirepack.shittygameapp.core.LevelSimulator
import com.thedirepack.shittygameapp.core.ModeLevelGenerator
import com.thedirepack.shittygameapp.core.ModeState

/**
 * How a candidate level passes the simulator's playability check.
 *
 * - [WinRequired]: the simulation must find a winning script (finite modes).
 * - [SurviveSteps]: the simulation must play at least [minSteps] without losing
 *   (endless/score modes, where a win does not exist).
 */
sealed interface SolvabilityRequirement {
    data object WinRequired : SolvabilityRequirement

    data class SurviveSteps(val minSteps: Int) : SolvabilityRequirement {
        init {
            require(minSteps >= 0) { "minSteps must be non-negative" }
        }
    }
}

/** A candidate that passed verification, kept for diagnostics and tests. */
data class VerifiedCandidate<S : ModeState, A>(
    val level: GameLevel<S, A>,
    val report: LevelSimulationReport,
    val candidateIndex: Int,
)

/**
 * Deterministic [ModeLevelGenerator] decorator that only emits levels its simulator
 * proves playable.
 *
 * Each candidate comes from the delegate on its own derived seed; the simulator then
 * actually plays the candidate. A candidate that fails [requirement] is discarded and
 * the next candidate is tried, up to [maxCandidates]. Generation stays deterministic
 * and bounded: the same `(seed, levelIndex)` always tries the same candidate seeds in
 * the same order and emits the same level, and a failure to verify anything is a loud
 * `IllegalStateException` instead of an unsolvable level.
 *
 * Works with any existing mode generator and controller without modifying them.
 */
class VerifiedLevelGenerator<S : ModeState, A>(
    private val delegate: ModeLevelGenerator<S, A>,
    private val simulator: LevelSimulator<S, A>,
    private val requirement: SolvabilityRequirement = SolvabilityRequirement.WinRequired,
    private val maxCandidates: Int = DEFAULT_MAX_CANDIDATES,
) : ModeLevelGenerator<S, A> {
    init {
        require(maxCandidates >= 1) { "maxCandidates must be >= 1" }
    }

    override val id: String = delegate.id
    override val version: Int = delegate.version

    override fun generate(seed: Long, levelIndex: Int): GameLevel<S, A> =
        generateVerified(seed, levelIndex).level

    /**
     * Generates and returns the first candidate that passes verification together with
     * its [LevelSimulationReport], so callers can log how playability was proven.
     */
    fun generateVerified(seed: Long, levelIndex: Int): VerifiedCandidate<S, A> {
        require(levelIndex >= 0) { "levelIndex must be non-negative" }
        for (candidateIndex in 0 until maxCandidates) {
            val candidateSeed = mixCandidateSeed(seed, levelIndex, candidateIndex)
            val candidate = delegate.generate(candidateSeed, levelIndex)
            val report = simulator.simulate(candidate)
            if (satisfies(report)) {
                return VerifiedCandidate(
                    level = candidate.copy(seed = seed, levelIndex = levelIndex),
                    report = report,
                    candidateIndex = candidateIndex,
                )
            }
        }
        throw IllegalStateException(
            "generator ${delegate.id} produced no verified level for seed=$seed " +
                "levelIndex=$levelIndex within $maxCandidates candidates " +
                "(requirement=$requirement)",
        )
    }

    private fun satisfies(report: LevelSimulationReport): Boolean = when (requirement) {
        SolvabilityRequirement.WinRequired -> report.isProvenWin
        is SolvabilityRequirement.SurviveSteps ->
            report.outcome != com.thedirepack.shittygameapp.core.SimulationOutcome.LOST &&
                report.steps.size >= requirement.minSteps
    }

    private fun mixCandidateSeed(seed: Long, levelIndex: Int, candidateIndex: Int): Long {
        var z = seed +
            levelIndex.toLong() * SPLITMIX_GAMMA +
            candidateIndex.toLong() * CANDIDATE_SALT
        z = (z xor (z ushr 30)) * -4658895280553007687L
        z = (z xor (z ushr 27)) * -7723592293110705685L
        return z xor (z ushr 31)
    }

    companion object {
        const val DEFAULT_MAX_CANDIDATES = 12
        private const val SPLITMIX_GAMMA = -7046029254386353131L
        private const val CANDIDATE_SALT = 2685821657736338717L
    }
}