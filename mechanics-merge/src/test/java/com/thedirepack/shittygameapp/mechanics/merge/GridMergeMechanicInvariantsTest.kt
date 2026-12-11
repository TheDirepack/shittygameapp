package com.thedirepack.shittygameapp.mechanics.merge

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
 * Adversarial property sweep over the canonical merge mechanic.
 *
 * A seeded generator builds boards with single-cell tiles and multi-cell bodies,
 * then drives the mechanic with the two consumer policies and with a hostile
 * policy that proposes deliberately unsafe candidate lists (overlapping
 * outputs, recycled ids, missing inputs, chained consumption). Whatever the
 * policy proposes, the committed result must be a structurally valid board in
 * which every committed input is gone, every live output matches its change
 * record exactly, and no cell is ever claimed twice.
 */
class GridMergeMechanicInvariantsTest {

    private val mechanic = GridMergeMechanic()

    private fun pos(row: Int, column: Int) = GridPosition(row, column)

    private fun tile(id: String, row: Int, column: Int, value: Int): GridItem<Int> =
        GridItem(id, setOf(pos(row, column)), value)

    private fun body(id: String, vararg cells: GridPosition, value: Int): GridItem<Int> =
        GridItem(id, cells.toSet(), value)

    private fun board(vararg items: GridItem<Int>, obstacles: Set<GridPosition> = emptySet(), size: Int = 5): GridBoard<Int> =
        GridBoard(size, size, items.toList(), obstacles)

    private fun assertValidBoard(board: GridBoard<Int>, message: String) {
        val positions = board.items.flatMap { it.cells } + board.obstacles
        assertEquals("$message: duplicate occupied cell", positions.size, positions.distinct().size)
        assertTrue("$message: out of bounds", positions.all { it.row in 0 until board.height && it.column in 0 until board.width })
        assertEquals("$message: duplicate item id", board.items.size, board.items.map { it.id }.distinct().size)
        for (item in board.items) {
            assertTrue("$message: empty footprint", item.cells.isNotEmpty())
        }
    }

    /** Every invariant that must hold for any committed merge result. */
    private fun assertCommitSemantics(
        start: GridBoard<Int>,
        result: MergeResult<Int>,
        message: String,
    ) {
        assertValidBoard(result.board, message)

        val live = result.board.items.associateBy { it.id }
        val consumed = result.changes.flatMap { it.inputIds }
        assertEquals("$message: an input was consumed twice", consumed.size, consumed.distinct().size)
        for (change in result.changes) {
            assertEquals("$message: inputs must number at least two", true, change.inputIds.size >= 2)
            for (inputId in change.inputIds) {
                assertFalse("$message: a consumed input is still live: $inputId", inputId in live)
            }
            val output = live[change.output.id]
            if (output != null) {
                assertEquals("$message: live output cells differ from the change record", change.output.cells, output.cells)
                assertEquals("$message: live output value differs from the change record", change.output.value, output.value)
            }
        }
        val expectedLive = start.items.size - consumed.size + result.changes.size
        assertEquals("$message: live item count accounting", expectedLive, result.board.items.size)
    }

    @Test
    fun `empty board resolves to itself`() {
        val empty = board()
        for (policy in listOf(AdjacentPairMergePolicy(), ContactUnionMergePolicy())) {
            val result = mechanic.resolve(empty, policy)
            assertTrue(result.changes.isEmpty())
            assertEquals(empty, result.board)
        }
    }

    @Test
    fun `chained commits consume an earlier output exactly once`() {
        val start = board(
            tile("a", 0, 0, value = 2),
            tile("b", 0, 1, value = 2),
            tile("c", 0, 2, value = 2),
            tile("d", 0, 3, value = 2),
            tile("e", 0, 4, value = 2),
        )
        val first = body("m", pos(0, 0), value = 4)
        val second = body("n", pos(0, 0), value = 6)
        val third = body("o", pos(0, 0), value = 8)
        val result = mechanic.resolve(start) {
            listOf(
                MergeCandidate(listOf(start.items[0], start.items[1]), first),
                MergeCandidate(listOf(first, start.items[2]), second),
                MergeCandidate(listOf(second, start.items[3]), third),
                // same inputs again: must be rejected because they are consumed
                MergeCandidate(listOf(start.items[3], start.items[4]), body("p", pos(0, 3), value = 6)),
            )
        }
        assertEquals(listOf(MergeChange(listOf("a", "b"), first), MergeChange(listOf("m", "c"), second), MergeChange(listOf("n", "d"), third)), result.changes)
        assertEquals(listOf("e", "o"), result.board.items.map { it.id })
        assertCommitSemantics(start, result, "chained")
    }

