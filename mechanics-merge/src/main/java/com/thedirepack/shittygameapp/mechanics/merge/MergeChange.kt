package com.thedirepack.shittygameapp.mechanics.merge

import com.thedirepack.shittygameapp.mechanics.grid.GridItem

data class MergeChange<T>(
    val inputIds: List<String>,
    val output: GridItem<T>,
)
