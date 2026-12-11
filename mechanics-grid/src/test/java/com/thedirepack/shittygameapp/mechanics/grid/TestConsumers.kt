package com.thedirepack.shittygameapp.mechanics.grid

import com.thedirepack.shittygameapp.core.GridPosition

/**
 * Two consumer policies with disjoint rules driving the same
 * [GridOccupancyEngine] class unchanged. The filler only ever places; the
 * pusher only ever moves and removes. Neither changes the engine, and neither
 * implements a second copy of occupancy logic.
 */

internal data class FillSummary(
    val placedIds: List<String>,
    val freeCells: Set<GridPosition>,
)

/**
 * Puzzle-style greedy filler: scan row-major, and at the first free cell try a
 * horizontal 1x2 bar, then a vertical 2x1 bar, committing the first fit.
 */
internal class RowFillPlacer {

    private val shapes = listOf(
        listOf(GridPosition(0, 0), GridPosition(0, 1)), // horizontal 1x2
        listOf(GridPosition(0, 0), GridPosition(1, 0)), // vertical 2x1
    )

    fun fill(engine: GridOccupancyEngine<Chip>): FillSummary {
        val board = engine.board
        val placed = mutableListOf<String>()
        for (row in 0 until board.height) {
            for (column in 0 until board.width) {
                val origin = GridPosition(row, column)
                if (!engine.isFree(origin)) continue
                for (shape in shapes) {
                    val footprint = shape.mapTo(HashSet(shape.size)) { offset ->
                        GridPosition(row + offset.row, column + offset.column)
                    }
                    val candidate = chip(
                        "bar-${placed.size}",
                        footprint,
                        label = if (shape === shapes[0]) "h" else "v",
                    )
                    if (engine.canPlace(candidate, footprint)) {
                        engine.place(candidate, footprint)
                        placed += candidate.id
                        break
                    }
                }
            }
        }
        val free = buildSet {
            for (row in 0 until board.height) {
                for (column in 0 until board.width) {
                    val cell = GridPosition(row, column)
                    if (engine.isFree(cell)) add(cell)
                }
            }
        }
        return FillSummary(placed, free)
    }
}

internal data class PushSummary(
    val settledCells: Map<String, Set<GridPosition>>,
    val itemCount: Int,
)

/**
 * Gravity-style pusher: sweep the crates in stable list order, pushing each
 * one cell down while the whole destination footprint fits; settled when a
 * full sweep moves nothing. Afterwards it repacks the last crate elsewhere
 * with a remove+place, which the filler-style consumer never does.
 */
internal class CratePusher {

    fun settle(engine: GridOccupancyEngine<Chip>): PushSummary {
        for (sweep in 0 until engine.board.height) {
            var movedAny = false
            for (crate in engine.board.items.toList()) {
                val below = crate.cells.mapTo(HashSet(crate.cells.size)) { cell ->
                    GridPosition(cell.row + 1, cell.column)
                }
                if (engine.canMove(crate.id, below)) {
                    engine.move(crate.id, below)
                    movedAny = true
                }
            }
            if (!movedAny) break
        }
        val settled = engine.board.items.associate { it.id to it.cells }
        return PushSummary(settled, engine.board.items.size)
    }

    /** Ungated force push: expected to be rejected atomically by the engine. */
    fun forcePushDown(engine: GridOccupancyEngine<Chip>, itemId: String): GridResult<Chip> {
        val crate = engine.board.items.first { it.id == itemId }
        val below = crate.cells.mapTo(HashSet(crate.cells.size)) { cell ->
            GridPosition(cell.row + 1, cell.column)
        }
        return engine.move(itemId, below)
    }

    /** Removes [itemId] and re-places it as a horizontal bar at the first fit, row-major. */
    fun repack(engine: GridOccupancyEngine<Chip>, itemId: String): Boolean {
        val value = engine.item(itemId)!!.value
        if (!engine.remove(itemId).accepted) return false
        val board = engine.board
        for (row in 0 until board.height) {
            for (column in 0 until board.width - 1) {
                val footprint = setOf(GridPosition(row, column), GridPosition(row, column + 1))
                val candidate = chip(itemId, footprint, label = value.label)
                if (engine.canPlace(candidate, footprint)) {
                    return engine.place(candidate, footprint).accepted
                }
            }
        }
        return false
    }
}
