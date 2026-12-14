package com.thedirepack.shittygameapp.modes.stacksort

import com.thedirepack.shittygameapp.core.ModeState
import com.thedirepack.shittygameapp.core.Outcome

/**
 * Immutable snapshot of a stack_sort board.
 *
 * [stacks] holds bottom-to-top color palette ids per stack. Empty buffer stacks are
 * represented as empty lists. [undoHistory] is part of the state so that restoring a
 * snapshot preserves undo exactly; it is ordered oldest to newest.
 *
 * [outcome] is preserved verbatim on restore and is never recomputed by the
 * controller for a restored state.
 */
data class StackSortState(
    val stacks: List<List<Int>>,
    val capacity: Int,
    val undoHistory: List<StackSortMove>,
    override val outcome: Outcome,
    val hiddenCounts: List<Int> = emptyList(),
) : ModeState {
    init {
        require(capacity >= 1) { "capacity must be >= 1" }
        require(stacks.size >= 2) { "at least two stacks are required" }
        require(hiddenCounts.isEmpty() || hiddenCounts.size == stacks.size) {
            "hiddenCounts must be empty or match stacks.size"
        }
        for ((index, stack) in stacks.withIndex()) {
            require(stack.size <= capacity) { "stack $index exceeds capacity $capacity" }
            require(stack.all { it >= 1 }) { "stack $index contains a non-positive palette id" }
        }
        for (move in undoHistory) {
            require(move.fromIndex < stacks.size) { "undo move references stack ${move.fromIndex} out of range" }
            require(move.toIndex < stacks.size) { "undo move references stack ${move.toIndex} out of range" }
        }
    }

    /** Number of bottom layers hidden as mystery '?' bands in [stackIndex]. */
    fun hiddenCountFor(stackIndex: Int): Int =
        hiddenCounts.getOrElse(stackIndex) { 0 }.coerceIn(0, (stacks[stackIndex].size - 1).coerceAtLeast(0))
}
