package com.thedirepack.shittygameapp.mechanics.grid

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Movement of a stable item ID to a new footprint: the old cells are vacated
 * and the destination claimed in one atomic commit. A move may overlap its own
 * previous cells — they are vacated by the same commit — but never another
 * item's cells, obstacles, or the outside of the board.
 */
class GridOccupancyEngineMoveTest {

    private fun populatedEngine(): GridOccupancyEngine<Chip> {
        val board = boardOf(
            4, 4,
            chip("mover", cellsOf(pos(0, 0), pos(0, 1))),
            chip("bystander", 1, 0),
            obstacles = setOf(pos(3, 3)),
        )
        return GridOccupancyEngine(board)
    }

    @Test
    fun `moves an item to free cells and vacates the old ones`() {
        val engine = populatedEngine()
        val destination = cellsOf(pos(2, 1), pos(2, 2))
        val result = engine.move("mover", destination)
        assertTrue(result.accepted)
        assertNull(result.rejectionCode)
        assertEquals(destination, cellsOn(result.board, "mover"))
        assertTrue(engine.isFree(pos(0, 0)))
        assertTrue(engine.isFree(pos(0, 1)))
        assertEquals(destination, engine.itemCells().intersect(destination))
    }

    @Test
    fun `movement preserves id, value, and stable list position`() {
        val engine = populatedEngine()
        val before = engine.board.items.map { it.id }
        val result = engine.move("mover", cellsOf(pos(2, 0), pos(2, 1)))
        assertTrue(result.accepted)
        assertEquals(before, result.board.items.map { it.id })
        assertEquals(Chip("mover"), result.board.items.first { it.id == "mover" }.value)
    }

    @Test
    fun `moves may grow and shrink the footprint`() {
        val engine = populatedEngine()
        val grown = cellsOf(pos(2, 0), pos(2, 1), pos(3, 0))
        assertTrue(engine.move("mover", grown).accepted)
        assertEquals(grown, cellsOn(engine.board, "mover"))

        val shrunk = cellsOf(pos(3, 0))
        assertTrue(engine.move("mover", shrunk).accepted)
        assertEquals(shrunk, cellsOn(engine.board, "mover"))
    }

    @Test
    fun `a move may retain cells it already owns`() {
        val engine = populatedEngine()
        // Keeps (0,1), vacates (0,0), claims (1,1).
        val destination = cellsOf(pos(0, 1), pos(1, 1))
        val result = engine.move("mover", destination)
        assertTrue(result.accepted)
        assertEquals(destination, cellsOn(result.board, "mover"))
        assertEquals("mover", engine.ownerAt(pos(0, 1)))
        assertTrue(engine.isFree(pos(0, 0)))
    }

    @Test
    fun `a no-op move to the same cells is accepted`() {
        val engine = populatedEngine()
        val current = cellsOn(engine.board, "mover")
        val result = engine.move("mover", current)
        assertTrue(result.accepted)
        assertEquals(current, cellsOn(result.board, "mover"))
        assertEquals(engine.board.items, result.board.items)
    }

    @Test
    fun `rejects moves onto other items' cells even when vacating own cells`() {
        val engine = populatedEngine()
        // Vacates both own cells but lands on the bystander at (1,0).
        val destination = cellsOf(pos(1, 0), pos(1, 1))
        val snapshot = engine.board
        val result = engine.move("mover", destination)
        assertFalse(result.accepted)
        assertEquals("CELL_OCCUPIED", result.rejectionCode)
        assertEquals(snapshot, engine.board)
        assertEquals(cellsOf(pos(0, 0), pos(0, 1)), cellsOn(engine.board, "mover"))
    }

    @Test
    fun `rejects unknown ids`() {
        val engine = populatedEngine()
        val snapshot = engine.board
        val result = engine.move("ghost", cellsOf(pos(2, 2)))
        assertFalse(result.accepted)
        assertEquals("UNKNOWN_ITEM", result.rejectionCode)
        assertEquals(snapshot, engine.board)
    }

    @Test
    fun `rejects out-of-bounds destinations`() {
        val engine = populatedEngine()
        val result = engine.move("mover", cellsOf(pos(3, 0), pos(4, 0)))
        assertFalse(result.accepted)
        assertEquals("OUT_OF_BOUNDS", result.rejectionCode)
        assertEquals(cellsOf(pos(0, 0), pos(0, 1)), cellsOn(engine.board, "mover"))
    }

    @Test
    fun `rejects destinations overlapping obstacles`() {
        val engine = populatedEngine()
        val result = engine.move("mover", cellsOf(pos(3, 2), pos(3, 3)))
        assertFalse(result.accepted)
        assertEquals("OBSTACLE", result.rejectionCode)
        assertEquals(cellsOf(pos(0, 0), pos(0, 1)), cellsOn(engine.board, "mover"))
    }

    @Test
    fun `rejects empty destinations`() {
        val engine = populatedEngine()
        val result = engine.move("mover", emptySet())
        assertFalse(result.accepted)
        assertEquals("EMPTY_FOOTPRINT", result.rejectionCode)
        assertEquals(cellsOf(pos(0, 0), pos(0, 1)), cellsOn(engine.board, "mover"))
    }

    @Test
    fun `rejected moves leave the engine fully usable`() {
        val engine = populatedEngine()
        engine.move("mover", cellsOf(pos(1, 0))) // bystander's cell
        engine.move("ghost", cellsOf(pos(2, 2))) // unknown id
        val result = engine.move("mover", cellsOf(pos(2, 2), pos(2, 3)))
        assertTrue(result.accepted)
        assertEquals("bystander", engine.ownerAt(pos(1, 0)))
        assertEquals(cellsOf(pos(2, 2), pos(2, 3)), cellsOn(engine.board, "mover"))
    }

    @Test
    fun `canMove agrees with move across the matrix`() {
        val cases = listOf(
            cellsOf(pos(2, 0), pos(2, 1)), // free
            cellsOf(pos(0, 1), pos(1, 1)), // retains an own cell
            cellsOf(pos(0, 0), pos(0, 1)), // no-op
            cellsOf(pos(1, 0)), // bystander
            cellsOf(pos(3, 3)), // obstacle
            cellsOf(pos(4, 0)), // out of bounds
            emptySet(), // empty
        )
        for (destination in cases) {
            val engine = populatedEngine()
            val can = engine.canMove("mover", destination)
            val moved = engine.move("mover", destination)
            assertEquals("canMove/move disagree for $destination", moved.accepted, can)
        }
        assertFalse(populatedEngine().canMove("ghost", cellsOf(pos(2, 2))))
    }
}
