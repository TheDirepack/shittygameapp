package com.thedirepack.shittygameapp.mechanics.drop

import com.thedirepack.shittygameapp.mechanics.grid.GridBoard

data class DropResult<T>(
    val board: GridBoard<T>,
    val changes: List<DropChange>,
    val settled: Boolean,
)
