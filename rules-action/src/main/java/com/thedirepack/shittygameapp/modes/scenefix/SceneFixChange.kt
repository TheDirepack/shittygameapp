package com.thedirepack.shittygameapp.modes.scenefix

import com.thedirepack.shittygameapp.core.Outcome

/**
 * Stable change records for scene_fix. Records are appended to [SceneFixState.history]
 * in the order they happened and are preserved verbatim by snapshot/restore.
 *
 * [com.thedirepack.shittygameapp.modes.scenefix.SceneFixController.step] is a documented no-op
 * for this fully discrete game and returns an empty change list; dispatch outcomes are
 * carried by the state (progress, mistakes, outcome) and by this history.
 */
sealed interface SceneFixChange {
    /** A fix was completed by the given tool applied to the given region with the given coverage fraction. */
    data class FixCompleted(
        val fixId: String,
        val toolId: String,
        val regionId: String,
        val coverage: Double,
    ) : SceneFixChange

    /** A known tool was applied and completed nothing; the mistake counter advanced. */
    data class MistakeMade(
        val toolId: String,
        val regionId: String,
        val mistakes: Int,
        val maxMistakes: Int,
    ) : SceneFixChange

    /** The outcome flipped (for example RUNNING -> WON, or RUNNING -> LOST). */
    data class OutcomeChanged(val from: Outcome, val to: Outcome) : SceneFixChange
}
