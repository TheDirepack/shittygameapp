package com.thedirepack.shittygameapp.modes.arrowescape

import com.thedirepack.shittygameapp.core.GridPosition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArrowEscapeRulesTest {

    private fun arrow(id: String, direction: ArrowEscapeDirection, vararg cells: GridPosition) =
        ArrowEscapeArrow.of(id, direction, cells.toList())

    @Test
    fun `up sweep runs nearest edge first in column order`() {
        val a = arrow("a", ArrowEscapeDirection.UP, GridPosition(3, 3))
        assertEquals(
            listOf(
                GridPosition(2, 3),
                GridPosition(1, 3),
                GridPosition(0, 3),
            ),
            ArrowEscapeRules.sweptCells(a, width = 6, height = 6),
        )
    }

    @Test
    fun `down sweep runs to the bottom boundary`() {
        val a = arrow("a", ArrowEscapeDirection.DOWN, GridPosition(1, 2))
        assertEquals(
            listOf(
                GridPosition(2, 2),
                GridPosition(3, 2),
                GridPosition(4, 2),
                GridPosition(5, 2),
            ),
            ArrowEscapeRules.sweptCells(a, width = 6, height = 6),
        )
    }

    @Test
    fun `left sweep of a vertical bar walks columns outward per row`() {
        val a = arrow(
            "a",
            ArrowEscapeDirection.LEFT,
            GridPosition(2, 5),
            GridPosition(3, 5),
            GridPosition(4, 5),
        )
        assertEquals(
            listOf(
                GridPosition(2, 4),
                GridPosition(3, 4),
                GridPosition(4, 4),
                GridPosition(2, 3),
                GridPosition(3, 3),
                GridPosition(4, 3),
                GridPosition(2, 2),
                GridPosition(3, 2),
                GridPosition(4, 2),
                GridPosition(2, 1),
                GridPosition(3, 1),
                GridPosition(4, 1),
                GridPosition(2, 0),
                GridPosition(3, 0),
                GridPosition(4, 0),
            ),
            ArrowEscapeRules.sweptCells(a, width = 6, height = 6),
        )
    }

    @Test
    fun `right sweep of a horizontal bar runs along the row`() {
        val a = arrow(
            "a",
            ArrowEscapeDirection.RIGHT,
            GridPosition(2, 0),
            GridPosition(2, 1),
            GridPosition(2, 2),
        )
        assertEquals(
            listOf(
                GridPosition(2, 3),
                GridPosition(2, 4),
                GridPosition(2, 5),
            ),
            ArrowEscapeRules.sweptCells(a, width = 6, height = 6),
        )
    }

    @Test
    fun `a horizontal bar pointing up sweeps the full band above it`() {
        val a = arrow(
            "a",
            ArrowEscapeDirection.UP,
            GridPosition(2, 2),
            GridPosition(2, 3),
            GridPosition(2, 4),
        )
        assertEquals(
            listOf(
                GridPosition(1, 2),
                GridPosition(1, 3),
                GridPosition(1, 4),
                GridPosition(0, 2),
                GridPosition(0, 3),
                GridPosition(0, 4),
            ),
            ArrowEscapeRules.sweptCells(a, width = 6, height = 6),
        )
    }

    @Test
    fun `a vertical bar pointing up sweeps a single column`() {
        val a = arrow(
            "a",
            ArrowEscapeDirection.UP,
            GridPosition(2, 2),
            GridPosition(3, 2),
            GridPosition(4, 2),
        )
        assertEquals(
            listOf(
                GridPosition(1, 2),
                GridPosition(0, 2),
            ),
            ArrowEscapeRules.sweptCells(a, width = 6, height = 6),
        )
    }

    @Test
    fun `footprints touching the boundary sweep nothing`() {
        val up = arrow("up", ArrowEscapeDirection.UP, GridPosition(0, 3))
        val down = arrow("down", ArrowEscapeDirection.DOWN, GridPosition(5, 3))
        val left = arrow("left", ArrowEscapeDirection.LEFT, GridPosition(3, 0))
        val right = arrow("right", ArrowEscapeDirection.RIGHT, GridPosition(3, 5))
        assertEquals(emptyList<GridPosition>(), ArrowEscapeRules.sweptCells(up, 6, 6))
        assertEquals(emptyList<GridPosition>(), ArrowEscapeRules.sweptCells(down, 6, 6))
        assertEquals(emptyList<GridPosition>(), ArrowEscapeRules.sweptCells(left, 6, 6))
        assertEquals(emptyList<GridPosition>(), ArrowEscapeRules.sweptCells(right, 6, 6))
    }

    @Test
    fun `an empty swept path is never blocked`() {
        val state = ArrowEscapeState(6, 6, listOf(arrow("edge", ArrowEscapeDirection.UP, GridPosition(0, 0))))
        val board = ArrowEscapeRules.gridBoardOf(state)
        assertFalse(ArrowEscapeRules.sweepBlocked(board, emptyList()))
    }

    @Test
    fun `a sweep over free cells is not blocked`() {
        val state = ArrowEscapeState(6, 6, listOf(arrow("a", ArrowEscapeDirection.UP, GridPosition(3, 3))))
        val board = ArrowEscapeRules.gridBoardOf(state)
        val swept = ArrowEscapeRules.sweptCells(state.arrow("a")!!, 6, 6)
        assertFalse(ArrowEscapeRules.sweepBlocked(board, swept))
    }

    @Test
    fun `a sweep over any occupied cell is blocked`() {
        val state = ArrowEscapeState(
            6,
            6,
            listOf(
                arrow("target", ArrowEscapeDirection.UP, GridPosition(3, 3)),
                arrow("blocker", ArrowEscapeDirection.DOWN, GridPosition(1, 3)),
            ),
        )
        val board = ArrowEscapeRules.gridBoardOf(state)
        val swept = ArrowEscapeRules.sweptCells(state.arrow("target")!!, 6, 6)
        assertTrue(ArrowEscapeRules.sweepBlocked(board, swept))
    }

    @Test
    fun `removal through the engine reduces the board`() {
        val state = ArrowEscapeState(
            6,
            6,
            listOf(
                arrow("a", ArrowEscapeDirection.UP, GridPosition(3, 3)),
                arrow("b", ArrowEscapeDirection.UP, GridPosition(0, 0)),
            ),
        )
        val board = ArrowEscapeRules.gridBoardOf(state)
        val reduced = ArrowEscapeRules.removeArrow(board, "a")
        assertEquals(listOf("b"), reduced.items.map { it.id })
    }
}
