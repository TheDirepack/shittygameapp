package com.thedirepack.shittygameapp.modes.sandpits

import com.thedirepack.shittygameapp.core.Outcome

/**
 * Win/loss evaluation. Win takes precedence over loss within the same step.
 *
 * Win: at least one receiver exists and every receiver is full.
 * Loss: completion has become impossible — either the grains already resolved plus the grains
 * remaining in the field cannot fill total capacity, or the field is drained and the capacity
 * requirement is unmet.
 */
internal object SandPitsOutcome {
    fun evaluate(state: SandPitsState): Outcome {
        val totalCapacity = state.totalCapacity()
        if (state.receivers.isNotEmpty() && state.receivers.all { it.isFull }) {
            return Outcome.WON
        }
        val field = state.fieldGrains
        if (state.grainsReceived + field < totalCapacity) return Outcome.LOST
        if (field == 0) return Outcome.LOST
        return Outcome.RUNNING
    }
}
