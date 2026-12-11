package com.thedirepack.shittygameapp.modes.collectrun

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome

/**
 * Builds the finite-puzzle witness for a collect_run level by driving the real controller with a
 * greedy nearest-pickup strategy over BFS paths. The recorded steps are guaranteed to replay to a
 * win through a fresh controller; the generator fails hard otherwise.
 */
internal object CollectRunWitness {

    private const val MAX_WITNESS_STEPS = 20_000

    fun build(level: GameLevel<CollectRunState, CollectRunAction>): List<GameWitnessStep<CollectRunAction>> {
        val controller = CollectRunController(level)
        val steps = ArrayList<GameWitnessStep<CollectRunAction>>()
        var guard = 0
        while (controller.state.outcome == Outcome.RUNNING) {
            if (++guard > MAX_WITNESS_STEPS) {
                error("witness construction exceeded $MAX_WITNESS_STEPS steps for seed=${level.seed} levelIndex=${level.levelIndex}")
            }
            val state = controller.state
            val targets = state.pickups.filter { !it.collected }
                .map { Cell(CollectRunRules.cellOf(it.x), CollectRunRules.cellOf(it.y)) }
                .toSet()
            if (targets.isEmpty()) break
            val from = CollectRunRules.cellOf(state.player.x, state.player.y)
            val path = CollectRunPathing.nearestPath(state.width, state.height, state.walls, from, targets)
                ?: error("no path to any remaining pickup from $from")
            if (path.isEmpty()) {
                // Standing on a pickup cell should never happen (it would have been absorbed); force a step.
                steps += GameWitnessStep.Work
                controller.step()
                continue
            }
            var previous = from
            for (cell in path) {
                val direction = CollectRunPathing.directionBetween(previous, cell)
                    ?: error("path produced non-adjacent cells $previous -> $cell")
                if (controller.state.player.intent != direction) {
                    val action = CollectRunAction.SetIntent(direction)
                    val dispatched = controller.dispatch(action)
                    check(dispatched.accepted) { "witness dispatch rejected at $cell: ${dispatched.rejectionCode}" }
                    steps += GameWitnessStep.Action(action)
                }
                steps += GameWitnessStep.Work
                val result = controller.step()
                check(result.changes.none { it is CollectRunChange.Blocked }) {
                    "witness step was blocked at $cell (seed=${level.seed} levelIndex=${level.levelIndex})"
                }
                previous = cell
                if (result.state.outcome == Outcome.WON) break
            }
        }
        check(controller.state.outcome == Outcome.WON) {
            "witness construction did not reach a win for seed=${level.seed} levelIndex=${level.levelIndex}"
        }
        return steps
    }
}
