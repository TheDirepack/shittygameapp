package com.thedirepack.shittygameapp.mechanics.merge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GridMergeMechanicCommitTest {

    private val mechanic = GridMergeMechanic()

    @Test
    fun `empty proposal returns the board unchanged and no changes`() {
        val board = boardOf(3, 1, tile("a", 0, 0), tile("b", 0, 1))
        val result = mechanic.resolve(board) { emptyList<MergeCandidate<Int>>() }
        assertTrue(result.changes.isEmpty())
        assertEquals(board, result.board)
    }

    @Test
    fun `single pair merge removes all inputs and inserts the output exactly once`() {
        val a = tile("a", 0, 0)
        val b = tile("b", 0, 1)
        val board = boardOf(3, 1, a, b)
        val output = tile("m", 0, 0, value = 4)
        val result = mechanic.resolve(board) {
            listOf(MergeCandidate(listOf(a, b), output))
        }
        assertEquals(listOf("m"), idsOf(result))
        assertEquals(4, itemOf(result, "m").value)
        assertEquals(setOf(pos(0, 0)), itemOf(result, "m").cells)
        assertEquals(listOf(MergeChange(listOf("a", "b"), output)), result.changes)
    }

    @Test
    fun `the input board is never mutated`() {
        val board = boardOf(3, 1, tile("a", 0, 0), tile("b", 0, 1))
        val snapshot = board.copy()
        mechanic.resolve(board) {
            listOf(
                MergeCandidate(
                    listOf(tile("a", 0, 0), tile("b", 0, 1)),
                    tile("m", 0, 0, value = 4),
                ),
            )
        }
        assertEquals(snapshot, board)
    }

    @Test
    fun `disjoint candidates commit in proposal order with complete change records`() {
        val a = tile("a", 0, 0, value = 2)
        val b = tile("b", 0, 1, value = 2)
        val c = tile("c", 1, 0, value = 5)
        val d = tile("d", 1, 1, value = 5)
        val board = boardOf(2, 2, a, b, c, d)
        val m1 = tile("m1", 0, 0, value = 4)
        val m2 = tile("m2", 1, 0, value = 10)
        val result = mechanic.resolve(board) {
            listOf(
                MergeCandidate(listOf(a, b), m1),
                MergeCandidate(listOf(c, d), m2),
            )
        }
        assertEquals(
            listOf(
                MergeChange(listOf("a", "b"), m1),
                MergeChange(listOf("c", "d"), m2),
            ),
            result.changes,
        )
        assertEquals(listOf("m1", "m2"), idsOf(result))
    }

    @Test
    fun `survivors keep their original order and outputs follow in commit order`() {
        val x = tile("x", 0, 0, value = 1)
        val a = tile("a", 0, 1, value = 2)
        val b = tile("b", 0, 2, value = 2)
        val y = tile("y", 0, 3, value = 3)
        val c = tile("c", 1, 0, value = 5)
        val d = tile("d", 1, 1, value = 5)
        val board = boardOf(4, 2, x, a, b, y, c, d)
        val m1 = tile("m1", 0, 1, value = 4)
        val m2 = tile("m2", 1, 0, value = 10)
        val result = mechanic.resolve(board) {
            listOf(
                MergeCandidate(listOf(a, b), m1),
                MergeCandidate(listOf(c, d), m2),
            )
        }
        assertEquals(listOf("x", "y", "m1", "m2"), idsOf(result))
    }

    @Test
    fun `later candidate may consume an earlier commit's output within the same step`() {
        val a = tile("a", 0, 0)
        val b = tile("b", 0, 1)
        val c = tile("c", 0, 2)
        val board = boardOf(3, 1, a, b, c)
        val first = tile("m", 0, 0, value = 4)
        val second = tile("n", 0, 0, value = 7)
        val result = mechanic.resolve(board) {
            listOf(
                MergeCandidate(listOf(a, b), first),
                MergeCandidate(listOf(first, c), second),
            )
        }
        assertEquals(listOf("n"), idsOf(result))
        assertEquals(
            listOf(
                MergeChange(listOf("a", "b"), first),
                MergeChange(listOf("m", "c"), second),
            ),
            result.changes,
        )
    }

    @Test
    fun `multi-cell bodies commit as one atomic union`() {
        val a = body("a", pos(0, 0), pos(0, 1), value = 2)
        val b = body("b", pos(0, 2), pos(1, 2), value = 2)
        val board = boardOf(3, 2, a, b)
        val union = body("m", pos(0, 0), pos(0, 1), pos(0, 2), pos(1, 2), value = 4)
        val result = mechanic.resolve(board) {
            listOf(MergeCandidate(listOf(a, b), union))
        }
        assertEquals(listOf("m"), idsOf(result))
        assertEquals(setOf(pos(0, 0), pos(0, 1), pos(0, 2), pos(1, 2)), itemOf(result, "m").cells)
        assertEquals(listOf(MergeChange(listOf("a", "b"), union)), result.changes)
    }

    @Test
    fun `output may keep some input cells and claim free cells`() {
        val a = tile("a", 0, 0)
        val b = tile("b", 0, 1)
        val board = boardOf(3, 2, a, b, tile("z", 1, 2))
        val output = body("m", pos(0, 0), pos(1, 1), value = 4)
        val result = mechanic.resolve(board) {
            listOf(MergeCandidate(listOf(a, b), output))
        }
        assertEquals(listOf("z", "m"), idsOf(result))
        assertEquals(setOf(pos(0, 0), pos(1, 1)), itemOf(result, "m").cells)
    }

    @Test
    fun `resolving an already settled board is a no-op`() {
        val board = boardOf(2, 1, tile("a", 0, 0, value = 2), tile("b", 0, 1, value = 4))
        val result = mechanic.resolve(board, AdjacentPairMergePolicy())
        assertTrue(result.changes.isEmpty())
        assertEquals(board, result.board)
    }
}
