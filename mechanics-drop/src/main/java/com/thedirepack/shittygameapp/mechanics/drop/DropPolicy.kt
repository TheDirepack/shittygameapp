package com.thedirepack.shittygameapp.mechanics.drop

import com.thedirepack.shittygameapp.mechanics.grid.GridItem

fun interface DropPolicy<T> {
    fun isMovable(item: GridItem<T>): Boolean

    companion object {
        fun <T> allMovable(): DropPolicy<T> = DropPolicy { true }
    }
}
