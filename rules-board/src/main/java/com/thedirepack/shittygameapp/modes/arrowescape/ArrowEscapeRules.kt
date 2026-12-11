package com.thedirepack.shittygameapp.modes.arrowescape

import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.mechanics.grid.GridBoard
import com.thedirepack.shittygameapp.mechanics.grid.GridItem
import com.thedirepack.shittygameapp.mechanics.grid.GridOccupancyEngine

/**
 * Sweep law for arrow-escape. Occupancy removal goes through the shared [GridOccupancyEngine]
 * from mechanics-grid; this object only decides *which cells an arrow sweeps* and validates
 * them through the engine before the removal is committed.
 *
 * An arrow is removable only when every cell between its leading edge and the board boundary
 * in its direction is empty (no other arrow). An arrow whose footprint already touches the
 * boundary sweeps nothing and is always removable. The swept path never includes the
 * arrow's own cells.
 */
internal object ArrowEscapeRules {

    fun gridItem(arrow: ArrowEscapeArrow): GridItem<ArrowEscapeArrow> =
        GridItem(arrow.id, arrow.cells.toSet(), arrow)

    fun gridBoardOf(state: ArrowEscapeState): GridBoard<ArrowEscapeArrow> =
        GridBoard(
            width = state.width,
            height = state.height,
            items = state.arrows.map(::gridItem),
        )

    /**
     * Cells from the arrow's leading edge to the boundary, nearest edge first, in stable
     * order (per boundary row/column, footprint lines in ascending order). Empty when the
     * footprint already touches the boundary.
     */
    fun sweptCells(arrow: ArrowEscapeArrow, width: Int, height: Int): List<GridPosition> {
        val footprint = arrow.cells
        val minRow = footprint.minOf { it.row }
        val maxRow = footprint.maxOf { it.row }
        val minColumn = footprint.minOf { it.column }
        val maxColumn = footprint.maxOf { it.column }
        val footprintColumns = footprint.map { it.column }.distinct()
        val footprintRows = footprint.map { it.row }.distinct()
        return when (arrow.direction) {
            ArrowEscapeDirection.UP ->
                (minRow - 1 downTo 0).flatMap { row -> footprintColumns.map { column -> GridPosition(row, column) } }
            ArrowEscapeDirection.DOWN ->
                (maxRow + 1 until height).flatMap { row -> footprintColumns.map { column -> GridPosition(row, column) } }
            ArrowEscapeDirection.LEFT ->
                (minColumn - 1 downTo 0).flatMap { column -> footprintRows.map { row -> GridPosition(row, column) } }
            ArrowEscapeDirection.RIGHT ->
                (maxColumn + 1 until width).flatMap { column -> footprintRows.map { row -> GridPosition(row, column) } }
        }
    }

    /**
     * True when any cell of [swept] is occupied. Validation goes through the shared engine
     * with a probe item whose id is guaranteed unique, so the check is exactly the engine's
     * placement validation (bounds, other arrows' cells) and never commits anything.
     */
    fun sweepBlocked(board: GridBoard<ArrowEscapeArrow>, swept: List<GridPosition>): Boolean {
        if (swept.isEmpty()) return false
        val engine = GridOccupancyEngine(board)
        val probeId = uniqueProbeId(board)
        val probe = GridItem(probeId, swept.toSet(), ArrowEscapeArrow.of(probeId, ArrowEscapeDirection.UP, swept))
        return !engine.canPlace(probe, swept.toSet())
    }

    /**
     * Commit removal of an on-board arrow through the shared occupancy engine. The caller
     * has already established that the arrow exists and its sweep is clear, so a refusal
     * would be an engine contract violation and fails loudly instead of corrupting state.
     */
    fun removeArrow(board: GridBoard<ArrowEscapeArrow>, arrowId: String): GridBoard<ArrowEscapeArrow> {
        val result = GridOccupancyEngine(board).remove(arrowId)
        check(result.accepted) { "removal of an existing arrow must be accepted by the occupancy engine" }
        return result.board
    }

    private fun uniqueProbeId(board: GridBoard<ArrowEscapeArrow>): String {
        var id = "sweep-probe"
        while (board.items.any { it.id == id }) id += "#"
        return id
    }
}
