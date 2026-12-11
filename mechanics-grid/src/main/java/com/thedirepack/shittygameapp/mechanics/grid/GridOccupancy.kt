package com.thedirepack.shittygameapp.mechanics.grid

import com.thedirepack.shittygameapp.core.GridPosition

interface GridOccupancy<T> {
    val board: GridBoard<T>

    fun canPlace(item: GridItem<T>, cells: Set<GridPosition>): Boolean

    fun place(item: GridItem<T>, cells: Set<GridPosition>): GridResult<T>

    fun remove(itemId: String): GridResult<T>

    fun move(itemId: String, cells: Set<GridPosition>): GridResult<T>
}
