package com.thedirepack.shittygameapp.modes.arrowescape

import com.thedirepack.shittygameapp.core.GridPosition

/**
 * A grid arrow with a sweep direction and an optional multi-cell footprint (a straight
 * horizontal or vertical bar of one or more cells). The arrow is removed only when every
 * cell of its swept path to the boundary is empty; the footprint itself is never part of
 * the path.
 *
 * [iceRemaining] freezes the arrow: each tap on a frozen arrow cracks one layer of ice
 * and leaves the arrow on the board; the arrow is only removable once the ice is gone.
 * A frozen arrow still occupies its cells and still blocks other arrows' sweeps.
 */
data class ArrowEscapeArrow(
    val id: String,
    val direction: ArrowEscapeDirection,
    val cells: List<GridPosition>,
    val iceRemaining: Int = 0,
) {
    init {
        require(id.isNotBlank()) { "arrow id must not be blank" }
        require(cells.isNotEmpty()) { "arrow must occupy at least one cell" }
        require(cells.distinct().size == cells.size) { "arrow cells must be unique" }
        require(iceRemaining >= 0) { "ice remaining must be non-negative" }
    }

    /** True while the arrow still carries ice and cannot be removed by a tap. */
    val isFrozen: Boolean get() = iceRemaining > 0

    companion object {
        /** Normalizes cell order to stable row-major order so equality and display are deterministic. */
        fun of(id: String, direction: ArrowEscapeDirection, cells: List<GridPosition>): ArrowEscapeArrow =
            ArrowEscapeArrow(
                id = id,
                direction = direction,
                cells = cells.sortedWith(compareBy({ it.row }, { it.column })),
            )
    }
}
