package com.thedirepack.shittygameapp.modes.arrowescape

import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.core.ModeState
import com.thedirepack.shittygameapp.core.Outcome

/**
 * Immutable snapshot of an arrow-escape board.
 *
 * Restore semantics: a restored instance is taken verbatim — arrows, removal history,
 * pending changes and outcome are preserved exactly and the outcome is never recomputed.
 * Validity invariants (bounds, unique ids, no overlapping cells, removed ids off-board)
 * fail fast at construction, so a corrupt snapshot cannot enter the controller.
 */
data class ArrowEscapeState(
    val width: Int,
    val height: Int,
    val arrows: List<ArrowEscapeArrow>,
    val removals: List<String> = emptyList(),
    val pendingChanges: List<ArrowEscapeChange> = emptyList(),
    override val outcome: Outcome = Outcome.RUNNING,
) : ModeState {
    init {
        require(width > 0 && height > 0) { "board dimensions must be positive" }
        require(arrows.map { it.id }.distinct().size == arrows.size) { "duplicate arrow id" }
        for (arrow in arrows) {
            for (cell in arrow.cells) {
                require(cell.row in 0 until height && cell.column in 0 until width) {
                    "arrow ${arrow.id} occupies out-of-bounds cell $cell"
                }
            }
        }
        val occupied = arrows.flatMap { it.cells }
        require(occupied.distinct().size == occupied.size) { "arrows overlap" }
        require(removals.distinct().size == removals.size) { "duplicate removal" }
        val stillOnBoard = arrows.filter { it.id in removals }.map { it.id }
        require(stillOnBoard.isEmpty()) { "removed arrows still on the board: $stillOnBoard" }
    }

    fun arrow(arrowId: String): ArrowEscapeArrow? = arrows.firstOrNull { it.id == arrowId }

    val occupiedCells: Set<GridPosition>
        get() = arrows.flatMapTo(HashSet()) { it.cells }
}
