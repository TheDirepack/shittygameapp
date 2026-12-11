package com.thedirepack.shittygameapp.mechanics.drop

import org.junit.Assert.assertEquals
import org.junit.Test

class GridDropMechanicOrderingTest {

    private val mechanic = GridDropMechanic()

    @Test
    fun `equal front distance keeps the board's own item order`() {
        val board = boardOf(3, 3, block("first", 0, 0), block("second", 0, 1))
        val result = mechanic.step(board, DropDirection.DOWN, FallingBlocksPolicy())
        assertEquals(listOf("first", "second"), result.changes.map { it.itemId })
    }

    @Test
    fun `front-to-back order overrides board item order`() {
        val board = boardOf(3, 3, block("rear", 0, 0), block("front", 1, 0))
        val result = mechanic.step(board, DropDirection.DOWN, FallingBlocksPolicy())
        assertEquals(listOf("front", "rear"), result.changes.map { it.itemId })
        // The front body vacated the cell, so the rear body still advances this step.
        assertEquals(setOf(pos(1, 0)), cellsOf(result, "rear"))
    }

    @Test
    fun `diagonal interleave waits for the next step instead of overlapping`() {
        val diagonal = piece("diagonal", pos(0, 0), pos(1, 1))
        val board = boardOf(4, 4, diagonal, block("front", 1, 0))
        val first = mechanic.step(board, DropDirection.DOWN, FallingBlocksPolicy())
        // Equal front distance; board order puts the diagonal body first, and it is
        // blocked by the front body's cell. It skips atomically instead of overlapping.
        assertEquals(listOf("front"), first.changes.map { it.itemId })
        assertEquals(setOf(pos(0, 0), pos(1, 1)), cellsOf(first, "diagonal"))
        assertEquals(setOf(pos(2, 0)), cellsOf(first, "front"))

        val second = mechanic.step(first.board, DropDirection.DOWN, FallingBlocksPolicy())
        assertEquals(listOf("front", "diagonal"), second.changes.map { it.itemId })
        assertEquals(setOf(pos(3, 0)), cellsOf(second, "front"))
        assertEquals(setOf(pos(1, 0), pos(2, 1)), cellsOf(second, "diagonal"))
    }

    @Test
    fun `resolution is deterministic across repeated calls`() {
        val board = boardOf(4, 6, block("a", 0, 1), block("b", 1, 1), block("c", 2, 3))
        assertEquals(
            mechanic.settle(board, DropDirection.DOWN, FallingBlocksPolicy()),
            mechanic.settle(board, DropDirection.DOWN, FallingBlocksPolicy()),
        )
    }

    @Test
    fun `item list order survives resolution`() {
        val board = boardOf(4, 6, block("a", 0, 1), block("b", 1, 1), block("c", 2, 3))
        val result = mechanic.settle(board, DropDirection.DOWN, FallingBlocksPolicy())
        assertEquals(listOf("a", "b", "c"), result.board.items.map { it.id })
    }
}
