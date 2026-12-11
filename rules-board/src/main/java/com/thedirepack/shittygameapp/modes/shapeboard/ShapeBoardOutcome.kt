package com.thedirepack.shittygameapp.modes.shapeboard

import com.thedirepack.shittygameapp.core.Outcome

/**
 * Outcome policy, evaluated after every accepted placement.
 *
 * A finite [ShapeBoardTarget.Lines] target is won as soon as its threshold is
 * reached, and the win takes precedence over a simultaneous no-fit loss. The endless
 * score mode — or a finite game below its threshold — is lost exactly when none of
 * the currently offered shapes fits anywhere; every other position keeps running.
 * The evaluation never mutates anything and never recomputes terminal outcomes
 * during restore.
 */
object ShapeBoardOutcome {

    fun evaluate(
        target: ShapeBoardTarget,
        linesCleared: Int,
        grid: ShapeBoardGrid,
        offers: List<ShapeOffer>,
    ): Outcome {
        val lines = target as? ShapeBoardTarget.Lines
        if (lines != null && linesCleared >= lines.toWin) return Outcome.WON
        if (offers.none { ShapeBoardRules.fitsAnywhere(grid, it.shapeId) }) return Outcome.LOST
        return Outcome.RUNNING
    }
}
