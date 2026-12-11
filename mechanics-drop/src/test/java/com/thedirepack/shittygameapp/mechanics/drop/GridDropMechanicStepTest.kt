package com.thedirepack.shittygameapp.mechanics.drop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GridDropMechanicStepTest {

    private val mechanic = GridDropMechanic()

    @Test
    fun `empty board steps to itself and is settled`() {
        val board = boardOf(4, 4)
        val result = mechanic.step(board, DropDirection.DOWN, FallingBlocksPolicy())
        assertTrue(result.changes.isEmpty())
        assertTrue(result.settled)
        assertEquals(board, result.board)
    }

    @Test
    fun `single body advances exactly one cell per step`() {
        val board = boardOf(4, 4, block("a", 1, 1))
        val first = mechanic.step(board, DropDirection.DOWN, FallingBlocksPolicy())
        assertEquals(
            listOf(DropChange("a", setOf(pos(1, 1)), setOf(pos(2, 1)))),
            first.changes,
        )
        assertEquals(setOf(pos(2, 1)), cellsOf(first, "a"))
        assertFalse(first.settled)

        val second = mechanic.step(first.board, DropDirection.DOWN, FallingBlocksPolicy())
        assertEquals(setOf(pos(3, 1)), cellsOf(second, "a"))

        val third = mechanic.step(second.board, DropDirection.DOWN, FallingBlocksPolicy())
        assertTrue(third.changes.isEmpty())
        assertTrue(third.settled)
    }

    @Test
    fun `vertical chain advances together in front-to-back order`() {
        val board = boardOf(4, 4, block("top", 0, 0), block("bottom", 2, 0))
        val result = mechanic.step(board, DropDirection.DOWN, FallingBlocksPolicy())
        assertEquals(
            listOf(
                DropChange("bottom", setOf(pos(2, 0)), setOf(pos(3, 0))),
                DropChange("top", setOf(pos(0, 0)), setOf(pos(1, 0))),
            ),
            result.changes,
        )
    }

    @Test
    fun `partially blocked multi-cell body does not move at all`() {
        val domino = piece("domino", pos(1, 0), pos(1, 1))
        val board = boardOf(3, 4, domino, obstacles = setOf(pos(2, 1)))
        val result = mechanic.step(board, DropDirection.DOWN, FallingBlocksPolicy())
        assertTrue(result.changes.isEmpty())
        assertTrue(result.settled)
        assertEquals(board, result.board)
    }

    @Test
    fun `multi-cell body moves only when its whole footprint fits`() {
        val domino = piece("domino", pos(1, 0), pos(1, 1))
        val board = boardOf(3, 4, domino)
        val result = mechanic.step(board, DropDirection.DOWN, FallingBlocksPolicy())
        assertEquals(
            listOf(
                DropChange("domino", setOf(pos(1, 0), pos(1, 1)), setOf(pos(2, 0), pos(2, 1))),
            ),
            result.changes,
        )
        assertEquals(setOf(pos(2, 0), pos(2, 1)), cellsOf(result, "domino"))
    }

    @Test
    fun `vertical body reuses its own trailing cells while moving`() {
        val domino = piece("domino", pos(0, 0), pos(1, 0))
        val board = boardOf(3, 4, domino)
        val result = mechanic.step(board, DropDirection.DOWN, FallingBlocksPolicy())
        assertEquals(
            listOf(
                DropChange("domino", setOf(pos(0, 0), pos(1, 0)), setOf(pos(1, 0), pos(2, 0))),
            ),
            result.changes,
        )
    }

    @Test
    fun `non-movable body never moves even with room below`() {
        val board = boardOf(3, 4, block("bolt", 0, 0, loose = false))
        val result = mechanic.step(board, DropDirection.DOWN, AnchoredStackPolicy())
        assertTrue(result.changes.isEmpty())
        assertTrue(result.settled)
        assertEquals(board, result.board)
    }

    @Test
    fun `non-movable body blocks the movable body above it`() {
        val board = boardOf(3, 4, block("crate", 1, 0), block("bolt", 2, 0, loose = false))
        val result = mechanic.step(board, DropDirection.DOWN, AnchoredStackPolicy())
        assertEquals(emptyList<DropChange>(), result.changes)
        assertTrue(result.settled)
        assertEquals(board, result.board)
    }

    @Test
    fun `step reports settled only when nothing can advance afterwards`() {
        // The body lands on the floor in this very step: changes exist, but it is settled.
        val board = boardOf(3, 3, block("a", 1, 0))
        val result = mechanic.step(board, DropDirection.DOWN, FallingBlocksPolicy())
        assertEquals(1, result.changes.size)
        assertTrue(result.settled)
        assertEquals(setOf(pos(2, 0)), cellsOf(result, "a"))
    }

    @Test
    fun `step never mutates the input board`() {
        val board = boardOf(3, 4, block("a", 0, 0), block("b", 1, 0))
        val snapshot = board.copy()
        mechanic.step(board, DropDirection.DOWN, FallingBlocksPolicy())
        assertEquals(snapshot, board)
    }

    @Test
    fun `interface defaults apply down direction and all bodies movable`() {
        val board = boardOf(3, 3, block("bolt", 0, 0, loose = false))
        val result = mechanic.step(board)
        assertEquals(setOf(pos(1, 0)), cellsOf(result, "bolt"))
        assertFalse(result.settled)
    }
}