    @Test
    fun `seeded sweep with both consumer policies keeps every commit safe`() {
        for (seed in 1L..40L) {
            val random = Random(seed)
            val size = 4 + random.nextInt(3)
            val items = mutableListOf<GridItem<Int>>()
            var index = 0
            val attempts = 4 + random.nextInt(6)
            repeat(attempts) {
                val row = random.nextInt(size)
                val column = random.nextInt(size)
                val first = pos(row, column)
                if (items.any { first in it.cells }) return@repeat
                val value = listOf(2, 2, 4)[random.nextInt(3)]
                if (random.nextInt(4) == 0 && column + 1 < size && items.none { pos(row, column + 1) in it.cells }) {
                    items += body("i$index", first, pos(row, column + 1), value = value)
                } else {
                    items += tile("i$index", row, column, value)
                }
                index++
            }
            if (items.size < 2) continue
            val start = GridBoard(size, size, items, emptySet())
            for (policy in listOf(AdjacentPairMergePolicy(), ContactUnionMergePolicy())) {
                val result = mechanic.resolve(start, policy)
                assertCommitSemantics(start, result, "seed=$seed policy=${policy.javaClass.simpleName}")
                // Determinism: the same board and policy always resolve identically.
                assertEquals(result, mechanic.resolve(start, policy))
                // A second resolution on the result stays commit-safe too.
                val second = mechanic.resolve(result.board, policy)
                assertCommitSemantics(result.board, second, "seed=$seed second pass")
            }
        }
    }

    @Test
    fun `hostile proposals never produce an invalid board or a half commit`() {
        for (seed in 1L..40L) {
            val random = Random(seed)
            val size = 4
            val items = (0 until 5).map { tile("i$it", 0, it, value = 2) }
            val start = board(*items.toTypedArray(), size = 5)
            val candidates = mutableListOf<MergeCandidate<Int>>()
            repeat(6) { attempt ->
                val a = items[random.nextInt(items.size)]
                val b = items[random.nextInt(items.size)]
                val c = items[random.nextInt(items.size)]
                if (a.id == b.id || b.id == c.id || a.id == c.id) return@repeat // MergeCandidate needs distinct inputs
                val others = items.filter { it.id != a.id && it.id != b.id && it.id != c.id }
                val outputCell = pos(random.nextInt(5), random.nextInt(5))
                val outputId = when (random.nextInt(5)) {
                    0 -> others.random(random).id // reuses some other board id (freed or live)
                    1 -> "ghost-$attempt" // fresh
                    2 -> if (candidates.isNotEmpty()) candidates.last().output.id else "fresh-$attempt" // duplicate output id
                    else -> "fresh-$attempt"
                }
                val cells = when (random.nextInt(3)) {
                    0 -> setOf(outputCell)
                    1 -> setOf(outputCell, pos(random.nextInt(5), random.nextInt(5)))
                    else -> setOf(outputCell, a.cells.first(), b.cells.first())
                }
                // MergeCandidate forbids reusing one of its own input ids as the output id,
                // so those draws are skipped; across-candidate recycling still lands.
                if (outputId != a.id && outputId != b.id && outputId != c.id) {
                    candidates += MergeCandidate(listOf(a, b, c), GridItem(outputId, cells, 2 + attempt))
                }
            }
            val result = mechanic.resolve(start) { candidates }
            assertCommitSemantics(start, result, "hostile seed=$seed")
            // Every rejected candidate left its inputs available: the live item
            // set is exactly start minus consumed inputs plus committed outputs.
            val consumed = result.changes.flatMap { it.inputIds }
            val expectedIds = start.items.map { it.id } - consumed.toSet() + result.changes.map { it.output.id }
            assertEquals("hostile seed=$seed: live id set", expectedIds, result.board.items.map { it.id })
        }
    }

    @Test
    fun `resolution order is survivors first then outputs in commit order`() {
        val start = board(
            tile("a", 0, 0, value = 2),
            tile("keep1", 0, 3, value = 9),
            tile("b", 0, 1, value = 2),
            tile("c", 1, 0, value = 3),
            tile("keep2", 2, 2, value = 9),
            tile("d", 1, 1, value = 3),
            size = 4,
        )
        val result = mechanic.resolve(start, ContactUnionMergePolicy())
        assertEquals(listOf("keep1", "keep2", "union-a-b", "union-c-d"), result.board.items.map { it.id })
        assertCommitSemantics(start, result, "ordering")
    }

    @Test
    fun `values and payload objects are carried through untouched`() {
        val a = tile("a", 0, 0, value = 2)
        val b = tile("b", 0, 1, value = 2)
        val start = board(a, b)
        val output = body("m", pos(0, 0), value = 4)
        val result = mechanic.resolve(start) { listOf(MergeCandidate(listOf(a, b), output)) }
        assertEquals(listOf("m"), result.board.items.map { it.id })
        assertEquals(4, result.board.items.single().value)
        // The mechanic stores the policy's own output object, not a rebuild of it.
        assertSame("mechanic rebuilt the output item", output, result.changes.single().output)
        assertSame("mechanic rebuilt the committed item", output, result.board.items.single())
        assertEquals(listOf("a", "b"), result.changes.single().inputIds)
    }
}