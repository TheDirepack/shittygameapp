package com.thedirepack.shittygameapp.mechanics.drop

import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.mechanics.grid.GridBoard
import com.thedirepack.shittygameapp.mechanics.grid.GridItem

/**
 * Stable front-to-back resolution order for one drop step: the body closest to
 * the leading edge moves first, so chains never overlap or duplicate, and
 * bodies at equal distance keep the board's own item order. Only bodies the
 * [DropPolicy] marks movable are returned.
 */
internal object DropResolutionOrder {

    fun <T> movableInResolutionOrder(
        board: GridBoard<T>,
        direction: DropDirection,
        policy: DropPolicy<T>,
    ): List<GridItem<T>> =
        board.items.withIndex()
            .filter { policy.isMovable(it.value) }
            .sortedWith(orderComparator(direction))
            .map { it.value }

    /** Front bodies first; bodies at equal distance keep the board's item order. */
    private fun <T> orderComparator(
        direction: DropDirection,
    ): Comparator<IndexedValue<GridItem<T>>> {
        val byLeading = compareBy<IndexedValue<GridItem<T>>> { leadingCoordinate(it.value.cells, direction) }
        return if (movesTowardGreaterCoordinate(direction)) byLeading.reversed().thenBy { it.index } else byLeading.thenBy { it.index }
    }

    /** Coordinate of the body edge that faces the destination side. */
    private fun leadingCoordinate(cells: Set<GridPosition>, direction: DropDirection): Int = when (direction) {
        DropDirection.DOWN -> cells.maxOf { it.row }
        DropDirection.UP -> cells.minOf { it.row }
        DropDirection.LEFT -> cells.minOf { it.column }
        DropDirection.RIGHT -> cells.maxOf { it.column }
    }

    /** True when movement goes toward greater rows or columns (DOWN, RIGHT). */
    private fun movesTowardGreaterCoordinate(direction: DropDirection): Boolean = when (direction) {
        DropDirection.DOWN, DropDirection.RIGHT -> true
        DropDirection.UP, DropDirection.LEFT -> false
    }
}
