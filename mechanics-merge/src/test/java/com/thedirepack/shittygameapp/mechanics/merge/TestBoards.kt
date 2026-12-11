package com.thedirepack.shittygameapp.mechanics.merge

import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.mechanics.grid.GridBoard
import com.thedirepack.shittygameapp.mechanics.grid.GridItem

internal fun pos(row: Int, column: Int): GridPosition = GridPosition(row, column)

internal fun tile(id: String, row: Int, column: Int, value: Int = 2): GridItem<Int> =
    GridItem(id, setOf(pos(row, column)), value)

internal fun body(id: String, vararg cells: GridPosition, value: Int = 2): GridItem<Int> =
    GridItem(id, cells.toSet(), value)

/** Item order follows the vararg order, which is what survivor ordering preserves. */
internal fun boardOf(
    width: Int,
    height: Int,
    vararg items: GridItem<Int>,
    obstacles: Set<GridPosition> = emptySet(),
): GridBoard<Int> = GridBoard(width, height, items.toList(), obstacles)

internal fun itemOf(result: MergeResult<Int>, id: String): GridItem<Int> =
    result.board.items.first { it.id == id }

internal fun idsOf(result: MergeResult<Int>): List<String> = result.board.items.map { it.id }
