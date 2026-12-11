package com.thedirepack.shittygameapp.mechanics.grid

import com.thedirepack.shittygameapp.core.GridPosition

data class GridItem<T>(
    val id: String,
    val cells: Set<GridPosition>,
    val value: T,
) {
    init {
        require(id.isNotBlank())
        require(cells.isNotEmpty())
    }
}
