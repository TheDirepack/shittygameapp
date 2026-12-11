package com.thedirepack.shittygameapp.mechanics.grid

import com.thedirepack.shittygameapp.core.GridPosition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Placement of stable item IDs with multi-cell footprints: whole-footprint
 * validation before every commit, deterministic rejection codes, and total
 * atomicity — a rejected placement leaves the engine exactly as it was.
 */
class GridOccupancyEnginePlacementTest {

    private val initial = boardOf(
        3, 4,
        chip("anchor", 0, 0),
        obstacles = setOf(pos(2, 2)),
    )

    @Test
    fun `engine starts on the initial board with no mutations applied`() {
        val engine = GridOccupancyEngine(initial)
        assertEquals(initial, engine.board)
        assertEquals(setOf("anchor"), engine.board.items.map { it.id }.toSet())
    }

    @Test
    fun `places a single-cell item with its value preserved`() {
        val engine = GridOccupancyEngine(initial)
        val result = engine.place(chip("a", 1, 1, label = "apple"), cellsOf(pos(1, 1)))
        assertTrue(result.accepted)
        assertNull(result.rejectionCode)
        assertEquals(Chip("apple"), result.board.items.first { it.id == "a" }.value)
        assertEquals(cellsOf(pos(1, 1)), cellsOn(result.board, "a"))
    }

    @Test
    fun `places a multi-cell footprint atomically`() {
        val engine = GridOccupancyEngine(initial)
        val footprint = cellsOf(pos(1, 0), pos(1, 1), pos(2, 0), pos(2, 1))
        val result = engine.place(chip("block", footprint), footprint)
        assertTrue(result.accepted)
        assertEquals(footprint, cellsOn(result.board, "block"))
        assertEquals(setOf(GridPosition(0, 0)), cellsOn(result.board, "anchor"))
    }

    @Test
    fun `committed footprint supersedes the item's own cells`() {
        val engine = GridOccupancyEngine(initial)
        val stale = chip("a", cellsOf(pos(0, 0), pos(9, 9)))
        val footprint = cellsOf(pos(1, 1))
        val result = engine.place(stale, footprint)
        assertTrue(result.accepted)
        assertEquals(footprint, cellsOn(result.board, "a"))
    }

    @Test
    fun `result board keeps board geometry and obstacles`() {
        val engine = GridOccupancyEngine(initial)
        val result = engine.place(chip("a", 0, 1), cellsOf(pos(0, 1)))
        assertTrue(result.accepted)
        assertEquals(3, result.board.width)
        assertEquals(4, result.board.height)
        assertEquals(setOf(pos(2, 2)), result.board.obstacles)
    }

    @Test
    fun `rejects footprints crossing every board edge`() {
        val edges = listOf(
            cellsOf(pos(-1, 0)), // above
            cellsOf(pos(4, 0)), // below
            cellsOf(pos(0, -1)), // left
            cellsOf(pos(0, 3)), // right
            cellsOf(pos(3, 2), pos(3, 3)), // multi-cell, one cell past the edge
        )
        for (footprint in edges) {
            val engine = GridOccupancyEngine(initial)
            val result = engine.place(chip("a", footprint), footprint)
            assertFalse("expected rejection for $footprint", result.accepted)
            assertEquals("OUT_OF_BOUNDS", result.rejectionCode)
            assertEquals(initial, result.board)
        }
    }

    @Test
    fun `rejects footprints overlapping obstacles`() {
        val engine = GridOccupancyEngine(initial)
        val footprint = cellsOf(pos(1, 1), pos(2, 2))
        val result = engine.place(chip("a", footprint), footprint)
        assertFalse(result.accepted)
        assertEquals("OBSTACLE", result.rejectionCode)
        assertEquals(initial, result.board)
    }

    @Test
    fun `rejects footprints overlapping other items wholly or partially`() {
        val wholly = cellsOf(pos(0, 0))
        val partial = cellsOf(pos(1, 1), pos(0, 0))
        for (footprint in listOf(wholly, partial)) {
            val engine = GridOccupancyEngine(initial)
            val result = engine.place(chip("a", footprint), footprint)
            assertFalse("expected rejection for $footprint", result.accepted)
            assertEquals("CELL_OCCUPIED", result.rejectionCode)
            assertEquals(initial, result.board)
        }
    }

