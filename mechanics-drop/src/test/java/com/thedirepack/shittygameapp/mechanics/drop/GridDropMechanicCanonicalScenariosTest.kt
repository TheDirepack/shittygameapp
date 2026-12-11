package com.thedirepack.shittygameapp.mechanics.drop

import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.mechanics.grid.GridBoard
import com.thedirepack.shittygameapp.mechanics.grid.GridItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Canonical scenarios with first-principles expected outcomes, written
 * independently of the mechanic's internal resolution order. A replay through
 * [GridDropMechanic.step] only proves self-consistency; these cases pin the
 * documented behavior itself: front-to-back chains, order preservation across
 * a settle, anchoring, whole-footprint atomicity, and genuine deadlocks.
 */
class GridDropMechanicCanonicalScenariosTest {

    private class Chip(val label: String)

    private val mechanic = GridDropMechanic()

    private val everything = DropPolicy<Chip> { true }

    private val anchored = DropPolicy<Chip> { it.value.label != "pin" }

    private fun chip(id: String, vararg cells: GridPosition, label: String = id): GridItem<Chip> =
        GridItem(id, cells.toSet(), Chip(label))

    private fun board(vararg items: GridItem<Chip>, width: Int, height: Int, obstacles: Set<GridPosition> = emptySet()): GridBoard<Chip> =
        GridBoard(width, height, items.toList(), obstacles)

    private fun cellsOf(board: GridBoard<Chip>, id: String): Set<GridPosition> =
        board.items.first { it.id == id }.cells

    private fun pos(row: Int, column: Int) = GridPosition(row, column)

    @Test
    fun `a single column packs to the floor preserving top-to-bottom order`() {
        // Column of four cells with gaps in a 1x8 shaft: after settling the
        // stack must be contiguous, original order preserved, floor at row 7.
        val start = board(
            chip("a", pos(0, 0)),
            chip("b", pos(2, 0)),
            chip("c", pos(4, 0)),
            chip("d", pos(6, 0)),
            width = 1,
            height = 8,
        )
        val result = mechanic.settle(start, DropDirection.DOWN, everything)
        assertTrue(result.settled)
        assertEquals(
            mapOf(
                "d" to setOf(pos(7, 0)),
                "c" to setOf(pos(6, 0)),
                "b" to setOf(pos(5, 0)),
                "a" to setOf(pos(4, 0)),
            ),
            result.board.items.associate { it.id to it.cells },
        )
        assertEquals(listOf("a", "b", "c", "d"), result.board.items.map { it.id })
    }

    @Test
    fun `a vertical domino chain settles without overlap and keeps each body whole`() {
        // Two dominoes with a one-cell gap: the gap must close completely.
        val start = board(
            chip("low", pos(3, 0), pos(3, 1)),
            chip("high", pos(0, 0), pos(0, 1)),
            width = 2,
            height = 5,
        )
        val result = mechanic.settle(start, DropDirection.DOWN, everything)
        assertTrue(result.settled)
        assertEquals(setOf(pos(4, 0), pos(4, 1)), cellsOf(result.board, "low"))
        assertEquals(setOf(pos(3, 0), pos(3, 1)), cellsOf(result.board, "high"))
    }

    @Test
    fun `horizontal chains slide together towards the leading wall`() {
        // Row of three cells with gaps in a 1x6 belt: LEFT packs them against
        // column 0, and bodies never pass one another so the row order holds.
        val start = board(
            chip("left", pos(0, 0)),
            chip("mid", pos(0, 2)),
            chip("right", pos(0, 4)),
            width = 6,
            height = 1,
        )
        val result = mechanic.settle(start, DropDirection.LEFT, everything)
        assertTrue(result.settled)
        assertEquals(
            mapOf(
                "left" to setOf(pos(0, 0)),
                "mid" to setOf(pos(0, 1)),
                "right" to setOf(pos(0, 2)),
            ),
            result.board.items.associate { it.id to it.cells },
        )

        // RIGHT packs against the last column with the same order preserved.
        val right = mechanic.settle(
            board(chip("left", pos(0, 1)), chip("mid", pos(0, 3)), chip("right", pos(0, 5)), width = 6, height = 1),
            DropDirection.RIGHT,
            everything,
        )
        assertTrue(right.settled)
        assertEquals(
            mapOf(
                "right" to setOf(pos(0, 5)),
                "mid" to setOf(pos(0, 4)),
                "left" to setOf(pos(0, 3)),
            ),
            right.board.items.associate { it.id to it.cells },
        )
    }

