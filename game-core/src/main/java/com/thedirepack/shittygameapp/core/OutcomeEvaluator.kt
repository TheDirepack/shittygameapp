package com.thedirepack.shittygameapp.core

/**
 * Win/loss evaluation. Win takes precedence over loss within the same step.
 *
 * Loss requires all of:
 *  1. no win exists,
 *  2. no legal dispatch exists (queue empty or slot area full), and
 *  3. no active job can currently do work.
 *
 * A full slot area whose jobs can still work is not a loss, and neither is a no-op
 * step while a legal dispatch remains.
 */
internal object OutcomeEvaluator {
    fun hasLegalDispatch(state: GameState): Boolean =
        state.queuedSources.isNotEmpty() && state.activeJobs.size < state.maxActiveSlots

    fun canWork(state: GameState, job: ActiveJob): Boolean =
        TargetExposure.firstExposed(state.target, job.color) != null

    fun evaluate(state: GameState): Outcome {
        if (state.target.isEmpty() && state.queuedSources.isEmpty() && state.activeJobs.isEmpty()) {
            return Outcome.WON
        }
        if (hasLegalDispatch(state)) return Outcome.RUNNING
        if (state.activeJobs.any { canWork(state, it) }) return Outcome.RUNNING
        return Outcome.LOST
    }
}
