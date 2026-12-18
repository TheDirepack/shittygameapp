package com.thedirepack.shittygameapp.core

/**
 * Terminal classification of one simulated run.
 *
 * - [WON]: the simulation reached the game's win outcome.
 * - [LOST]: the simulation reached a loss outcome.
 * - [RUNNING]: the simulation stopped while the game was still running (policy gave
 *   up, or the search found no progress).
 * - [BUDGET_EXHAUSTED]: the search space was not fully explored within its budget, so
 *   "no win exists" is *not* proven — the level is unproven, not unsolvable.
 */
enum class SimulationOutcome { WON, LOST, RUNNING, BUDGET_EXHAUSTED }

/**
 * Result of simulating one [GameLevel]. [steps] is the found script in execution
 * order (actions and work steps); [actionCount] and [workCount] break it down for
 * difficulty scoring. [nodesVisited] and [searchExhausted] describe how much of the
 * space the search covered, so a caller can tell a proven dead end from a truncated
 * search.
 */
data class LevelSimulationReport(
    val outcome: SimulationOutcome,
    val steps: List<GameWitnessStep<Any?>> = emptyList(),
    val nodesVisited: Int = 0,
    val searchExhausted: Boolean = false,
    val score: Long = 0L,
) {
    val actionCount: Int get() = steps.count { it is GameWitnessStep.Action }
    val workCount: Int get() = steps.count { it === GameWitnessStep.Work }

    /** True only when the simulation proved a win. */
    val isProvenWin: Boolean get() = outcome == SimulationOutcome.WON

    /**
     * True when the search proved no win exists within its budget. A truncated search
     * ([SimulationOutcome.BUDGET_EXHAUSTED]) proves nothing either way.
     */
    val isProvenDeadEnd: Boolean
        get() = outcome == SimulationOutcome.LOST ||
            (outcome == SimulationOutcome.RUNNING && searchExhausted)
}