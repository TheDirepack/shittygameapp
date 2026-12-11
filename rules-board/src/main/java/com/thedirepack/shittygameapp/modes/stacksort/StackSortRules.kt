package com.thedirepack.shittygameapp.modes.stacksort

import com.thedirepack.shittygameapp.mechanics.transfer.Container
import com.thedirepack.shittygameapp.mechanics.transfer.ContainerTransferMechanic
import com.thedirepack.shittygameapp.mechanics.transfer.TransferPolicy
import com.thedirepack.shittygameapp.mechanics.transfer.TransferResult

/**
 * Game-specific policy for stack_sort: top-run selection, color compatibility, and the
 * homogeneity/fullness win rule. The canonical [ContainerTransferMechanic] owns capacity
 * checks and atomic container moves. Stacks are adapted to its take-from-source-front and
 * append-to-destination-back contract; the public board representation stays bottom-to-top.
 */
object StackSortRules {

    private val transferMechanic = ContainerTransferMechanic()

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
        if (stacks[fromIndex].isEmpty()) {
            return TransferCheck.Rejected(StackSortRejection.EMPTY_SOURCE)
        }
        val result = mechanicTransfer(stacks, capacity, fromIndex, toIndex)
        if (result.accepted) return TransferCheck.Ok
        val code = when {
            // The mode's full-before-color precedence is policy, even when the canonical
            // mechanic detects incompatibility before its own capacity check.
            stacks[toIndex].size >= capacity -> StackSortRejection.FULL_DESTINATION
            result.rejectionCode == "INCOMPATIBLE" -> StackSortRejection.MISMATCHED_COLOR
            result.rejectionCode == "DESTINATION_FULL" -> StackSortRejection.FULL_DESTINATION
            else -> error("unexpected canonical transfer rejection: ${result.rejectionCode}")
        }
        return TransferCheck.Rejected(code)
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
     * Applies a legal transfer through the canonical mechanic and returns the new stack
     * list, the number of items moved, and their color. Callers must check legality with
     * [checkTransfer] first.
     */
    fun applyTransfer(
        stacks: List<List<Int>>,
        capacity: Int,
        fromIndex: Int,
        toIndex: Int,
    ): Triple<List<List<Int>>, Int, Int> {
        val result = mechanicTransfer(stacks, capacity, fromIndex, toIndex)
        check(result.accepted) { "canonical transfer was rejected: ${result.rejectionCode}" }
        val newStacks = stacks.toMutableList()
        newStacks[fromIndex] = result.source.contents.asReversed()
        newStacks[toIndex] = result.destination.contents
        return Triple(newStacks.toList(), result.moved.size, result.moved.first())
    }

    /** Reverts [move] through the canonical transfer with an all-or-nothing restore policy. */
    fun applyUndo(
        stacks: List<List<Int>>,
        capacity: Int,
        move: StackSortMove,
    ): List<List<Int>> {
        val movedItems = stacks[move.toIndex].takeLast(move.count)
        check(movedItems.size == move.count && movedItems.all { it == move.color }) {
            "undo history is inconsistent with the board: top ${move.count} items of stack " +
                "${move.toIndex} are not the recorded ${move.color} run"
        }
        val result = mechanicTransfer(
            stacks = stacks,
            capacity = capacity,
            fromIndex = move.toIndex,
            toIndex = move.fromIndex,
            count = move.count,
            policy = StackSortRestorePolicy,
        )
        check(result.accepted) {
            when (result.rejectionCode) {
                "DESTINATION_FULL", "PARTIAL_NOT_ALLOWED" -> "undo would overflow stack ${move.fromIndex}"
                else -> "canonical undo was rejected: ${result.rejectionCode}"
            }
        }
        val newStacks = stacks.toMutableList()
        newStacks[move.toIndex] = result.source.contents.asReversed()
        newStacks[move.fromIndex] = result.destination.contents
        return newStacks.toList()
    }

    /** Adapts stack endpoints to the canonical take-front/append-back container transfer. */
    private fun mechanicTransfer(
        stacks: List<List<Int>>,
        capacity: Int,
        fromIndex: Int,
        toIndex: Int,
        count: Int = topRunLength(stacks[fromIndex]),
        policy: TransferPolicy<Int> = StackSortTransferPolicy,
    ): TransferResult<Int> {
        val source = Container(
            id = "stack-$fromIndex",
            contents = stacks[fromIndex].asReversed(),
            capacity = capacity,
        )
        val destination = Container(
            id = "stack-$toIndex",
            contents = stacks[toIndex],
            capacity = capacity,
        )
        return transferMechanic.transfer(
            source = source,
            destination = destination,
            count = count,
            policy = policy,
        )
    }

    /** Forward policy: items may only stack on their own color, and partial moves are legal. */
    private object StackSortTransferPolicy : TransferPolicy<Int> {
        override fun canTransfer(item: Int, source: Container<Int>, destination: Container<Int>): Boolean =
            destination.contents.isEmpty() || destination.contents.last() == item
    }

    /**
     * Undo policy: the recorded run is restored as one block. Undo history is only recorded
     * for accepted moves, so the source stack always still holds the run and no partial
     * restore is ever reasonable.
     */
    private object StackSortRestorePolicy : TransferPolicy<Int> {
        override fun canTransfer(item: Int, source: Container<Int>, destination: Container<Int>): Boolean = true

        override fun allowPartialTransfer(): Boolean = false
    }
}
