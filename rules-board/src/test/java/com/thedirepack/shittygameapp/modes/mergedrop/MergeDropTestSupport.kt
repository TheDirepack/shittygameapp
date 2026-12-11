package com.thedirepack.shittygameapp.modes.mergedrop

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.mechanics.grid.GridBoard
import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.mechanics.grid.GridItem

/** Fixed spawn-stream word used by controller tests. */
internal const val TEST_RNG = 0x5851F42D4C957F2DL

/**
 * Builds a 4x4 board from row-major values; 0 means empty. Tile ids follow the
 * canonical scheme: t1, t2, ... in row-major tile order.
 */
internal fun mergeDropBoard(grid: List<Int>): GridBoard<Int> {
    require(grid.size == MergeDropState.BOARD_SIZE * MergeDropState.BOARD_SIZE) {
        "grid must hold ${MergeDropState.BOARD_SIZE * MergeDropState.BOARD_SIZE} row-major values"
    }
    var nextId = 1L
    val items = ArrayList<GridItem<Int>>(grid.count { it != 0 })
    grid.forEachIndexed { index, value ->
        if (value != 0) {
            items += GridItem(
                id = MergeDropState.tileId(nextId++),
                cells = setOf(
                    GridPosition(index / MergeDropState.BOARD_SIZE, index % MergeDropState.BOARD_SIZE),
                ),
                value = value,
            )
        }
    }
    return GridBoard(MergeDropState.BOARD_SIZE, MergeDropState.BOARD_SIZE, items)
}

/** Row-major values of a board; 0 where empty. */
internal fun mergeDropGrid(board: GridBoard<Int>): List<Int> {
    val values = MutableList(MergeDropState.BOARD_SIZE * MergeDropState.BOARD_SIZE) { 0 }
    for (item in board.items) {
        val cell = item.cells.single()
        values[cell.row * MergeDropState.BOARD_SIZE + cell.column] = item.value
    }
    return values
}

/** Builds a running state from row-major values with deterministic ids and a fixed rng. */
internal fun mergeDropState(
    grid: List<Int>,
    score: Long = 0,
    rng: Long = TEST_RNG,
    undo: MergeDropUndo? = null,
    outcome: Outcome = Outcome.RUNNING,
): MergeDropState = MergeDropState(
    board = mergeDropBoard(grid),
    score = score,
    rng = rng,
    nextItemId = grid.count { it != 0 }.toLong() + 1,
    undo = undo,
    outcome = outcome,
)

/** A level wrapping [state] with metadata matching the merge_drop contract. */
internal fun mergeDropLevel(
    state: MergeDropState,
    seed: Long = 42L,
    levelIndex: Int = 0,
): GameLevel<MergeDropState, MergeDropAction> = GameLevel(
    gameId = "merge_drop",
    rulesVersion = 1,
    generatorId = "merge_drop",
    generatorVersion = 1,
    seed = seed,
    levelIndex = levelIndex,
    initialState = state,
    witness = emptyList(),
)

/** A controller over a row-major value grid. */
internal fun mergeDropController(
    grid: List<Int>,
    score: Long = 0,
    rng: Long = TEST_RNG,
    undo: MergeDropUndo? = null,
    outcome: Outcome = Outcome.RUNNING,
): MergeDropController = MergeDropController(
    level = mergeDropLevel(mergeDropState(grid, score, rng, undo, outcome)),
    initialState = mergeDropState(grid, score, rng, undo, outcome),
)
