package com.thedirepack.shittygameapp.mechanics.drop

import com.thedirepack.shittygameapp.mechanics.grid.GridBoard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class GridDropMechanicSettleTest {

    private val mechanic = GridDropMechanic()

    /** Three loose bodies falling to the floor of a 4x6 board, no obstacles. */
    private fun fallingBoard(): GridBoard<TestBlock> = boardOf(
        4, 6,
        block("a", 0, 1),
        block("b", 1, 1),
        block("c", 2, 3),
    )

    @Test
    fun `settle drops every loose body to its resting place`() {
        val result = mechanic.settle(fallingBoard(), DropDirection.DOWN, FallingBlocksPolicy())
        assertTrue(result.settled)
        assertEquals(
            boardOf(4, 6, block("a", 4, 1), block("b", 5, 1), block("c", 5, 3)),
            result.board,
        )
    }

    @Test
    fun `settle accumulates changes in stable order one cell at a time`() {
        val result = mechanic.settle(fallingBoard(), DropDirection.DOWN, FallingBlocksPolicy())
        assertEquals(
            listOf(
                DropChange("c", setOf(pos(2, 3)), setOf(pos(3, 3))),
                DropChange("b", setOf(pos(1, 1)), setOf(pos(2, 1))),
                DropChange("a", setOf(pos(0, 1)), setOf(pos(1, 1))),
                DropChange("c", setOf(pos(3, 3)), setOf(pos(4, 3))),
                DropChange("b", setOf(pos(2, 1)), setOf(pos(3, 1))),
                DropChange("a", setOf(pos(1, 1)), setOf(pos(2, 1))),
                DropChange("c", setOf(pos(4, 3)), setOf(pos(5, 3))),
                DropChange("b", setOf(pos(3, 1)), setOf(pos(4, 1))),
                DropChange("a", setOf(pos(2, 1)), setOf(pos(3, 1))),
                DropChange("b", setOf(pos(4, 1)), setOf(pos(5, 1))),
                DropChange("a", setOf(pos(3, 1)), setOf(pos(4, 1))),
            ),
            result.changes,
        )
    }

    @Test
    fun `settle preserves ids values footprints and item count`() {
        val board = boardOf(3, 5, piece("domino", pos(0, 0), pos(1, 0)), block("solo", 0, 2))
        val result = mechanic.settle(board, DropDirection.DOWN, FallingBlocksPolicy())
        assertEquals(2, result.board.items.size)
        assertEquals(setOf("domino", "solo"), result.board.items.map { it.id }.toSet())
        assertEquals(setOf(pos(3, 0), pos(4, 0)), cellsOf(result, "domino"))
        assertEquals(TestBlock(true), result.board.items.first { it.id == "domino" }.value)
        assertEquals(setOf(pos(4, 2)), cellsOf(result, "solo"))
        assertEquals(TestBlock(true), result.board.items.first { it.id == "solo" }.value)
    }

    @Test
    fun `settle is a fixpoint`() {
        val once = mechanic.settle(fallingBoard(), DropDirection.DOWN, FallingBlocksPolicy())
        assertTrue(once.settled)
        val twice = mechanic.settle(once.board, DropDirection.DOWN, FallingBlocksPolicy())
        assertTrue(twice.settled)
        assertTrue(twice.changes.isEmpty())
        assertEquals(once.board, twice.board)
    }

    @Test
    fun `settle respects the step budget and reports unsettled with partial progress`() {
        val result = mechanic.settle(fallingBoard(), DropDirection.DOWN, FallingBlocksPolicy(), maxSteps = 2)
        assertFalse(result.settled)
        assertEquals(6, result.changes.size)
        assertEquals(setOf(pos(2, 1)), cellsOf(result, "a"))
        assertEquals(setOf(pos(3, 1)), cellsOf(result, "b"))
        assertEquals(setOf(pos(4, 3)), cellsOf(result, "c"))
    }

    @Test
    fun `settle with an exact step budget still reports settled`() {
        val result = mechanic.settle(fallingBoard(), DropDirection.DOWN, FallingBlocksPolicy(), maxSteps = 4)
        assertTrue(result.settled)
        assertEquals(11, result.changes.size)
        assertEquals(
            boardOf(4, 6, block("a", 4, 1), block("b", 5, 1), block("c", 5, 3)),
            result.board,
        )
    }

    @Test
    fun `zero step budget moves nothing and settles only already settled boards`() {
        val midFall = fallingBoard()
        val suspended = mechanic.settle(midFall, DropDirection.DOWN, FallingBlocksPolicy(), maxSteps = 0)
        assertTrue(suspended.changes.isEmpty())
        assertEquals(midFall, suspended.board)
        assertFalse(suspended.settled)

        val grounded = boardOf(3, 3, block("a", 2, 0))
        val settled = mechanic.settle(grounded, DropDirection.DOWN, FallingBlocksPolicy(), maxSteps = 0)
        assertTrue(settled.settled)
        assertEquals(grounded, settled.board)
    }

    @Test
    fun `negative step budget is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            mechanic.settle(fallingBoard(), DropDirection.DOWN, FallingBlocksPolicy(), maxSteps = -1)
        }
    }

    @Test
    fun `tall column settles with bounded work and preserved order`() {
        val board = GridBoard(1, 20, (0 until 10).map { block("b$it", it, 0) })
        val result = mechanic.settle(board, DropDirection.DOWN, FallingBlocksPolicy())
        assertTrue(result.settled)
        assertEquals(100, result.changes.size) // 10 bodies x 10 cells each, then it stops
        for (i in 0 until 10) {
            assertEquals(setOf(pos(10 + i, 0)), cellsOf(result, "b$i"))
        }
        assertEquals(10, result.board.items.size)
    }

    @Test
    fun `settle stops at the budget without losing work already done`() {
        val board = GridBoard(1, 20, (0 until 10).map { block("b$it", it, 0) })
        val result = mechanic.settle(board, DropDirection.DOWN, FallingBlocksPolicy(), maxSteps = 3)
        assertFalse(result.settled)
        assertEquals(30, result.changes.size)
        for (i in 0 until 10) {
            assertEquals(setOf(pos(3 + i, 0)), cellsOf(result, "b$i"))
        }
    }

    @Test
    fun `settle default budget is bounded at one hundred steps`() {
        val board = GridBoard(1, 200, listOf(block("a", 0, 0)))
        val result = mechanic.settle(board)
        assertFalse(result.settled)
        assertEquals(setOf(pos(100, 0)), cellsOf(result, "a"))
    }
}
