package com.thedirepack.shittygameapp.mechanics.drop

import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.mechanics.grid.GridBoard
import com.thedirepack.shittygameapp.mechanics.grid.GridItem
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Adversarial property sweep over the canonical drop mechanic.
 *
 * For every seeded board, all four directions and both consumer policies the
 * sweep checks the documented invariants directly against a hand-rolled
 * step-by-step replay: one cell per logical step in stable front-to-back
 * order, whole-footprint atomicity, fixpoint settling, budget exhaustion, and
 * exact preservation of ids, values, footprint sizes and item count.
 */
class GridDropMechanicInvariantsTest {

    /** Identity-comparable payload so value preservation can use assertSame. */
    private class Token(val tag: String, val loose: Boolean = true)

    private val mechanic = GridDropMechanic()

    /** Consumer A: every body is loose cargo. */
    private val allLoose = DropPolicy<Token> { true }

    /** Consumer B: only loose bodies move; bolted-down bodies pin the stack. */
    private val anchoredOnly = DropPolicy<Token> { it.value.loose }

    private fun item(id: String, vararg cells: GridPosition): GridItem<Token> =
        GridItem(id, cells.toSet(), Token(id))

    private fun pinned(id: String, vararg cells: GridPosition): GridItem<Token> =
        GridItem(id, cells.toSet(), Token(id, loose = false))

    private fun board(width: Int, height: Int, vararg items: GridItem<Token>, obstacles: Set<GridPosition> = emptySet()): GridBoard<Token> =
        GridBoard(width, height, items.toList(), obstacles)

    private fun cellsOf(board: GridBoard<Token>, id: String): Set<GridPosition> =
        board.items.first { it.id == id }.cells

    private fun shifted(cells: Set<GridPosition>, direction: DropDirection): Set<GridPosition> =
        cells.mapTo(HashSet(cells.size)) { GridPosition(it.row + direction.rowDelta, it.column + direction.columnDelta) }

    private fun leading(cells: Set<GridPosition>, direction: DropDirection): Int = when (direction) {
        DropDirection.DOWN -> cells.maxOf { it.row }
        DropDirection.UP -> cells.minOf { it.row }
        DropDirection.LEFT -> cells.minOf { it.column }
        DropDirection.RIGHT -> cells.maxOf { it.column }
    }

    private fun assertStructural(board: GridBoard<Token>, width: Int, height: Int, obstacles: Set<GridPosition>) {
        assertEquals(width, board.width)
        assertEquals(height, board.height)
        assertEquals(obstacles, board.obstacles)
        val positions = board.items.flatMap { it.cells }
        assertEquals("overlapping cells", positions.size, positions.distinct().size)
        assertTrue("out of bounds", positions.all { it.row in 0 until height && it.column in 0 until width })
        assertTrue("on an obstacle", positions.none { it in obstacles })
        assertEquals("duplicate id", board.items.size, board.items.map { it.id }.distinct().size)
    }

    @Test
    fun `empty board and fully blocked board settle with no changes`() {
        val empty = board(4, 4)
        for (direction in DropDirection.entries) {
            val result = mechanic.settle(empty, direction, allLoose)
            assertTrue(result.settled)
            assertTrue(result.changes.isEmpty())
            assertEquals(empty, result.board)
        }

        // Four dominoes tile the board exactly: nothing can move in any direction.
        val full = board(
            4, 4,
            item("h0", posOf(0, 0), posOf(0, 1)),
            item("h1", posOf(0, 2), posOf(0, 3)),
            item("h2", posOf(1, 0), posOf(1, 1)),
            item("h3", posOf(1, 2), posOf(1, 3)),
            item("h4", posOf(2, 0), posOf(2, 1)),
            item("h5", posOf(2, 2), posOf(2, 3)),
            item("h6", posOf(3, 0), posOf(3, 1)),
            item("h7", posOf(3, 2), posOf(3, 3)),
        )
        for (direction in DropDirection.entries) {
            val result = mechanic.settle(full, direction, allLoose)
            assertTrue("full board must be settled for $direction", result.settled)
            assertTrue(result.changes.isEmpty())
            assertEquals(full, result.board)
        }
    }

    private fun posOf(row: Int, column: Int) = GridPosition(row, column)

