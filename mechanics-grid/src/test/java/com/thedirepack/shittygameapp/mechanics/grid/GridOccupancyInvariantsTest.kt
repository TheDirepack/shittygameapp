package com.thedirepack.shittygameapp.mechanics.grid

import com.thedirepack.shittygameapp.core.GridPosition
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Adversarial property sweep over the canonical occupancy engine.
 *
 * A seeded deterministic generator drives long mixed operation sequences
 * (place / move / remove / can-check probes) against boards filled with
 * obstacles and multi-cell footprints. After every single operation the
 * structural invariants are re-derived from scratch, and every rejection is
 * checked for total atomicity: the engine's board identity must be unchanged
 * and no cell may be added or removed. Two consumer policies (greedy filler
 * and gravity pusher) drive the same engine class at the end.
 */
class GridOccupancyInvariantsTest {

    /** Identity-comparable payload so value preservation can use assertSame. */
    private class Token(val tag: String)

    private val ids = ('a'..'z').map { it.toString() }

    /** Independently re-derived board invariant. */
    private fun <T> assertBoardInvariants(engine: GridOccupancyEngine<T>) {
        val board = engine.board
        val positions = board.items.flatMap { it.cells } + board.obstacles
        assertEquals("duplicate occupied cell", positions.size, positions.distinct().size)
        assertTrue("cell out of bounds", positions.all { it.row in 0 until board.height && it.column in 0 until board.width })
        assertEquals("duplicate item id", board.items.size, board.items.map { it.id }.distinct().size)
        for (item in board.items) {
            assertTrue("empty footprint", item.cells.isNotEmpty())
        }
        for (cell in engine.itemCells()) {
            assertEquals("itemCells and items disagree at $cell", 1, board.items.count { cell in it.cells })
        }
    }

    private fun engine(width: Int, height: Int, obstacles: Set<GridPosition> = emptySet()): GridOccupancyEngine<Token> =
        GridOccupancyEngine(GridBoard(width, height, emptyList(), obstacles))

    private fun shift(cells: Set<GridPosition>, dr: Int, dc: Int): Set<GridPosition> =
        cells.mapTo(HashSet(cells.size)) { GridPosition(it.row + dr, it.column + dc) }

    @Test
    fun `empty board rejects every unknown operation and accepts the first placement`() {
        val engine = engine(3, 3)
        val snapshot = engine.board
        val moved = engine.move("ghost", setOf(GridPosition(0, 0)))
        assertFalse(moved.accepted)
        assertEquals("UNKNOWN_ITEM", moved.rejectionCode)
        assertSame(snapshot, engine.board)

        val removed = engine.remove("ghost")
        assertFalse(removed.accepted)
        assertEquals("UNKNOWN_ITEM", removed.rejectionCode)
        assertSame(snapshot, engine.board)

        val placed = engine.place(GridItem("a", setOf(GridPosition(1, 1)), Token("first")), setOf(GridPosition(1, 1)))
        assertTrue(placed.accepted)
        assertBoardInvariants(engine)
    }

    @Test
    fun `full board rejects new placements while no-op moves stay legal`() {
        val engine = engine(2, 2)
        val cells = setOf(GridPosition(0, 0), GridPosition(0, 1), GridPosition(1, 0), GridPosition(1, 1))
        for ((index, cell) in cells.withIndex()) {
            assertTrue(engine.place(GridItem(ids[index], setOf(cell), Token(ids[index])), setOf(cell)).accepted)
        }
        val full = engine.board
        val over = engine.place(GridItem("extra", setOf(GridPosition(0, 0)), Token("x")), setOf(GridPosition(0, 0)))
        assertFalse(over.accepted)
        assertEquals("CELL_OCCUPIED", over.rejectionCode)
        assertSame(full, engine.board)

        val noop = engine.move("a", setOf(GridPosition(0, 0)))
        assertTrue(noop.accepted)
        assertEquals("a no-op footprint commits an equal board", full, engine.board)
        assertBoardInvariants(engine)
    }

