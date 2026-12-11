package com.thedirepack.shittygameapp.mechanics.drop

import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.mechanics.grid.GridBoard
import com.thedirepack.shittygameapp.mechanics.grid.GridItem

internal fun pos(row: Int, column: Int): GridPosition = GridPosition(row, column)

internal fun block(id: String, row: Int, column: Int, loose: Boolean = true): GridItem<TestBlock> =
    GridItem(id, setOf(GridPosition(row, column)), TestBlock(loose))

internal fun piece(id: String, vararg cells: GridPosition, loose: Boolean = true): GridItem<TestBlock> =
    GridItem(id, cells.toSet(), TestBlock(loose))

/** Item order follows the vararg order, which is what tie-breaking sees. */
internal fun boardOf(
    width: Int,
    height: Int,
    vararg items: GridItem<TestBlock>,
    obstacles: Set<GridPosition> = emptySet(),
): GridBoard<TestBlock> = GridBoard(width, height, items.toList(), obstacles)

internal fun cellsOf(result: DropResult<TestBlock>, id: String): Set<GridPosition> =
    result.board.items.first { it.id == id }.cells
