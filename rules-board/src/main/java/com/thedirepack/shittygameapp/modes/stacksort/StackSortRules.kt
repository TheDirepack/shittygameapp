package com.thedirepack.shittygameapp.modes.stacksort

/**
 * Game-specific policy for stack_sort: top-run selection, transfer legality, capacity
 * capping, and the homogeneity/fullness win rule. This is the policy seam of the mode —
 * the controller, generator, and tests all call these functions and nothing else encodes
 * the rules. There is deliberately no grid, drop, or merge mechanic here; the mode does
 * not have one, and this file must not grow a copy of a shared mechanic if one appears.
 */
object StackSortRules {

    /** Length of the contiguous same-color run at the top of [stack] (bottom-to-top list). */
    fun topRunLength(stack: List<Int>): Int {
        if (stack.isEmpty()) return 0
        val top = stack.last()
        var length = 0
        for (i in stack.indices.reversed()) {
            if (stack[i] != top) break
            length++
        }
        return length
    }

    /** A stack is complete when it is full and every item in it shares one color. */
    fun isComplete(stack: List<Int>, capacity: Int): Boolean =
        stack.size == capacity && stack.all { it == stack.first() }

    /** Win: every nonempty stack is full and homogeneous. Empty stacks are always fine. */
    fun isWon(stacks: List<List<Int>>, capacity: Int): Boolean =
        stacks.all { it.isEmpty() || isComplete(it, capacity) }

    /**
     * Outcome of attempting a transfer. [Rejected] carries a [StackSortRejection] code.
     * Validation order is stable: index bounds, self transfer, empty source, full
     * destination, color mismatch.
     */
    sealed interface TransferCheck {
        data object Ok : TransferCheck
        data class Rejected(val code: String) : TransferCheck
    }

    fun checkTransfer(
        stacks: List<List<Int>>,
        capacity: Int,
        fromIndex: Int,
        toIndex: Int,
    ): TransferCheck {
        if (fromIndex !in stacks.indices || toIndex !in stacks.indices) {
            return TransferCheck.Rejected(StackSortRejection.INVALID_STACK_INDEX)
        }
        if (fromIndex == toIndex) {
            return TransferCheck.Rejected(StackSortRejection.SELF_TRANSFER)
        }
        val source = stacks[fromIndex]
        if (source.isEmpty()) {
            return TransferCheck.Rejected(StackSortRejection.EMPTY_SOURCE)
        }
        val destination = stacks[toIndex]
        if (destination.size >= capacity) {
            return TransferCheck.Rejected(StackSortRejection.FULL_DESTINATION)
        }
        if (destination.isNotEmpty() && destination.last() != source.last()) {
            return TransferCheck.Rejected(StackSortRejection.MISMATCHED_COLOR)
        }
        return TransferCheck.Ok
    }

    /** How many items a legal transfer moves: the source run capped by destination room. */
    fun transferCount(
        stacks: List<List<Int>>,
        capacity: Int,
        fromIndex: Int,
        toIndex: Int,
    ): Int {
        val source = stacks[fromIndex]
        val room = capacity - stacks[toIndex].size
        return minOf(topRunLength(source), room)
    }

    /**
     * Applies a legal transfer and returns the new stack list, the number of items moved,
     * and their color. Callers must check legality with [checkTransfer] first.
     */
    fun applyTransfer(
        stacks: List<List<Int>>,
        capacity: Int,
        fromIndex: Int,
        toIndex: Int,
    ): Triple<List<List<Int>>, Int, Int> {
        val count = transferCount(stacks, capacity, fromIndex, toIndex)
        val color = stacks[fromIndex].last()
        val moved = List(count) { color }
        val newStacks = stacks.toMutableList()
        newStacks[fromIndex] = stacks[fromIndex].subList(0, stacks[fromIndex].size - count).toList()
        newStacks[toIndex] = stacks[toIndex] + moved
        return Triple(newStacks.toList(), count, color)
    }
}
