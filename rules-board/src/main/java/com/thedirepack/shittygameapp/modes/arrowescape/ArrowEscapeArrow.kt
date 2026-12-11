package com.thedirepack.shittygameapp.modes.arrowescape

import com.thedirepack.shittygameapp.core.GridPosition

/**
 * A grid arrow with a sweep direction and an optional multi-cell footprint (a straight
 * horizontal or vertical bar of one or more cells). The arrow is removed only when every
 * cell of its swept path to the boundary is empty; the footprint itself is never part of
 * the path.
 */
data class ArrowEscapeArrow(
    val id: String,
    val direction: ArrowEscapeDirection,
    val cells: List<GridPosition>,
) {
    init {
        require(id.isNotBlank()) { "arrow id must not be blank" }
        require(cells.isNotEmpty()) { "arrow must occupy at least one cell" }
        require(cells.distinct().size == cells.size) { "arrow cells must be unique" }
    }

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
