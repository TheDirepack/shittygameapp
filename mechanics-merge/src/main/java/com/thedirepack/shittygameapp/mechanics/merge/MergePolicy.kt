package com.thedirepack.shittygameapp.mechanics.merge

import com.thedirepack.shittygameapp.mechanics.grid.GridBoard

fun interface MergePolicy<T> {
    /** Proposes stable, nonoverlapping merges for one resolution step. */
    fun propose(board: GridBoard<T>): List<MergeCandidate<T>>
}
