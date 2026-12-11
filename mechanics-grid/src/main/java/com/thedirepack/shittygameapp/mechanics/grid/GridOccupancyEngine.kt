package com.thedirepack.shittygameapp.mechanics.grid

import com.thedirepack.shittygameapp.core.GridPosition

/**
 * Canonical occupancy engine for stable item IDs and multi-cell footprints.
 * Every mutation validates the complete destination before one atomic commit.
 */
class GridOccupancyEngine<T>(initialBoard: GridBoard<T>) : GridOccupancy<T> {

    override var board: GridBoard<T> = initialBoard
        private set

    override fun canPlace(item: GridItem<T>, cells: Set<GridPosition>): Boolean =
        GridFootprintValidator.placementRejection(board, item, cells) == null

    override fun place(item: GridItem<T>, cells: Set<GridPosition>): GridResult<T> {
        GridFootprintValidator.placementRejection(board, item, cells)?.let { return rejected(it) }
        return commit(board.copy(items = board.items + item.copy(cells = cells)))
    }

    override fun remove(itemId: String): GridResult<T> {
        if (board.items.none { it.id == itemId }) return rejected("UNKNOWN_ITEM")
        return commit(board.copy(items = board.items.filterNot { it.id == itemId }))
    }

    fun canMove(itemId: String, cells: Set<GridPosition>): Boolean =
        GridFootprintValidator.movementRejection(board, itemId, cells) == null

    override fun move(itemId: String, cells: Set<GridPosition>): GridResult<T> {
        GridFootprintValidator.movementRejection(board, itemId, cells)?.let { return rejected(it) }
        return commit(
            board.copy(
                items = board.items.map { item ->
                    if (item.id == itemId) item.copy(cells = cells) else item
                },
            ),
        )
    }

    fun item(itemId: String): GridItem<T>? = board.items.firstOrNull { it.id == itemId }

    fun itemAt(position: GridPosition): GridItem<T>? = GridQueries.itemAt(board, position)

    fun ownerAt(position: GridPosition): String? = itemAt(position)?.id

    fun isFree(position: GridPosition): Boolean =
        GridQueries.isInsideBoard(board, listOf(position)) &&
            position !in board.obstacles &&
            itemAt(position) == null

    fun isInsideBoard(cells: Collection<GridPosition>): Boolean =
        GridQueries.isInsideBoard(board, cells)

    fun isObstacle(position: GridPosition): Boolean = position in board.obstacles

    fun itemCells(): Set<GridPosition> = GridQueries.itemCells(board)

    private fun commit(next: GridBoard<T>): GridResult<T> {
        board = next
        return GridResult(accepted = true, board = next)
    }

    private fun rejected(code: String): GridResult<T> =
        GridResult(accepted = false, board = board, rejectionCode = code)
}
