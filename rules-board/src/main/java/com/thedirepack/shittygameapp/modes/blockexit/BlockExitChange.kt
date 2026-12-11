package com.thedirepack.shittygameapp.modes.blockexit

import com.thedirepack.shittygameapp.core.ColorId
import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.core.Outcome

/** Stable change records drained by [BlockExitController.step]. */
sealed interface BlockExitChange {
    data class Moved(
        val pieceId: String,
        val fromCells: Set<GridPosition>,
        val toCells: Set<GridPosition>,
    ) : BlockExitChange

    data class Exited(
        val pieceId: String,
        val exitId: String,
        val color: ColorId,
    ) : BlockExitChange

    /** Emitted in the same drain as the exit that won the game. */
    data class OutcomeChanged(val from: Outcome, val to: Outcome) : BlockExitChange

    /** A successful [BlockExitAction.Undo]. */
    data object Undone : BlockExitChange
}
