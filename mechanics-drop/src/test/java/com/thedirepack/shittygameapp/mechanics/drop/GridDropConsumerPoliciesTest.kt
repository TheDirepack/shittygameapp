package com.thedirepack.shittygameapp.mechanics.drop

import com.thedirepack.shittygameapp.mechanics.grid.GridBoard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Two consumer policies with different rules drive the same [GridDropMechanic]
 * instance without either consumer's rules leaking into the mechanic.
 */
class GridDropConsumerPoliciesTest {

    private val mechanic = GridDropMechanic()

    /**
     * Column 0: crate1 (row 0), crate2 (row 1), bolt anchored at row 2, empty floor below.
     * The consumers disagree about the bolt: consumer A lets it fall, consumer B pins it.
     */
    private fun mixedBoard(): GridBoard<TestBlock> = boardOf(
        2, 5,
        block("crate1", 0, 0),
        block("crate2", 1, 0),
        block("bolt", 2, 0, loose = false),
    )

    @Test
    fun `consumer policies disagree exactly on anchored bodies`() {
        val anchored = block("bolt", 0, 0, loose = false)
        val loose = block("crate", 1, 0)
        assertFalse(AnchoredStackPolicy().isMovable(anchored))
        assertTrue(AnchoredStackPolicy().isMovable(loose))
        assertTrue(FallingBlocksPolicy().isMovable(anchored))
        assertTrue(FallingBlocksPolicy().isMovable(loose))
    }

    @Test
    fun `falling blocks consumer drops every body to the floor in order`() {
        val result = mechanic.settle(mixedBoard(), DropDirection.DOWN, FallingBlocksPolicy())
        assertTrue(result.settled)
        assertEquals(setOf(pos(4, 0)), cellsOf(result, "bolt"))
        assertEquals(setOf(pos(3, 0)), cellsOf(result, "crate2"))
        assertEquals(setOf(pos(2, 0)), cellsOf(result, "crate1"))
    }

    @Test
    fun `anchored stack consumer holds the bolt and loose crates cannot pass it`() {
        val result = mechanic.settle(mixedBoard(), DropDirection.DOWN, AnchoredStackPolicy())
        assertTrue(result.settled)
        assertTrue(result.changes.isEmpty())
        assertEquals(mixedBoard(), result.board)
    }

    @Test
    fun `anchored stack consumer still moves loose bodies while the bolt stays pinned`() {
        // Bolt anchored at the floor: crates slide down and rest on top of it.
        val board = boardOf(
            2, 5,
            block("crate1", 0, 0),
            block("crate2", 1, 0),
            block("bolt", 4, 0, loose = false),
        )
        val result = mechanic.settle(board, DropDirection.DOWN, AnchoredStackPolicy())
        assertTrue(result.settled)
        assertEquals(4, result.changes.size) // two crates, two cells each
        assertEquals(setOf(pos(4, 0)), cellsOf(result, "bolt"))
        assertEquals(setOf(pos(3, 0)), cellsOf(result, "crate2"))
        assertEquals(setOf(pos(2, 0)), cellsOf(result, "crate1"))
    }

    @Test
    fun `one mechanic instance serves both consumers interchangeably without state`() {
        val fallingFirst = mechanic.settle(mixedBoard(), DropDirection.DOWN, FallingBlocksPolicy())
        val anchoredFirst = mechanic.settle(mixedBoard(), DropDirection.DOWN, AnchoredStackPolicy())
        val anchoredAgain = mechanic.settle(mixedBoard(), DropDirection.DOWN, AnchoredStackPolicy())
        val fallingAgain = mechanic.settle(mixedBoard(), DropDirection.DOWN, FallingBlocksPolicy())
        assertEquals(fallingFirst, fallingAgain)
        assertEquals(anchoredFirst, anchoredAgain)
        assertNotEquals(fallingFirst.board, anchoredFirst.board)
    }

    @Test
    fun `results are fresh boards and the input snapshot survives every policy`() {
        val board = mixedBoard()
        val snapshot = board.copy()
        val falling = mechanic.settle(board, DropDirection.DOWN, FallingBlocksPolicy())
        assertFalse(falling.board === board)
        assertEquals(snapshot, board)
        val pinned = mechanic.settle(board, DropDirection.DOWN, AnchoredStackPolicy())
        assertEquals(snapshot, board)
        assertEquals(board, pinned.board)
    }
}
