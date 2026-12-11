package com.thedirepack.shittygameapp.mechanics.merge

import com.thedirepack.shittygameapp.mechanics.grid.GridItem

data class MergeCandidate<T>(
    val inputs: List<GridItem<T>>,
    val output: GridItem<T>,
) {
    init {
        require(inputs.size >= 2)
        require(inputs.map { it.id }.distinct().size == inputs.size)
        require(inputs.none { it.id == output.id })
    }
}
