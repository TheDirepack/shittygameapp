package com.thedirepack.shittygameapp.modes.mergedrop

import com.thedirepack.shittygameapp.mechanics.grid.GridBoard
import com.thedirepack.shittygameapp.core.ModeState
import com.thedirepack.shittygameapp.core.Outcome

/**
 * Immutable snapshot of a merge_drop board.
 *
 * [board] is the 4x4 tile grid; tiles are single-cell items whose value is the tile
 * tier (2, 4, 8, ...) and whose ids follow [tileId]. [score] accumulates merged
 * tiers. [rng] is the pure spawn-randomness word ([MergeDropRandom]) and
 * [nextItemId] the fresh tile-id counter; both are part of the state so restoring a
 * snapshot preserves future spawns exactly. [undo] is the single-level undo
 * snapshot, or null.
 *
 * [outcome] is preserved verbatim on restore and is never recomputed for a restored
 * state. merge_drop is an endless score mode: it ends only in [Outcome.LOST] when
 * no move or merge is legal; [Outcome.WON] is never produced.
 */
data class MergeDropState(
    val board: GridBoard<Int>,
    val score: Long = 0,
    val rng: Long,
    val nextItemId: Long = 1,
    val undo: MergeDropUndo? = null,
    override val outcome: Outcome = Outcome.RUNNING,
) : ModeState {
    init {
        require(board.width == BOARD_SIZE && board.height == BOARD_SIZE) {
            "merge_drop is played on a $BOARD_SIZE x $BOARD_SIZE board"
        }
        require(score >= 0) { "score must be non-negative" }
        require(nextItemId >= 1) { "next item id must be positive" }
        for (item in board.items) {
            require(item.cells.size == 1) { "merge_drop tiles are single-cell: ${item.id}" }
        }
    }

    companion object {
        const val BOARD_SIZE = 4

        /** Tiles present on a freshly generated board. */
        const val INITIAL_TILES = 2

        /** Stable tile-id scheme: t1, t2, ... shared by controller, generator and spawn policy. */
        fun tileId(index: Long): String = "t$index"
    }
}
