package com.thedirepack.shittygameapp.modes.stacksort

/**
 * Stable change records for stack_sort. stack_sort is a fully discrete game: all work
 * happens synchronously inside [com.thedirepack.shittygameapp.core.GameController.dispatch],
 * so [com.thedirepack.shittygameapp.core.GameController.step] is a documented no-op and
 * never emits these. They are the change vocabulary recorded for dispatched work and for
 * future step-based pipelines.
 */
sealed interface StackSortChange {
    data class Transferred(
        val fromIndex: Int,
        val toIndex: Int,
        val count: Int,
        val color: Int,
    ) : StackSortChange

    data class Undone(
        val fromIndex: Int,
        val toIndex: Int,
        val count: Int,
        val color: Int,
    ) : StackSortChange
}
