package com.thedirepack.shittygameapp.modes.blockexit

import com.thedirepack.shittygameapp.core.ColorId
import com.thedirepack.shittygameapp.core.GridPosition

/**
 * A colored multi-cell piece. Pieces are rigid footprints; they slide as a whole and
 * never rotate. Blockers are required=false pieces that never leave the board unless
 * an exit happens to match their color (the shipped generator never gives them one).
 */
data class BlockExitPiece(
    val id: String,
    val color: ColorId,
    val required: Boolean,
    val cells: List<GridPosition>,
    val freezeRemaining: Int = 0,
) {
    val isFrozen: Boolean get() = freezeRemaining > 0

    init {
        require(id.isNotBlank()) { "piece id must not be blank" }
        require(cells.isNotEmpty()) { "piece must occupy at least one cell" }
        require(cells.distinct().size == cells.size) { "piece cells must be unique" }
        require(freezeRemaining >= 0) { "freezeRemaining must be >= 0" }
    }

    fun translated(rowDelta: Int, columnDelta: Int): BlockExitPiece =
        copy(cells = cells.map { GridPosition(it.row + rowDelta, it.column + columnDelta) })

    companion object {
        /** Color reserved for immovable-to-win blockers. Never used by generated exits. */
        val BLOCKER_COLOR: ColorId = ColorId(9)

        fun of(
            id: String,
            color: ColorId,
            required: Boolean,
            cells: List<GridPosition>,
            freezeRemaining: Int = 0,
        ): BlockExitPiece =
            BlockExitPiece(
                id = id,
                color = color,
                required = required,
                cells = cells.sortedWith(compareBy({ it.row }, { it.column })),
                freezeRemaining = freezeRemaining,
            )
    }
}