    @Test
    fun `an anchored body pins loose bodies above it from every direction`() {
        val vertical = board(
            chip("pin", pos(4, 0), label = "pin"),
            chip("crate", pos(0, 0)),
            width = 1,
            height = 5,
        )
        val down = mechanic.settle(vertical, DropDirection.DOWN, anchored)
        assertTrue(down.settled)
        assertEquals(setOf(pos(4, 0)), cellsOf(down.board, "pin"))
        assertEquals(setOf(pos(3, 0)), cellsOf(down.board, "crate"))

        // The pin blocks the crate horizontally too.
        val horizontal = board(
            chip("pin", pos(0, 0), label = "pin"),
            chip("crate", pos(0, 3)),
            width = 4,
            height = 1,
        )
        val left = mechanic.settle(horizontal, DropDirection.LEFT, anchored)
        assertEquals(setOf(pos(0, 1)), cellsOf(left.board, "crate"))

        // Upwards the crate rests on the ceiling, and the pin holds its ground.
        val up = mechanic.settle(vertical, DropDirection.UP, anchored)
        assertTrue(up.settled)
        assertEquals(setOf(pos(4, 0)), cellsOf(up.board, "pin"))
        assertEquals(setOf(pos(0, 0)), cellsOf(up.board, "crate"))
    }

    @Test
    fun `locked bodies deadlock instead of passing through one another`() {
        // The hook's hole is filled by the plug. Falling down or up, neither
        // body can ever move: each would have to pass through the other.
        val start = board(
            chip("hook", pos(0, 0), pos(2, 0)),
            chip("plug", pos(1, 0)),
            width = 3,
            height = 3,
        )
        for (direction in listOf(DropDirection.DOWN, DropDirection.UP, DropDirection.LEFT)) {
            val result = mechanic.settle(start, direction, everything)
            assertTrue("deadlock must be settled for $direction", result.settled)
            assertTrue("deadlock bodies must not move for $direction", result.changes.isEmpty())
            assertEquals(start, result.board)
        }

        // Sideways both bodies move: the hook's hole lets the plug through, and both
        // rest against the right wall.
        val sideways = mechanic.settle(start, DropDirection.RIGHT, everything)
        assertTrue(sideways.settled)
        assertEquals(setOf(pos(0, 2), pos(2, 2)), cellsOf(sideways.board, "hook"))
        assertEquals(setOf(pos(1, 2)), cellsOf(sideways.board, "plug"))
    }

    @Test
    fun `a partially blocked body stays whole and blocks the body behind it`() {
        // A horizontal domino cannot move down because one of its two cells
        // would land on an obstacle; it never slides one cell of itself.
        val start = board(
            chip("domino", pos(1, 0), pos(1, 1)),
            chip("behind", pos(0, 0)),
            width = 3,
            height = 4,
            obstacles = setOf(pos(2, 1)),
        )
        val result = mechanic.settle(start, DropDirection.DOWN, everything)
        assertTrue(result.settled)
        assertEquals(setOf(pos(1, 0), pos(1, 1)), cellsOf(result.board, "domino"))
        assertEquals(setOf(pos(0, 0)), cellsOf(result.board, "behind"))
    }

    @Test
    fun `settling towards a wall of obstacles packs bodies against the obstacle`() {
        // Falling down with an obstacle shelf at row 2: bodies rest on the shelf.
        val start = board(
            chip("a", pos(0, 1)),
            chip("b", pos(0, 2)),
            width = 4,
            height = 4,
            obstacles = setOf(pos(2, 1), pos(2, 2)),
        )
        val result = mechanic.settle(start, DropDirection.DOWN, everything)
        assertTrue(result.settled)
        assertEquals(setOf(pos(1, 1)), cellsOf(result.board, "a"))
        assertEquals(setOf(pos(1, 2)), cellsOf(result.board, "b"))

        // The same bodies rest on the ceiling when falling up with a roof.
        val roof = board(
            chip("a", pos(3, 1)),
            chip("b", pos(3, 2)),
            width = 4,
            height = 4,
            obstacles = setOf(pos(1, 1), pos(1, 2)),
        )
        val up = mechanic.settle(roof, DropDirection.UP, everything)
        assertEquals(setOf(pos(2, 1)), cellsOf(up.board, "a"))
        assertEquals(setOf(pos(2, 2)), cellsOf(up.board, "b"))
    }
}