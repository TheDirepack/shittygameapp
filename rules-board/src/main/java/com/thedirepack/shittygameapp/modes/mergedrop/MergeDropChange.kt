package com.thedirepack.shittygameapp.modes.mergedrop

import com.thedirepack.shittygameapp.mechanics.grid.GridBoard
import com.thedirepack.shittygameapp.mechanics.drop.DropChange
import com.thedirepack.shittygameapp.mechanics.drop.DropDirection
import com.thedirepack.shittygameapp.mechanics.grid.GridItem

/**
 * Stable change records for merge_drop. merge_drop is a fully discrete game: all
 * work happens synchronously inside dispatch, so step is a documented no-op and
 * never emits these. They are the change vocabulary recorded for dispatched work
 * (see [MergeDropController.lastChanges]) and for future step-based pipelines.
 */
sealed interface MergeDropChange {
    /** One accepted slide: relocated survivors, committed merges, the spawn, and the score delta. */
    data class Slid(
        val direction: DropDirection,
        val moved: List<DropChange>,
        val mergeOutputs: List<GridItem<Int>>,
        val spawned: GridItem<Int>?,
        val scoreGained: Long,
    ) : MergeDropChange

    /** One accepted undo: the board and score that were restored. */
    data class Undone(
        val restoredBoard: GridBoard<Int>,
        val restoredScore: Long,
    ) : MergeDropChange
}
