package com.thedirepack.shittygameapp.modes.scenefix

import com.thedirepack.shittygameapp.core.Outcome

/**
 * Outcome after any accepted action. Win takes precedence over loss: a completing
 * action wins even if the mistake budget was already exhausted on the same transition
 * (a single action cannot both complete a fix and add a mistake, but the ordering is
 * part of the contract).
 */
object SceneFixOutcomeEvaluator {
    fun evaluate(completedFixes: Int, totalFixes: Int, mistakes: Int, maxMistakes: Int): Outcome =
        when {
            completedFixes >= totalFixes -> Outcome.WON
            mistakes >= maxMistakes -> Outcome.LOST
            else -> Outcome.RUNNING
        }
}
