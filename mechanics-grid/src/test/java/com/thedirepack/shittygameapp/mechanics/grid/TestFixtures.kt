package com.thedirepack.shittygameapp.mechanics.grid

import com.thedirepack.shittygameapp.core.GridPosition

internal data class Chip(val label: String)

internal fun pos(row: Int, column: Int): GridPosition = GridPosition(row, column)

internal fun cellsOf(vararg cells: GridPosition): Set<GridPosition> = cells.toSet()

internal fun chip(id: String, row: Int, column: Int, label: String = id): GridItem<Chip> =
    GridItem(id, setOf(GridPosition(row, column)), Chip(label))

internal fun chip(id: String, cells: Set<GridPosition>, label: String = id): GridItem<Chip> =
    GridItem(id, cells, Chip(label))

/** Item order follows the vararg order, which is what list-order assertions see. */
internal fun boardOf(
    width: Int,
    height: Int,
    vararg items: GridItem<Chip>,
    obstacles: Set<GridPosition> = emptySet(),
): GridBoard<Chip> = GridBoard(width, height, items.toList(), obstacles)

internal fun cellsOn(board: GridBoard<Chip>, id: String): Set<GridPosition> =
    board.items.first { it.id == id }.cells

internal fun allCells(width: Int, height: Int): Set<GridPosition> = buildSet {
    for (row in 0 until height) for (column in 0 until width) add(GridPosition(row, column))
}
