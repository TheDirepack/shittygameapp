package com.thedirepack.shittygameapp.modes.stacksort

/**
 * Domain intents for stack_sort. Stack indices are positions in [StackSortState.stacks].
 */
sealed interface StackSortAction {
    /**
     * Move the top contiguous same-color run of items from [fromIndex] onto [toIndex].
     * The number of items moved is capped by the free capacity of [toIndex].
     */
    data class Transfer(val fromIndex: Int, val toIndex: Int) : StackSortAction

    /**
     * Revert the most recently accepted transfer recorded in [StackSortState.undoHistory].
     */
    data object Undo : StackSortAction
}
