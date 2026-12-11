package com.thedirepack.shittygameapp.modes.cargosort

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome

/**
 * Shared helpers for cargo_sort tests. The conservation check here is a deliberately
 * independent re-implementation (not [CargoSortRules]) so tests cross-validate the
 * production invariant.
 */
object CargoSortTestSupport {

    /** Replays [level].witness through the real mode, failing on any rejected action. */
    fun replay(level: GameLevel<CargoSortState, CargoSortAction>): Outcome {
        val controller = CargoSortMode().create(level, null)
        for (step in level.witness) {
            when (step) {
                is GameWitnessStep.Action -> {
                    val result = controller.dispatch(step.action)
                    check(result.accepted) {
                        "witness action rejected (${result.rejectionCode}) for seed ${level.seed}" +
                            " level ${level.levelIndex}: $step"
                    }
                }
                GameWitnessStep.Work -> controller.step()
            }
            assertConservation(controller.state, "seed ${level.seed} level ${level.levelIndex}")
        }
        return controller.state.outcome
    }

    /**
     * Independent per-color conservation check: queued + in-flight cargo must equal the
     * remaining receiver demand for every color seen anywhere in [state].
     */
    fun conservationByColor(state: CargoSortState): Map<Int, Pair<Int, Int>> {
        val supply = mutableMapOf<Int, Int>()
        for (box in state.loop) if (box != null) supply.merge(box.color, 1, Int::plus)
        for (source in state.sources) {
            for (color in source.queue) supply.merge(color, 1, Int::plus)
        }
        val demand = mutableMapOf<Int, Int>()
        for (receiver in state.receivers) {
            demand.merge(receiver.color, CargoSortRules.remainingDemand(receiver), Int::plus)
        }
        val colors = supply.keys + demand.keys
        return colors.associateWith { color ->
            (supply[color] ?: 0) to (demand[color] ?: 0)
        }
    }

    fun assertConservation(state: CargoSortState, message: String) {
        val byColor = conservationByColor(state)
        for ((color, sides) in byColor) {
            check(sides.first == sides.second) {
                "$message: conservation broken for color $color: " +
                    "queued+inFlight=${sides.first} remainingDemand=${sides.second} in $state"
            }
        }
    }
}