    @Test
    fun `rejects duplicate ids even on free cells`() {
        val engine = GridOccupancyEngine(initial)
        val result = engine.place(chip("anchor", 2, 0), cellsOf(pos(2, 0)))
        assertFalse(result.accepted)
        assertEquals("DUPLICATE_ID", result.rejectionCode)
        assertEquals(initial, result.board)
    }

    @Test
    fun `duplicate id check takes precedence over footprint validity`() {
        val engine = GridOccupancyEngine(initial)
        val footprint = cellsOf(pos(-1, -1))
        val result = engine.place(chip("anchor", footprint), footprint)
        assertFalse(result.accepted)
        assertEquals("DUPLICATE_ID", result.rejectionCode)
        assertEquals(initial, result.board)
    }

    @Test
    fun `rejects empty footprints`() {
        val engine = GridOccupancyEngine(initial)
        val result = engine.place(chip("a", cellsOf(pos(1, 1))), emptySet())
        assertFalse(result.accepted)
        assertEquals("EMPTY_FOOTPRINT", result.rejectionCode)
        assertEquals(initial, result.board)
    }

    @Test
    fun `bounds take precedence over obstacles and occupied cells`() {
        val boundsBeforeObstacle = cellsOf(pos(2, 2), pos(9, 9))
        val engine = GridOccupancyEngine(initial)
        val result = engine.place(chip("a", boundsBeforeObstacle), boundsBeforeObstacle)
        assertFalse(result.accepted)
        assertEquals("OUT_OF_BOUNDS", result.rejectionCode)

        val obstacleBeforeOccupied = cellsOf(pos(0, 0), pos(2, 2))
        val next = GridOccupancyEngine(initial)
        val rejected = next.place(chip("a", obstacleBeforeOccupied), obstacleBeforeOccupied)
        assertFalse(rejected.accepted)
        assertEquals("OBSTACLE", rejected.rejectionCode)
    }

    @Test
    fun `canPlace agrees with place across the rejection matrix`() {
        val cases = listOf(
            cellsOf(pos(1, 1)), // free
            cellsOf(pos(0, 0)), // other item
            cellsOf(pos(2, 2)), // obstacle
            cellsOf(pos(-1, 0)), // out of bounds
            emptySet(), // empty
        )
        for (footprint in cases) {
            val engine = GridOccupancyEngine(initial)
            val candidate = if (footprint.isEmpty()) chip("a", 1, 1) else chip("a", footprint)
            val can = engine.canPlace(candidate, footprint)
            val placed = engine.place(candidate, footprint)
            assertEquals("canPlace/place disagree for $footprint", placed.accepted, can)
        }
        // Duplicate id is invisible to footprint validation but still blocks placement.
        val duplicate = chip("anchor", 1, 1)
        val duplicateEngine = GridOccupancyEngine(initial)
        assertFalse(duplicateEngine.canPlace(duplicate, cellsOf(pos(1, 1))))
        assertFalse(duplicateEngine.place(duplicate, cellsOf(pos(1, 1))).accepted)
    }

    @Test
    fun `rejected placements leave the engine fully usable with no ghost occupancy`() {
        val engine = GridOccupancyEngine(initial)
        val blocked = cellsOf(pos(0, 0))
        engine.place(chip("a", blocked), blocked)
        val offBoard = cellsOf(pos(3, 3))
        engine.place(chip("a", offBoard), offBoard)
        assertEquals(initial, engine.board)

        val result = engine.place(chip("a", 1, 1), cellsOf(pos(1, 1)))
        assertTrue(result.accepted)
        assertTrue(engine.isFree(pos(2, 0)))
        assertNull(engine.ownerAt(pos(2, 2)))
        assertEquals(setOf(GridPosition(0, 0), GridPosition(1, 1)), engine.itemCells())
    }
}
