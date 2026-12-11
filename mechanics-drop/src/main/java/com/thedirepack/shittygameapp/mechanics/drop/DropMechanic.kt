package com.thedirepack.shittygameapp.mechanics.drop

import com.thedirepack.shittygameapp.mechanics.grid.GridBoard

interface DropMechanic {
    fun <T> step(
        board: GridBoard<T>,
        direction: DropDirection = DropDirection.DOWN,
        policy: DropPolicy<T> = DropPolicy.allMovable(),
    ): DropResult<T>

    fun <T> settle(
        board: GridBoard<T>,
        direction: DropDirection = DropDirection.DOWN,
        policy: DropPolicy<T> = DropPolicy.allMovable(),
        maxSteps: Int = 100,
    ): DropResult<T>
}
