package com.thedirepack.shittygameapp.mechanics.merge

import com.thedirepack.shittygameapp.mechanics.grid.GridBoard

data class MergeResult<T>(
    val board: GridBoard<T>,
    val changes: List<MergeChange<T>>,
)
