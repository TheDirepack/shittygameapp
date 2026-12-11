package com.thedirepack.shittygameapp.mechanics.drop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GridDropMechanicDirectionsTest {

    private val mechanic = GridDropMechanic()

    @Test
    fun `up moves the top-most body first and the body below it follows`() {
        val board = boardOf(3, 4, block("low", 2, 0), block("high", 1, 0))
        val result = mechanic.step(board, DropDirection.UP, FallingBlocksPolicy())
        assertEquals(
            listOf(
                DropChange("high", setOf(pos(1, 0)), setOf(pos(0, 0))),
                DropChange("low", setOf(pos(2, 0)), setOf(pos(1, 0))),
            ),
            result.changes,
        )
    }

    @Test
    fun `up movement lets a vertical body reuse its own trailing cells`() {
        val domino = piece("domino", pos(1, 0), pos(2, 0))
        val board = boardOf(2, 4, domino)
        val result = mechanic.step(board, DropDirection.UP, FallingBlocksPolicy())
        assertEquals(
            listOf(
                DropChange("domino", setOf(pos(1, 0), pos(2, 0)), setOf(pos(0, 0), pos(1, 0))),
            ),
            result.changes,
        )
    }

    @Test
    fun `up settle rests bodies against the ceiling`() {
        val board = boardOf(3, 4, block("a", 2, 0), block("b", 3, 0))
        val result = mechanic.settle(board, DropDirection.UP, FallingBlocksPolicy())
        assertTrue(result.settled)
        assertEquals(setOf(pos(0, 0)), cellsOf(result, "a"))
        assertEquals(setOf(pos(1, 0)), cellsOf(result, "b"))
    }

    @Test
    fun `left blocked domino stays atomic while a free body slides past later steps`() {
        val domino = piece("domino", pos(2, 1), pos(2, 2))
        val solo = block("solo", 2, 4)
        val board = boardOf(5, 3, domino, solo, obstacles = setOf(pos(2, 0)))
        val first = mechanic.step(board, DropDirection.LEFT, FallingBlocksPolicy())
        // Domino's destination hits the wall obstacle; the solo cell slides one cell left.
        assertEquals(
            listOf(DropChange("solo", setOf(pos(2, 4)), setOf(pos(2, 3)))),
            first.changes,
        )
        val settled = mechanic.settle(board, DropDirection.LEFT, FallingBlocksPolicy())
        assertTrue(settled.settled)
        assertEquals(setOf(pos(2, 1), pos(2, 2)), cellsOf(settled, "domino"))
        assertEquals(setOf(pos(2, 3)), cellsOf(settled, "solo"))
    }

    @Test
    fun `right moves the right-most body first and the body behind follows`() {
        val board = boardOf(4, 2, block("rear", 0, 0), block("front", 0, 1))
        val result = mechanic.step(board, DropDirection.RIGHT, FallingBlocksPolicy())
        assertEquals(
            listOf(
                DropChange("front", setOf(pos(0, 1)), setOf(pos(0, 2))),
                DropChange("rear", setOf(pos(0, 0)), setOf(pos(0, 1))),
            ),
            result.changes,
        )
    }

    @Test
    fun `right settle stacks bodies against the right wall in order`() {
        val board = boardOf(4, 2, block("rear", 1, 0), block("front", 1, 1))
        val result = mechanic.settle(board, DropDirection.RIGHT, FallingBlocksPolicy())
        assertTrue(result.settled)
        assertEquals(setOf(pos(1, 3)), cellsOf(result, "front"))
        assertEquals(setOf(pos(1, 2)), cellsOf(result, "rear"))
    }

    @Test
    fun `directions never move bodies across the leading edge`() {
        val board = boardOf(3, 3, block("a", 2, 1))
        assertTrue(mechanic.settle(board, DropDirection.DOWN, FallingBlocksPolicy()).settled)
        val up = mechanic.settle(board, DropDirection.UP, FallingBlocksPolicy())
        assertEquals(setOf(pos(0, 1)), cellsOf(up, "a"))
        assertTrue(up.settled)
        val left = mechanic.settle(up.board, DropDirection.LEFT, FallingBlocksPolicy())
        assertEquals(setOf(pos(0, 0)), cellsOf(left, "a"))
        assertTrue(left.settled)
        val right = mechanic.settle(left.board, DropDirection.RIGHT, FallingBlocksPolicy())
        assertEquals(setOf(pos(0, 2)), cellsOf(right, "a"))
        assertTrue(right.settled)
    }
}