    @Test
    fun `seeded sweep settles to the same fixpoint as one-cell-per-step replay`() {
        for (seed in 1L..30L) {
            val random = Random(seed)
            val width = 3 + random.nextInt(3)
            val height = 3 + random.nextInt(3)
            val obstacles = buildSet { repeat(random.nextInt(3)) { add(GridPosition(random.nextInt(height), random.nextInt(width))) } }
            val items = mutableListOf<GridItem<Token>>()
            var index = 0
            repeat(2 + random.nextInt(4)) {
                val row = random.nextInt(height)
                val column = random.nextInt(width)
                val first = GridPosition(row, column)
                val second = GridPosition(row, column + 1)
                fun used(cell: GridPosition) = cell in obstacles || items.any { cell in it.cells }
                if (used(first)) return@repeat
                val wantsDomino = random.nextInt(3) == 0 && column + 1 < width && !used(second)
                if (wantsDomino) {
                    items += item("i$index", first, second)
                } else if (random.nextInt(4) == 0) {
                    items += pinned("i$index", first)
                } else {
                    items += item("i$index", first)
                }
                index++
            }
            if (items.isEmpty()) continue
            val start = board(width, height, *items.toTypedArray(), obstacles = obstacles)
            val tokens = start.items.associate { it.id to it.value }
            val footprints = start.items.associate { it.id to it.cells.size }

            for (direction in DropDirection.entries) {
                for (policy in listOf(allLoose, anchoredOnly)) {
                    val budget = 2 * (width + height) + 4
                    val settled = mechanic.settle(start, direction, policy, maxSteps = budget)

                    // Independent one-cell-per-step replay.
                    var current = start
                    val replayed = mutableListOf<DropChange>()
                    var replaySteps = 0
                    var expectFrozen = false
                    while (true) {
                        val outcome = mechanic.step(current, direction, policy)
                        if (expectFrozen) {
                            assertTrue("a settled step must be followed by a frozen step seed=$seed $direction", outcome.changes.isEmpty())
                            break
                        }
                        if (outcome.changes.isEmpty()) break
                        // Front-to-back order: the leading coordinate of each change is monotone.
                        val leads = outcome.changes.map { leading(it.toCells, direction) }
                        val monotone = when (direction) {
                            DropDirection.DOWN, DropDirection.RIGHT -> leads.zipWithNext().all { (a, b) -> a >= b }
                            DropDirection.UP, DropDirection.LEFT -> leads.zipWithNext().all { (a, b) -> a <= b }
                        }
                        assertTrue("changes not in front-to-back order for $direction seed=$seed", monotone)
                        for (change in outcome.changes) {
                            assertEquals("change is not a one-cell shift", shifted(change.fromCells, direction), change.toCells)
                        }
                        replayed += outcome.changes
                        current = outcome.board
                        replaySteps++
                        if (outcome.settled) expectFrozen = true
                        if (replaySteps > budget + 8) throw AssertionError("drop did not terminate within the bound seed=$seed")
                    }

                    assertEquals("settle board must equal replay board seed=$seed $direction", current, settled.board)
                    assertEquals("settle changes must equal replay changes seed=$seed $direction", replayed, settled.changes)
                    assertTrue("settle must report settled with a generous budget seed=$seed $direction", settled.settled)

                    // The settled board is a fixpoint, and the settled flag is exact.
                    val again = mechanic.settle(settled.board, direction, policy)
                    assertTrue(again.settled)
                    assertTrue(again.changes.isEmpty())
                    assertEquals(settled.board, again.board)

                    // Budget boundary: the exact productive count finishes; one less does not.
                    val exact = mechanic.settle(start, direction, policy, maxSteps = replaySteps)
                    assertEquals("exact budget board", settled.board, exact.board)
                    assertTrue("exact budget must settle", exact.settled)
                    if (replaySteps > 0) {
                        val short = mechanic.settle(start, direction, policy, maxSteps = replaySteps - 1)
                        assertFalse("one step short must stay unsettled seed=$seed $direction", short.settled)
                        assertEquals("one step short board", replayed.take(short.changes.size), short.changes)
                        val step = mechanic.step(short.board, direction, policy)
                        assertTrue("a body must still be able to advance seed=$seed $direction", step.changes.isNotEmpty())
                    }

                    // Ids, values, footprint sizes and count survive; bodies only ever move.
                    assertStructural(settled.board, width, height, obstacles)
                    assertEquals(start.items.map { it.id }, settled.board.items.map { it.id })
                    for (item in settled.board.items) {
                        assertSame("value identity lost for ${item.id}", tokens[item.id], item.value)
                        assertEquals("footprint size changed for ${item.id}", footprints.getValue(item.id), item.cells.size)
                    }
                }
            }
        }
    }

    @Test
    fun `anchored consumer never moves bolted bodies while loose bodies rest on them`() {
        val start = board(
            2, 5,
            item("crate1", posOf(0, 0)),
            item("crate2", posOf(1, 0)),
            pinned("bolt", posOf(2, 0)),
        )
        val settled = mechanic.settle(start, DropDirection.DOWN, anchoredOnly)
        assertTrue(settled.settled)
        assertEquals(setOf(posOf(2, 0)), cellsOf(settled.board, "bolt"))
        assertEquals(setOf(posOf(1, 0)), cellsOf(settled.board, "crate2"))
        assertEquals(setOf(posOf(0, 0)), cellsOf(settled.board, "crate1"))
        assertEquals(3, settled.board.items.size)

        // The bolted body also pins bodies stacked on top of it from the side.
        val sideways = mechanic.settle(
            board(4, 3, item("crate", posOf(2, 0)), pinned("bolt", posOf(2, 1))),
            DropDirection.DOWN,
            anchoredOnly,
        )
        assertTrue(sideways.settled)
        assertEquals(setOf(posOf(2, 0)), cellsOf(sideways.board, "crate"))
        assertEquals(setOf(posOf(2, 1)), cellsOf(sideways.board, "bolt"))
    }

    @Test
    fun `step never mutates the input board and returns the input instance only when frozen`() {
        val start = board(4, 4, item("a", posOf(0, 0)), item("b", posOf(0, 2)))
        val snapshot = start.copy()
        for (direction in DropDirection.entries) {
            val outcome = mechanic.step(start, direction, allLoose)
            assertEquals("input board mutated by $direction", snapshot, start)
            if (outcome.changes.isEmpty()) {
                assertTrue("a frozen step may return the input board itself", outcome.board === start)
            } else {
                assertFalse("a moving step must return a fresh board", outcome.board === start)
            }
        }
    }
}