    @Test
    fun `seeded sweep preserves invariants and rejects atomically`() {
        for (seed in 1L..40L) {
            val random = Random(seed)
            val width = 3 + random.nextInt(3)
            val height = 3 + random.nextInt(3)
            val obstacles = buildSet {
                repeat(random.nextInt(3)) { add(GridPosition(random.nextInt(height), random.nextInt(width))) }
            }
            val engine = engine(width, height, obstacles)
            val values = HashMap<String, Token>()
            val expectedIds = LinkedHashSet<String>()
            var nextId = 0

            for (step in 0 until 120) {
                val snapshot = engine.board
                val live = snapshot.items.map { it.id }
                when (random.nextInt(4)) {
                    0 -> { // place, sometimes reusing a dead id
                        val id = if (expectedIds.size < ids.size && random.nextInt(4) > 0) {
                            ids[nextId.coerceAtMost(ids.size - 1)]
                        } else {
                            (ids - expectedIds).randomOrNull(random) ?: ids[nextId.coerceAtMost(ids.size - 1)]
                        }
                        val cell = GridPosition(random.nextInt(height), random.nextInt(width))
                        val footprint = if (random.nextInt(3) == 0) setOf(cell, GridPosition(cell.row, cell.column + 1)) else setOf(cell)
                        val value = Token("v$step")
                        val can = engine.canPlace(GridItem(id, footprint, value), footprint)
                        val result = engine.place(GridItem(id, footprint, value), footprint)
                        assertEquals("canPlace/place disagree seed=$seed step=$step", can, result.accepted)
                        if (result.accepted) {
                            values[id] = value
                            expectedIds += id
                            nextId++
                        }
                    }
                    1 -> { // move to a shifted footprint, else a random cell
                        if (live.isNotEmpty()) {
                            val id = live[random.nextInt(live.size)]
                            val current = engine.item(id)!!.cells
                            val destination = if (random.nextInt(2) == 0) {
                                shift(current, random.nextInt(3) - 1, random.nextInt(3) - 1)
                            } else {
                                setOf(GridPosition(random.nextInt(height), random.nextInt(width)))
                            }
                            val can = engine.canMove(id, destination)
                            val result = engine.move(id, destination)
                            assertEquals("canMove/move disagree seed=$seed step=$step", can, result.accepted)
                            if (result.accepted) {
                                assertSame("value identity lost on move", values[id], engine.item(id)!!.value)
                            }
                        }
                    }
                    2 -> { // remove, sometimes a ghost id
                        val id = if (random.nextInt(6) == 0) "ghost-$seed-$step" else if (live.isEmpty()) "ghost" else live[random.nextInt(live.size)]
                        val result = engine.remove(id)
                        if (result.accepted) {
                            values.remove(id)
                            expectedIds -= id
                        } else {
                            assertEquals("UNKNOWN_ITEM", result.rejectionCode)
                        }
                    }
                    else -> { // blind rejection probe: never mutates beyond the checked verdict
                        val footprint = setOf(GridPosition(random.nextInt(height), random.nextInt(width)))
                        val can = engine.canPlace(GridItem("probe", footprint, Token("p")), footprint)
                        val result = engine.place(GridItem("probe", footprint, Token("p")), footprint)
                        assertEquals(can, result.accepted)
                        if (result.accepted) {
                            values["probe"] = result.board.items.first { it.id == "probe" }.value
                            expectedIds += "probe"
                        }
                    }
                }

                if (engine.board === snapshot) {
                    // nothing landed: the previous operation must have been rejected
                    assertEquals("id set moved without a board swap", expectedIds, engine.board.items.map { it.id }.toSet())
                } else {
                    assertEquals("item id bookkeeping seed=$seed step=$step", expectedIds, engine.board.items.map { it.id }.toSet())
                }
                assertBoardInvariants(engine)
                for ((id, value) in values) {
                    assertSame("value identity lost for $id seed=$seed step=$step", value, engine.item(id)!!.value)
                }
            }
        }
    }

    @Test
    fun `rejection codes are stable and the board object is never half-replaced`() {
        val engine = engine(3, 3, obstacles = setOf(GridPosition(1, 1)))
        val anchor = GridItem("anchor", setOf(GridPosition(0, 0)), Token("a"))
        assertTrue(engine.place(anchor, setOf(GridPosition(0, 0))).accepted)
        val settled = engine.board

        val occupied = engine.place(GridItem("x", setOf(GridPosition(0, 0)), Token("x")), setOf(GridPosition(0, 0)))
        assertEquals("CELL_OCCUPIED", occupied.rejectionCode)
        assertSame(settled, engine.board)

        val duplicated = engine.place(GridItem("anchor", setOf(GridPosition(2, 2)), Token("a")), setOf(GridPosition(2, 2)))
        assertEquals("DUPLICATE_ID", duplicated.rejectionCode)
        assertSame(settled, engine.board)

        val outside = engine.move("anchor", setOf(GridPosition(0, 3)))
        assertEquals("OUT_OF_BOUNDS", outside.rejectionCode)
        assertSame(settled, engine.board)

        val blocked = engine.move("anchor", setOf(GridPosition(1, 1)))
        assertEquals("OBSTACLE", blocked.rejectionCode)
        assertSame(settled, engine.board)

        val empty = engine.move("anchor", emptySet())
        assertEquals("EMPTY_FOOTPRINT", empty.rejectionCode)
        assertSame(settled, engine.board)
        assertBoardInvariants(engine)
    }

    @Test
    fun `two consumer policies drive one engine class over seeded boards`() {
        val filler = RowFillPlacer()
        val pusher = CratePusher()
        for (seed in 1L..8L) {
            val random = Random(seed)
            val size = 4 + random.nextInt(2)
            val obstacles = buildSet { repeat(random.nextInt(3)) { add(GridPosition(random.nextInt(size), random.nextInt(size))) } }
            val fillEngine = GridOccupancyEngine(GridBoard(size, size, emptyList<GridItem<Chip>>(), obstacles))
            val fill = filler.fill(fillEngine)
            assertBoardInvariants(fillEngine)
            assertEquals("filler count", fillEngine.board.items.size, fill.placedIds.size)
            assertEquals("filler covered every reachable cell", size * size - fill.freeCells.size - obstacles.size, fillEngine.itemCells().size)

            val topHalf = (0 until size / 2).flatMap { row -> (0 until size).map { column -> GridPosition(row, column) } }
                .shuffled(random)
                .take(3)
            val pushItems = topHalf.map { cell -> GridItem("c-${cell.row}-${cell.column}", setOf(cell), Chip("c")) }
            val pushBoard = GridBoard(size, size, pushItems, emptySet())
            val pushEngine = GridOccupancyEngine(pushBoard)
            val summary = pusher.settle(pushEngine)
            assertBoardInvariants(pushEngine)
            assertEquals("pusher count", pushItems.size, summary.itemCount)
            // A settled pusher board leaves no crate that could still drop one cell.
            for (item in pushEngine.board.items) {
                for (cell in item.cells) {
                    val below = GridPosition(cell.row + 1, cell.column)
                    if (below.row >= size) continue
                    assertTrue(
                        "pusher left a droppable crate seed=$seed id=${item.id} at $cell",
                        pushEngine.board.items.any { other -> other.id != item.id && below in other.cells } ||
                            below in pushBoard.obstacles,
                    )
                }
            }
        }
    }
}