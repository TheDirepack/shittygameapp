package com.thedirepack.shittygameapp.mechanics.grid

import com.thedirepack.shittygameapp.core.GridPosition

data class GridBoard<T>(
    val width: Int,
    val height: Int,
    val items: List<GridItem<T>> = emptyList(),
    val obstacles: Set<GridPosition> = emptySet(),
) {
    init {
        require(width > 0 && height > 0)
        require(items.map { it.id }.distinct().size == items.size)
        val cells = items.flatMap { it.cells } + obstacles
        require(cells.all { it.row in 0 until height && it.column in 0 until width })
        require(cells.size == cells.distinct().size) { "Occupied cells must be unique" }
    }
}
