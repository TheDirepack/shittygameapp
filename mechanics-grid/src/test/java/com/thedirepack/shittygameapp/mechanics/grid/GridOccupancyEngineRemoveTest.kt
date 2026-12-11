package com.thedirepack.shittygameapp.mechanics.grid

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Removal by stable item ID: cells are freed, other items are untouched, unknown ids are rejected. */
class GridOccupancyEngineRemoveTest {

    private fun populatedEngine(): GridOccupancyEngine<Chip> {
        val board = boardOf(
            3, 3,
            chip("first", 0, 0),
            chip("second", cellsOf(pos(1, 1), pos(1, 2))),
            chip("third", 2, 0),
        )
        return GridOccupancyEngine(board)
    }

    @Test
    fun `removes an existing item and frees its cells`() {
        val engine = populatedEngine()
        val result = engine.remove("second")
        assertTrue(result.accepted)
        assertNull(result.rejectionCode)
        assertEquals(setOf("first", "third"), result.board.items.map { it.id }.toSet())
        assertTrue(engine.isFree(pos(1, 1)))
        assertTrue(engine.isFree(pos(1, 2)))
        assertEquals(setOf(pos(0, 0), pos(2, 0)), engine.itemCells())
    }

    @Test
    fun `freed cells accept a new placement immediately`() {
        val engine = populatedEngine()
        engine.remove("second")
        val footprint = cellsOf(pos(1, 1), pos(1, 2))
        val result = engine.place(chip("replacement", footprint, label = "fresh"), footprint)
        assertTrue(result.accepted)
        assertEquals(Chip("fresh"), engine.item("replacement")!!.value)
    }

    @Test
    fun `removing the only item empties the board`() {
        val engine = GridOccupancyEngine(boardOf(2, 2, chip("only", 0, 0)))
        val result = engine.remove("only")
        assertTrue(result.accepted)
        assertTrue(result.board.items.isEmpty())
        assertTrue(engine.itemCells().isEmpty())
    }

    @Test
    fun `removal keeps the remaining items' values and order`() {
        val engine = populatedEngine()
        val result = engine.remove("second")
        assertTrue(result.accepted)
        assertEquals(listOf("first", "third"), result.board.items.map { it.id })
        assertEquals(Chip("first"), result.board.items[0].value)
        assertEquals(Chip("third"), result.board.items[1].value)
    }

    @Test
    fun `rejects unknown ids without touching the board`() {
        val engine = populatedEngine()
        val snapshot = engine.board
        val result = engine.remove("ghost")
        assertFalse(result.accepted)
        assertEquals("UNKNOWN_ITEM", result.rejectionCode)
        assertEquals(snapshot, result.board)
        assertEquals(snapshot, engine.board)
    }

    @Test
    fun `a failed removal leaves occupancy queries unchanged`() {
        val engine = populatedEngine()
        engine.remove("missing")
        assertFalse(engine.isFree(pos(1, 1)))
        assertEquals("second", engine.ownerAt(pos(1, 1)))
        assertEquals("second", engine.itemAt(pos(1, 2))!!.id)
    }

    @Test
    fun `a removed id can be placed again`() {
        val engine = populatedEngine()
        assertTrue(engine.remove("first").accepted)
        val result = engine.place(chip("first", 0, 2, label = "reborn"), cellsOf(pos(0, 2)))
        assertTrue(result.accepted)
        assertEquals(Chip("reborn"), engine.item("first")!!.value)
        assertEquals(listOf("second", "third", "first"), engine.board.items.map { it.id })
    }
}
