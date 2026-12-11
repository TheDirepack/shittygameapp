package com.thedirepack.shittygameapp.modes.mergedrop

import com.thedirepack.shittygameapp.mechanics.grid.GridBoard

/**
 * Single-level undo snapshot: the exact board, score, spawn rng and id counter from
 * before the last accepted slide. It is part of [MergeDropState] so restoring a
 * snapshot preserves undo availability, and carrying the rng makes redoing the same
 * slide after an undo deterministic.
 */
data class MergeDropUndo(
    val board: GridBoard<Int>,
    val score: Long,
    val rng: Long,
    val nextItemId: Long,
)
