package com.thedirepack.shittygameapp.mechanics.grid

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Query helpers: read-only state inspection, kept apart from the mutation paths. */
class GridOccupancyEngineQueryTest {

    private fun populatedEngine(): GridOccupancyEngine<Chip> {
        val board = boardOf(
            3, 3,
            chip("red", cellsOf(pos(0, 0), pos(0, 1)), label = "crimson"),
            chip("blue", 2, 2),
            obstacles = setOf(pos(1, 1)),
        )
        return GridOccupancyEngine(board)
    }

    @Test
    fun `item resolves stored items by id and null for unknown ids`() {
        val engine = populatedEngine()
        assertEquals(Chip("crimson"), engine.item("red")!!.value)
        assertEquals(cellsOf(pos(0, 0), pos(0, 1)), engine.item("red")!!.cells)
        assertNull(engine.item("ghost"))
    }

    @Test
    fun `itemAt and ownerAt resolve the occupant of a cell`() {
        val engine = populatedEngine()
        assertEquals("red", engine.itemAt(pos(0, 1))!!.id)
        assertEquals("red", engine.ownerAt(pos(0, 1)))
        assertEquals("blue", engine.ownerAt(pos(2, 2)))
        assertNull(engine.itemAt(pos(1, 0)))
        assertNull(engine.ownerAt(pos(1, 0)))
    }

    @Test
    fun `obstacle cells belong to no item`() {
        val engine = populatedEngine()
        assertNull(engine.ownerAt(pos(1, 1)))
        assertNull(engine.itemAt(pos(1, 1)))
        assertFalse(engine.isFree(pos(1, 1)))
    }

    @Test
    fun `isFree distinguishes empty, obstacle, and occupied cells`() {
        val engine = populatedEngine()
        assertTrue(engine.isFree(pos(1, 0))) // empty
        assertFalse(engine.isFree(pos(0, 0))) // occupied
        assertFalse(engine.isFree(pos(1, 1))) // obstacle
        assertFalse(engine.isFree(pos(9, 9))) // not even on the board
    }

    @Test
    fun `isInsideBoard validates whole collections`() {
        val engine = populatedEngine()
        assertTrue(engine.isInsideBoard(cellsOf(pos(0, 0), pos(2, 2))))
        assertTrue(engine.isInsideBoard(emptySet()))
        assertFalse(engine.isInsideBoard(cellsOf(pos(0, 0), pos(3, 0))))
        assertFalse(engine.isInsideBoard(cellsOf(pos(-1, 0))))
    }

    @Test
    fun `isObstacle reports the initial obstacles and nothing else`() {
        val engine = populatedEngine()
        assertTrue(engine.isObstacle(pos(1, 1)))
        assertFalse(engine.isObstacle(pos(0, 0)))
        assertFalse(engine.isObstacle(pos(1, 0)))
    }

    @Test
    fun `itemCells is the union of every item's footprint`() {
        val engine = populatedEngine()
        assertEquals(cellsOf(pos(0, 0), pos(0, 1), pos(2, 2)), engine.itemCells())
        assertTrue(engine.move("blue", cellsOf(pos(1, 0))).accepted)
        assertEquals(cellsOf(pos(0, 0), pos(0, 1), pos(1, 0)), engine.itemCells())
        assertTrue(engine.remove("red").accepted)
        assertEquals(cellsOf(pos(1, 0)), engine.itemCells())
    }

    @Test
    fun `queries never mutate the engine`() {
        val engine = populatedEngine()
        val snapshot = engine.board
        engine.item("red")
        engine.itemAt(pos(0, 0))
        engine.ownerAt(pos(1, 1))
        engine.isFree(pos(2, 0))
        engine.isInsideBoard(cellsOf(pos(0, 0)))
        engine.isObstacle(pos(1, 1))
        engine.itemCells()
        assertEquals(snapshot, engine.board)
    }

    @Test
    fun `queries track mutations immediately`() {
        val engine = populatedEngine()
        assertTrue(engine.place(chip("green", 1, 0), cellsOf(pos(1, 0))).accepted)
        assertEquals("green", engine.ownerAt(pos(1, 0)))
        assertEquals(Chip("green"), engine.itemAt(pos(1, 0))!!.value)
        assertFalse(engine.isFree(pos(1, 0)))
        assertTrue(engine.remove("green").accepted)
        assertNull(engine.ownerAt(pos(1, 0)))
        assertNull(engine.item("green"))
    }
}
