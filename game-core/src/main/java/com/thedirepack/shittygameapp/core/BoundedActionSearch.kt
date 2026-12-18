package com.thedirepack.shittygameapp.core

import java.util.ArrayDeque

/**
 * Deterministic bounded breadth-first search over a [LevelSearchSpace].
 *
 * Finds a winning script of [GameWitnessStep]s for a finite mode, or proves none exists
 * within [nodeBudget]. Traversal is breadth-first in stable successor order, so the
 * shortest winning script is found first and the same space always yields the same
 * script. Every visited state is deduplicated by structural equality, which keeps the
 * budget meaningful on boards with many equivalent orderings.
 *
 * Games with a separate [GameController.step] clock expose work steps as successors
 * (`GameWitnessStep.Work`), so a search can interleave ticks with actions.
 */
class BoundedActionSearch<S : ModeState, A>(
    private val space: LevelSearchSpace<S, A>,
    private val nodeBudget: Int = DEFAULT_NODE_BUDGET,
) {
    init {
        require(nodeBudget >= 1) { "nodeBudget must be >= 1" }
    }

    /**
     * Searches for a win from [initial]. The report carries the winning script when one
     * was found, or `LOST`/`RUNNING` with [LevelSimulationReport.searchExhausted]
     * showing whether the whole reachable space was covered.
     */
    fun search(initial: S): LevelSimulationReport {
        if (initial.outcome == Outcome.WON) {
            return LevelSimulationReport(
                outcome = SimulationOutcome.WON,
                steps = emptyList(),
                nodesVisited = 1,
                searchExhausted = true,
            )
        }
        val seen = HashSet<S>()
        seen += initial
        val queue = ArrayDeque<SearchNode<S, A>>()
        queue += SearchNode(initial, emptyList())
        var visited = 1
        while (queue.isNotEmpty()) {
            val current = queue.poll()
            for ((step, next) in space.successors(current.state)) {
                val steps = current.steps + step
                if (next.outcome == Outcome.WON) {
                    return LevelSimulationReport(
                        outcome = SimulationOutcome.WON,
                        steps = steps,
                        nodesVisited = visited,
                        searchExhausted = false,
                    )
                }
                if (next.outcome == Outcome.LOST) continue
                if (!seen.add(next)) continue
                visited++
                if (visited > nodeBudget) {
                    return LevelSimulationReport(
                        outcome = SimulationOutcome.BUDGET_EXHAUSTED,
                        steps = emptyList(),
                        nodesVisited = visited,
                        searchExhausted = false,
                    )
                }
                queue += SearchNode(next, steps)
            }
        }
        val outcome = if (initial.outcome == Outcome.LOST) {
            SimulationOutcome.LOST
        } else {
            SimulationOutcome.RUNNING
        }
        return LevelSimulationReport(
            outcome = outcome,
            steps = emptyList(),
            nodesVisited = visited,
            searchExhausted = true,
        )
    }

    private data class SearchNode<S, A>(
        val state: S,
        val steps: List<GameWitnessStep<Any?>>,
    )

    companion object {
        const val DEFAULT_NODE_BUDGET = 20_000
    }
}