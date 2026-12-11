package com.thedirepack.shittygameapp.modes.stacksort

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StackSortRulesTest {

    @Test
    fun `topRunLength counts the trailing same-color run`() {
        assertEquals(0, StackSortRules.topRunLength(emptyList()))
        assertEquals(1, StackSortRules.topRunLength(listOf(1)))
        assertEquals(2, StackSortRules.topRunLength(listOf(2, 1, 1)))
        assertEquals(3, StackSortRules.topRunLength(listOf(1, 2, 2, 2)))
        assertEquals(4, StackSortRules.topRunLength(listOf(2, 2, 2, 2)))
        assertEquals(1, StackSortRules.topRunLength(listOf(2, 2, 2, 1)))
    }

    @Test
    fun `isComplete requires full and homogeneous`() {
        assertTrue(StackSortRules.isComplete(listOf(1, 1, 1, 1), 4))
        assertFalse(StackSortRules.isComplete(listOf(1, 1, 1), 4))
        assertFalse(StackSortRules.isComplete(listOf(1, 1, 1, 2), 4))
        assertFalse(StackSortRules.isComplete(emptyList(), 4))
    }

    @Test
    fun `isWon requires every nonempty stack to be full and homogeneous`() {
        assertTrue(StackSortRules.isWon(listOf(listOf(1, 1, 1, 1), emptyList(), listOf(2, 2, 2, 2)), 4))
        assertFalse(StackSortRules.isWon(listOf(listOf(1, 1, 1, 1), listOf(2, 2, 2)), 4))
        assertFalse(StackSortRules.isWon(listOf(listOf(1, 1, 1, 1), listOf(2, 2, 2, 1)), 4))
        assertFalse(StackSortRules.isWon(listOf(listOf(1, 1, 1, 2), listOf(2, 2, 2, 2)), 4))
    }

    @Test
    fun `checkTransfer rejects out of range indices`() {
        val stacks = listOf(listOf(1), emptyList())
        val rejected = StackSortRules.checkTransfer(stacks, 4, -1, 1)
        assertTrue(rejected is StackSortRules.TransferCheck.Rejected)
        assertEquals(StackSortRejection.INVALID_STACK_INDEX, (rejected as StackSortRules.TransferCheck.Rejected).code)
        assertEquals(
            StackSortRejection.INVALID_STACK_INDEX,
            (StackSortRules.checkTransfer(stacks, 4, 0, 5) as StackSortRules.TransferCheck.Rejected).code,
        )
    }

    @Test
    fun `checkTransfer rejects self transfer`() {
        val stacks = listOf(listOf(1))
        val rejected = StackSortRules.checkTransfer(stacks, 4, 0, 0)
        assertEquals(StackSortRejection.SELF_TRANSFER, (rejected as StackSortRules.TransferCheck.Rejected).code)
    }

    @Test
    fun `checkTransfer rejects empty source`() {
        val stacks = listOf(emptyList(), listOf(2))
        val rejected = StackSortRules.checkTransfer(stacks, 4, 0, 1)
        assertEquals(StackSortRejection.EMPTY_SOURCE, (rejected as StackSortRules.TransferCheck.Rejected).code)
    }

    @Test
    fun `checkTransfer rejects full destination`() {
        val stacks = listOf(listOf(1, 1), listOf(2, 2, 2, 2))
        val rejected = StackSortRules.checkTransfer(stacks, 4, 0, 1)
        assertEquals(StackSortRejection.FULL_DESTINATION, (rejected as StackSortRules.TransferCheck.Rejected).code)
    }

    @Test
    fun `checkTransfer rejects mismatched top color`() {
        val stacks = listOf(listOf(1, 1), listOf(2, 2))
        val rejected = StackSortRules.checkTransfer(stacks, 4, 0, 1)
        assertEquals(StackSortRejection.MISMATCHED_COLOR, (rejected as StackSortRules.TransferCheck.Rejected).code)
    }

    @Test
    fun `checkTransfer accepts same color and empty destination`() {
        val sameColor = listOf(listOf(1, 1), listOf(1, 1, 1))
        assertEquals(StackSortRules.TransferCheck.Ok, StackSortRules.checkTransfer(sameColor, 4, 0, 1))
        val emptyDest = listOf(listOf(2, 2), emptyList())
        assertEquals(StackSortRules.TransferCheck.Ok, StackSortRules.checkTransfer(emptyDest, 4, 0, 1))
    }

    @Test
    fun `transferCount is capped by destination room and source run length`() {
        // Source run of 3, destination [2,1] (top color 1) has room 2.
        val roomLimited = listOf(listOf(1, 1, 1), listOf(2, 1))
        assertEquals(2, StackSortRules.transferCount(roomLimited, 4, 0, 1))
        // Source run of 2, empty destination with room for 4.
        val runLimited = listOf(listOf(2, 1, 1), emptyList())
        assertEquals(2, StackSortRules.transferCount(runLimited, 4, 0, 1))
        // Full room available, run is the limit.
        val tallRun = listOf(listOf(2, 1, 1, 1, 1), emptyList())
        assertEquals(4, StackSortRules.transferCount(tallRun, 5, 0, 1))
    }

    @Test
    fun `applyTransfer moves the capped run preserving order`() {
        val stacks = listOf(listOf(2, 1, 1, 1), listOf(2, 1), emptyList())
        val (newStacks, count, color) = StackSortRules.applyTransfer(stacks, 4, 0, 1)
        assertEquals(2, count)
        assertEquals(1, color)
        assertEquals(listOf(2, 1), newStacks[0])
        assertEquals(listOf(2, 1, 1, 1), newStacks[1])
        assertEquals(emptyList<Int>(), newStacks[2])
    }

    @Test
    fun `applyUndo restores the recorded run through the canonical transfer`() {
        val stacks = listOf(listOf(1, 1), emptyList(), listOf(2, 1, 1))
        val restored = StackSortRules.applyUndo(stacks, 4, StackSortMove(1, 2, 2, 1))
        assertEquals(listOf(listOf(1, 1), listOf(1, 1), listOf(2)), restored)
    }

    @Test
    fun `applyUndo throws when the destination would overflow`() {
        val stacks = listOf(listOf(1, 1, 1, 1), listOf(1), emptyList())
        val error = org.junit.Assert.assertThrows(IllegalStateException::class.java) {
            StackSortRules.applyUndo(stacks, 4, StackSortMove(0, 1, 1, 1))
        }
        assertTrue(error.message!!.contains("undo would overflow"))
    }
}
