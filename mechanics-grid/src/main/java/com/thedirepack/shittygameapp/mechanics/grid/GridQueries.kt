package com.thedirepack.shittygameapp.mechanics.grid

import com.thedirepack.shittygameapp.core.GridPosition

/** Read-only occupancy queries. These never alter item order or board state. */
internal object GridQueries {

    fun <T> itemAt(board: GridBoard<T>, position: GridPosition): GridItem<T>? =
        board.items.firstOrNull { position in it.cells }

    fun <T> isInsideBoard(board: GridBoard<T>, cells: Collection<GridPosition>): Boolean =
        cells.all { it.row in 0 until board.height && it.column in 0 until board.width }

    fun <T> itemCells(board: GridBoard<T>): Set<GridPosition> =
        board.items.flatMapTo(LinkedHashSet()) { it.cells }
}
