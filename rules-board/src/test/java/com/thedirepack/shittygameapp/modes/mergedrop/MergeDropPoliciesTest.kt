package com.thedirepack.shittygameapp.modes.mergedrop

import com.thedirepack.shittygameapp.mechanics.grid.GridBoard
import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.mechanics.drop.DropDirection
import com.thedirepack.shittygameapp.mechanics.grid.GridItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MergeDropPoliciesTest {

    private val tierPolicy = MergeDropTierPolicy()

    private fun tile(id: String, row: Int, column: Int, value: Int) =
        GridItem(id, setOf(GridPosition(row, column)), value)

    // --- tier policy -------------------------------------------------------

    @Test
    fun `equal sub-maximum tiles may merge`() {
        assertTrue(tierPolicy.canMerge(2, 2))
        assertTrue(tierPolicy.canMerge(1024, 1024))
        assertFalse(tierPolicy.canMerge(2, 4))
        assertFalse(tierPolicy.canMerge(4, 2))
    }

    @Test
    fun `maximum tier tiles never merge`() {
        assertFalse(tierPolicy.canMerge(MergeDropTierPolicy.MAX_TILE_VALUE, MergeDropTierPolicy.MAX_TILE_VALUE))
        assertEquals(2048, tierPolicy.maxTileValue)
    }

    @Test
    fun `merged value doubles the tier`() {
        assertEquals(4, tierPolicy.mergedValue(2))
        assertEquals(2048, tierPolicy.mergedValue(1024))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `merging at the maximum tier is refused`() {
        tierPolicy.mergedValue(2048)
    }

    // --- random stream -----------------------------------------------------

    @Test
    fun `random stream is a pure deterministic transition`() {
        val (nextOne, drawOne) = MergeDropRandom.next(7L)
        val (nextTwo, drawTwo) = MergeDropRandom.next(7L)
        assertEquals(nextOne, nextTwo)
        assertEquals(drawOne, drawTwo)
        assertTrue("state must advance", nextOne != 7L)
        val (_, drawThree) = MergeDropRandom.next(nextOne)
        assertTrue("consecutive draws must differ", drawOne != drawThree)
    }

    // --- spawn policy ------------------------------------------------------

    @Test
    fun `empty positions are row-major and exclude occupied cells`() {
        val board = mergeDropBoard(
            listOf(
                2, 0, 0, 0,
                0, 0, 4, 0,
                0, 0, 0, 0,
                0, 0, 0, 0,
            ),
        )
        val empties = MergeDropSpawnPolicy.emptyPositions(board)
        assertEquals(14, empties.size)
        assertEquals(GridPosition(0, 1), empties[0])
        assertEquals(GridPosition(3, 3), empties.last())
        assertFalse(GridPosition(0, 0) in empties)
        assertFalse(GridPosition(1, 2) in empties)
    }

    @Test
    fun `spawn places exactly one fresh tile into an empty cell`() {
        val board = mergeDropBoard(
            listOf(
                2, 0, 0, 0,
                0, 0, 0, 0,
                0, 0, 0, 0,
                0, 0, 0, 0,
            ),
        )
        val spawned = MergeDropSpawnPolicy.spawn(board, TEST_RNG, nextItemId = 2)!!
        assertTrue("spawn value must be 2 or 4", spawned.item.value == 2 || spawned.item.value == 4)
        assertEquals("t2", spawned.item.id)
        val occupied = board.items.flatMap { it.cells }.toSet()
        assertTrue("spawn must take an empty cell", spawned.item.cells.single() !in occupied)
        assertEquals(2, spawned.board.items.size)
        assertTrue("rng must advance", spawned.rng != TEST_RNG)
        assertEquals(3L, spawned.nextItemId)
    }

    @Test
    fun `spawn is deterministic for the same inputs`() {
        val board = mergeDropBoard(
            listOf(
                2, 0, 0, 0,
                0, 0, 4, 0,
                0, 0, 0, 0,
                0, 0, 0, 0,
            ),
        )
        val first = MergeDropSpawnPolicy.spawn(board, TEST_RNG, 3)
        val second = MergeDropSpawnPolicy.spawn(board, TEST_RNG, 3)
        assertEquals(first, second)
    }

    @Test
    fun `spawn on a full board returns null`() {
        val board = mergeDropBoard(
            listOf(
                2, 4, 2, 4,
                4, 2, 4, 2,
                2, 4, 2, 4,
                4, 2, 4, 2,
            ),
        )
        assertNull(MergeDropSpawnPolicy.spawn(board, TEST_RNG, 17))
    }

    @Test
    fun `spawn draws cover both values and many cells`() {
        var board = GridBoard<Int>(4, 4)
        var rng = 1L
        var nextItemId = 1L
        val values = mutableSetOf<Int>()
        val cells = mutableSetOf<GridPosition>()
        repeat(200) {
            if (board.items.size == 16) board = GridBoard(4, 4)
            val spawned = MergeDropSpawnPolicy.spawn(board, rng, nextItemId)!!
            board = spawned.board
            rng = spawned.rng
            nextItemId = spawned.nextItemId
            values += spawned.item.value
            cells += spawned.item.cells.single()
        }
        assertEquals(setOf(2, 4), values)
        assertTrue("spawns should scatter across cells: ${cells.size}", cells.size >= 8)
    }

    // --- pairing policy ----------------------------------------------------

    @Test
    fun `pairing proposes disjoint front-cell merges in movement order`() {
        val board = mergeDropBoard(
            listOf(
                2, 2, 2, 2,
                0, 0, 0, 0,
                0, 0, 0, 0,
                0, 0, 0, 0,
            ),
        )
        val candidates = MergeDropPairingPolicy(DropDirection.LEFT, tierPolicy, firstNewItemId = 5).propose(board)
        assertEquals(2, candidates.size)
        assertEquals(listOf("t5", "t6"), candidates.map { it.output.id })
        assertEquals(listOf(4, 4), candidates.map { it.output.value })
        assertEquals(setOf(GridPosition(0, 0)), candidates[0].output.cells)
        assertEquals(setOf(GridPosition(0, 2)), candidates[1].output.cells)
        val inputIds = candidates.flatMap { it.inputs }.map { it.id }
        assertEquals(inputIds.size, inputIds.distinct().size)
        assertEquals(listOf("t1", "t2"), candidates[0].inputs.map { it.id })
        assertEquals(listOf("t3", "t4"), candidates[1].inputs.map { it.id })
    }

    @Test
    fun `pairing refuses maximum-tier pairs and keeps sub-maximum ones`() {
        val board = mergeDropBoard(
            listOf(
                2048, 2048, 4, 4,
                0, 0, 0, 0,
                0, 0, 0, 0,
                0, 0, 0, 0,
            ),
        )
        val candidates = MergeDropPairingPolicy(DropDirection.LEFT, tierPolicy, firstNewItemId = 5).propose(board)
        assertEquals(1, candidates.size)
        assertEquals(8, candidates[0].output.value)
        assertEquals(listOf("t3", "t4"), candidates[0].inputs.map { it.id })
    }

    @Test
    fun `pairing scans vertical columns for upward slides`() {
        val board = mergeDropBoard(
            listOf(
                2, 0, 0, 0,
                2, 0, 0, 0,
                0, 0, 0, 0,
                0, 0, 0, 0,
            ),
        )
        val candidates = MergeDropPairingPolicy(DropDirection.UP, tierPolicy, firstNewItemId = 3).propose(board)
        assertEquals(1, candidates.size)
        assertEquals(setOf(GridPosition(0, 0)), candidates[0].output.cells)
        assertEquals(4, candidates[0].output.value)
    }

    @Test
    fun `pairing scans from the far side for rightward and downward slides`() {
        val rightBoard = mergeDropBoard(
            listOf(
                2, 2, 0, 0,
                0, 0, 0, 0,
                0, 0, 0, 0,
                0, 0, 0, 0,
            ),
        )
        val rightCandidates = MergeDropPairingPolicy(DropDirection.RIGHT, tierPolicy, firstNewItemId = 3).propose(rightBoard)
        assertEquals(1, rightCandidates.size)
        assertEquals(setOf(GridPosition(0, 1)), rightCandidates[0].output.cells)
        val downBoard = mergeDropBoard(
            listOf(
                2, 0, 0, 0,
                2, 0, 0, 0,
                0, 0, 0, 0,
                0, 0, 0, 0,
            ),
        )
        val downCandidates = MergeDropPairingPolicy(DropDirection.DOWN, tierPolicy, firstNewItemId = 3).propose(downBoard)
        assertEquals(1, downCandidates.size)
        assertEquals(setOf(GridPosition(1, 0)), downCandidates[0].output.cells)
    }

    @Test
    fun `pairing closes gaps before matching tiles in movement order`() {
        val board = mergeDropBoard(
            listOf(
                2, 0, 0, 2,
                0, 0, 0, 0,
                0, 0, 0, 0,
                0, 0, 0, 0,
            ),
        )
        val candidates = MergeDropPairingPolicy(DropDirection.RIGHT, tierPolicy, firstNewItemId = 3).propose(board)
        assertEquals(1, candidates.size)
        assertEquals(setOf(GridPosition(0, 3)), candidates.single().output.cells)
    }

    @Test
    fun `pairing consumes merged tiles so overlapping pairs never form`() {
        val board = mergeDropBoard(
            listOf(
                2, 2, 2, 0,
                0, 0, 0, 0,
                0, 0, 0, 0,
                0, 0, 0, 0,
            ),
        )
        val candidates = MergeDropPairingPolicy(DropDirection.LEFT, tierPolicy, firstNewItemId = 4).propose(board)
        assertEquals(1, candidates.size)
        assertEquals(listOf("t1", "t2"), candidates[0].inputs.map { it.id })
    }

    // --- scoring -----------------------------------------------------------

    @Test
    fun `scoring sums merged output tiers`() {
        assertEquals(12L, MergeDropScoring.scoreGained(listOf(tile("a", 0, 0, 4), tile("b", 0, 1, 8))))
        assertEquals(0L, MergeDropScoring.scoreGained(emptyList()))
    }

    // --- state validation --------------------------------------------------

    @Test(expected = IllegalArgumentException::class)
    fun `state rejects boards that are not 4x4`() {
        MergeDropState(GridBoard<Int>(3, 3), score = 0, rng = 1L)
    }
}
