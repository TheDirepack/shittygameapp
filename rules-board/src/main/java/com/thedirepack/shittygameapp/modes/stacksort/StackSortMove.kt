package com.thedirepack.shittygameapp.modes.stacksort

/**
 * Record of a committed transfer, kept in [StackSortState.undoHistory] so it can be
 * reverted exactly. [color] is the palette id of the moved items.
 */
data class StackSortMove(
    val fromIndex: Int,
    val toIndex: Int,
    val count: Int,
    val color: Int,
) {
    init {
        require(fromIndex >= 0) { "fromIndex must be >= 0" }
        require(toIndex >= 0) { "toIndex must be >= 0" }
        require(count >= 1) { "count must be >= 1" }
        require(color >= 1) { "color must be a positive palette id" }
    }
}
