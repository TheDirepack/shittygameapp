package com.thedirepack.shittygameapp.mechanics.grid

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Two consumer policies with different rules drive the same
 * [GridOccupancyEngine] class without either consumer's rules leaking into
 * the engine, and without either consumer reimplementing occupancy logic.
 */
class GridOccupancyConsumerPoliciesTest {

    private val filler = RowFillPlacer()
    private val pusher = CratePusher()

    /** 4x4 with two obstacles: the greedy fill leaves two isolated holes. */
    private fun fillerEngine(): GridOccupancyEngine<Chip> =
        GridOccupancyEngine(boardOf(4, 4, obstacles = setOf(pos(1, 1), pos(2, 2))))

    /** Three crates fall to the floor of a 3x4 shaft. */
    private fun pusherEngine(): GridOccupancyEngine<Chip> = GridOccupancyEngine(
        boardOf(
            3, 4,
            chip("crate-a", 0, 0, label = "small"),
            chip("crate-b", cellsOf(pos(0, 1), pos(1, 1)), label = "tall"),
            chip("crate-c", 0, 2, label = "small"),
        ),
    )

    @Test
    fun `filler consumer fills every cell its shapes can reach`() {
        val engine = fillerEngine()
        val summary = filler.fill(engine)
        assertEquals(listOf("bar-0", "bar-1", "bar-2", "bar-3", "bar-4", "bar-5"), summary.placedIds)
        assertEquals(6, engine.board.items.size)
        val expectedFree = setOf(pos(3, 0), pos(3, 2))
        val obstacles = setOf(pos(1, 1), pos(2, 2))
        assertEquals(expectedFree, summary.freeCells)
        assertEquals(allCells(4, 4) - expectedFree - obstacles, engine.itemCells())
    }

    @Test
    fun `filler consumer recovers from a blind rejected placement`() {
        val engine = fillerEngine()
        val before = engine.board
        // Obstacle cell, attempted without consulting canPlace first.
        val rejected = engine.place(chip("blind", 1, 1), cellsOf(pos(1, 1)))
        assertFalse(rejected.accepted)
        assertEquals("OBSTACLE", rejected.rejectionCode)
        assertEquals(before, engine.board)

        val summary = filler.fill(engine)
        assertEquals(6, summary.placedIds.size)
        assertEquals(6, engine.board.items.size) // the blind item never landed
    }

    @Test
    fun `pusher consumer settles crates on the floor front to back`() {
        val engine = pusherEngine()
        val summary = pusher.settle(engine)
        assertEquals(
            mapOf(
                "crate-a" to cellsOf(pos(3, 0)),
                "crate-b" to cellsOf(pos(2, 1), pos(3, 1)),
                "crate-c" to cellsOf(pos(3, 2)),
            ),
            summary.settledCells,
        )
        assertEquals(3, summary.itemCount)
        // Values survived the whole fall.
        assertEquals(Chip("tall"), engine.item("crate-b")!!.value)
    }

    @Test
    fun `pusher consumer's ungated force push is rejected atomically`() {
        val engine = pusherEngine()
        val summary = pusher.settle(engine)
        val before = engine.board
        val forced = pusher.forcePushDown(engine, "crate-b") // would leave the board
        assertFalse(forced.accepted)
        assertEquals("OUT_OF_BOUNDS", forced.rejectionCode)
        assertEquals(before, engine.board)
        assertEquals(summary.settledCells, engine.board.items.associate { it.id to it.cells })
    }

    @Test
    fun `pusher consumer repacks a settled crate through remove and place`() {
        val engine = pusherEngine()
        pusher.settle(engine)
        assertTrue(pusher.repack(engine, "crate-c"))
        assertEquals(3, engine.board.items.size) // remove + place keeps the count
        assertEquals(cellsOf(pos(0, 0), pos(0, 1)), cellsOn(engine.board, "crate-c"))
        assertEquals(
            cellsOf(pos(3, 0), pos(2, 1), pos(3, 1), pos(0, 0), pos(0, 1)),
            engine.itemCells(),
        )
        assertEquals(Chip("small"), engine.item("crate-c")!!.value)
    }

    @Test
    fun `both consumers reuse one engine class with results independent of order`() {
        val fillerFirst = filler.fill(fillerEngine())
        val pusherAfterFiller = pusher.settle(pusherEngine())
        val pusherFirst = pusher.settle(pusherEngine())
        val fillerAfterPusher = filler.fill(fillerEngine())
        assertEquals(fillerFirst, fillerAfterPusher)
        assertEquals(pusherFirst, pusherAfterFiller)
    }
}
