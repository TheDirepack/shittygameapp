package com.thedirepack.shittygameapp.mechanics.grid

import com.thedirepack.shittygameapp.core.GridPosition

/** Whole-footprint validation shared by placement and movement, with stable rejection precedence. */
internal object GridFootprintValidator {

    fun <T> placementRejection(
        board: GridBoard<T>,
        item: GridItem<T>,
        cells: Set<GridPosition>,
    ): String? {
        if (board.items.any { it.id == item.id }) return "DUPLICATE_ID"
        return footprintRejection(board, cells, allowedOwnerId = null)
    }

    fun <T> movementRejection(
        board: GridBoard<T>,
        itemId: String,
        cells: Set<GridPosition>,
    ): String? {
        if (board.items.none { it.id == itemId }) return "UNKNOWN_ITEM"
        return footprintRejection(board, cells, allowedOwnerId = itemId)
    }

    private fun <T> footprintRejection(
        board: GridBoard<T>,
        cells: Set<GridPosition>,
        allowedOwnerId: String?,
    ): String? {
        if (cells.isEmpty()) return "EMPTY_FOOTPRINT"
        if (cells.any { cell -> cell.row !in 0 until board.height || cell.column !in 0 until board.width }) {
            return "OUT_OF_BOUNDS"
        }
        if (cells.any { it in board.obstacles }) return "OBSTACLE"
        val occupiedByOthers = board.items
            .filter { it.id != allowedOwnerId }
            .flatMap { it.cells }
            .toSet()
        if (cells.any { it in occupiedByOthers }) return "CELL_OCCUPIED"
        return null
    }
}
