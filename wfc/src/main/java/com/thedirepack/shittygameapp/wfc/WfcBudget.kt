package com.thedirepack.shittygameapp.wfc

/** Thrown when the explicit work budget of a collapse run is exhausted. */
internal class BudgetExhaustedException : RuntimeException()

/**
 * Explicit, deterministic bound on the work a collapse may perform. Every collapse
 * decision and every actual narrowing of a cell consumes one unit, so exponential
 * backtracking is cut off instead of looping forever.
 */
internal class WfcBudget(private val maxSteps: Int) {
    var steps: Int = 0
        private set

    fun consume() {
        steps++
        if (steps > maxSteps) throw BudgetExhaustedException()
    }
}
