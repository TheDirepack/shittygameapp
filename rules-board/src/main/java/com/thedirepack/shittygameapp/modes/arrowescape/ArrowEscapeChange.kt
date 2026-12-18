package com.thedirepack.shittygameapp.modes.arrowescape

import com.thedirepack.shittygameapp.core.Outcome

/** Stable change records drained by [ArrowEscapeController.step]. */
sealed interface ArrowEscapeChange {
    /** A tap removed an arrow from the board. */
    data class Removed(
        val arrowId: String,
        val direction: ArrowEscapeDirection,
    ) : ArrowEscapeChange

    /** A tap cracked one layer of ice on a frozen arrow; the arrow stays on the board. */
    data class IceCracked(
        val arrowId: String,
        val iceRemaining: Int,
    ) : ArrowEscapeChange

    /** Emitted in the same drain as the removal that won the game. */
    data class OutcomeChanged(val from: Outcome, val to: Outcome) : ArrowEscapeChange
}
