package com.thedirepack.shittygameapp.mechanics.merge

import com.thedirepack.shittygameapp.mechanics.grid.GridBoard

interface MergeMechanic {
    fun <T> resolve(board: GridBoard<T>, policy: MergePolicy<T>): MergeResult<T>
}
