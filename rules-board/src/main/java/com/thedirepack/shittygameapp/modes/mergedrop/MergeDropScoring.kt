package com.thedirepack.shittygameapp.modes.mergedrop

import com.thedirepack.shittygameapp.mechanics.grid.GridItem

/** merge_drop scoring policy: every merge adds its output tier to the score. */
object MergeDropScoring {
    fun scoreGained(mergeOutputs: List<GridItem<Int>>): Long = mergeOutputs.sumOf { it.value.toLong() }
}
