package com.thedirepack.shittygameapp.mechanics.drop

import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.mechanics.grid.GridBoard

/**
 * Footprint geometry for one-cell body movement: destination computation and
 * whole-footprint acceptance. A body commits only when its entire destination
 * fits; a rejection is total and leaves every cell untouched.
 */
internal object DropFootprint {

    /** [cells] shifted exactly one cell along [direction]. */
    fun shift(cells: Set<GridPosition>, direction: DropDirection): Set<GridPosition> =
        cells.mapTo(HashSet(cells.size)) { cell ->
            GridPosition(cell.row + direction.rowDelta, cell.column + direction.columnDelta)
        }

    /**
     * True when the whole [destination] footprint stays inside [board], avoids
     * obstacles, and touches no other body's cells. The body's own cells are
     * allowed: they are vacated by the same atomic move.
     */
    fun <T> isAcceptable(
        board: GridBoard<T>,
        destination: Set<GridPosition>,
        selfId: String,
        occupancy: DropOccupancyIndex,
    ): Boolean {
        for (cell in destination) {
            if (cell.row !in 0 until board.height) return false
            if (cell.column !in 0 until board.width) return false
            if (cell in board.obstacles) return false
            if (!occupancy.isFree(cell, selfId)) return false
        }
        return true
    }
}
