package com.thedirepack.shittygameapp.mechanics.merge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Proves the shared mechanic serves two distinct consumer policies without
 * either policy changing its rules: a 2048-style pair policy and a physics
 * style contact-union policy, both driving the same [GridMergeMechanic].
 */
class GridMergeConsumerPoliciesTest {

    private val mechanic = GridMergeMechanic()

    // ---- AdjacentPairMergePolicy: single-cell tiles, equal values, right/down ----

    @Test
    fun `adjacent policy merges equal right neighbours into the front cell`() {
        val board = boardOf(
            3, 1,
            tile("a", 0, 0, value = 2),
            tile("b", 0, 1, value = 2),
            tile("c", 0, 2, value = 4),
        )
        val result = mechanic.resolve(board, AdjacentPairMergePolicy())
        val output = itemOf(result, "merge-a-b")
        assertEquals(4, output.value)
        assertEquals(setOf(pos(0, 0)), output.cells)
        assertEquals(listOf("c", "merge-a-b"), idsOf(result))
        assertEquals(listOf(MergeChange(listOf("a", "b"), output)), result.changes)
    }

    @Test
    fun `adjacent policy pairs a full row without reusing a tile`() {
        val board = boardOf(
            4, 1,
            tile("a", 0, 0, value = 2),
            tile("b", 0, 1, value = 2),
            tile("c", 0, 2, value = 2),
            tile("d", 0, 3, value = 2),
        )
        val result = mechanic.resolve(board, AdjacentPairMergePolicy())
        assertEquals(listOf("merge-a-b", "merge-c-d"), idsOf(result))
        assertEquals(4, itemOf(result, "merge-a-b").value)
        assertEquals(4, itemOf(result, "merge-c-d").value)
        assertEquals(2, result.changes.size)
    }

    @Test
    fun `adjacent policy leaves unequal neighbours alone`() {
        val board = boardOf(
            3, 1,
            tile("a", 0, 0, value = 2),
            tile("b", 0, 1, value = 4),
            tile("c", 0, 2, value = 2),
        )
        val result = mechanic.resolve(board, AdjacentPairMergePolicy())
        assertTrue(result.changes.isEmpty())
        assertEquals(board, result.board)
    }

    @Test
    fun `adjacent policy merges downward and the mechanic serves repeated steps`() {
        val first = boardOf(1, 2, tile("a", 0, 0, value = 2), tile("b", 1, 0, value = 2))
        val merged = mechanic.resolve(first, AdjacentPairMergePolicy())
        assertEquals(listOf("merge-a-b"), idsOf(merged))
        assertEquals(4, itemOf(merged, "merge-a-b").value)

        val second = boardOf(1, 2, tile("p", 0, 0, value = 4), tile("q", 1, 0, value = 4))
        val chained = mechanic.resolve(second, AdjacentPairMergePolicy())
        assertEquals(listOf("merge-p-q"), idsOf(chained))
        assertEquals(8, itemOf(chained, "merge-p-q").value)
    }

    // ---- ContactUnionMergePolicy: touching equal bodies fuse into the union ----

    @Test
    fun `contact policy fuses touching equal bodies into the union footprint`() {
        val a = body("a", pos(0, 0), pos(0, 1), value = 2)
        val b = body("b", pos(0, 2), pos(1, 2), value = 2)
        val board = boardOf(3, 2, a, b)
        val result = mechanic.resolve(board, ContactUnionMergePolicy())
        assertEquals(listOf("union-a-b"), idsOf(result))
        val output = itemOf(result, "union-a-b")
        assertEquals(setOf(pos(0, 0), pos(0, 1), pos(0, 2), pos(1, 2)), output.cells)
        assertEquals(4, output.value)
        assertEquals(listOf(MergeChange(listOf("a", "b"), output)), result.changes)
    }

    @Test
    fun `contact policy resolves disjoint components in board order`() {
        val board = boardOf(
            2, 3,
            tile("a", 0, 0, value = 1),
            tile("b", 0, 1, value = 1),
            tile("c", 2, 0, value = 3),
            tile("d", 2, 1, value = 3),
        )
        val result = mechanic.resolve(board, ContactUnionMergePolicy())
        assertEquals(listOf("union-a-b", "union-c-d"), idsOf(result))
        assertEquals(2, result.changes.size)
        assertEquals(2, itemOf(result, "union-a-b").value)
        assertEquals(6, itemOf(result, "union-c-d").value)
    }

    @Test
    fun `contact policy ignores bodies that do not touch or differ in value`() {
        val board = boardOf(
            3, 3,
            tile("a", 0, 0, value = 1),
            tile("b", 0, 2, value = 1),
            tile("c", 2, 0, value = 2),
        )
        val result = mechanic.resolve(board, ContactUnionMergePolicy())
        assertTrue(result.changes.isEmpty())
        assertEquals(board, result.board)
    }

    @Test
    fun `contact policy merges a whole touching component in one candidate`() {
        val board = boardOf(
            2, 2,
            tile("a", 0, 0, value = 2),
            tile("b", 0, 1, value = 2),
            tile("c", 1, 0, value = 2),
        )
        val result = mechanic.resolve(board, ContactUnionMergePolicy())
        assertEquals(listOf("union-a-b-c"), idsOf(result))
        val output = itemOf(result, "union-a-b-c")
        assertEquals(setOf(pos(0, 0), pos(0, 1), pos(1, 0)), output.cells)
        assertEquals(6, output.value)
        assertEquals(listOf("a", "b", "c"), result.changes.single().inputIds)
    }

    @Test
    fun `a fused union is stable under a second resolution`() {
        val first = mechanic.resolve(
            boardOf(2, 1, tile("a", 0, 0, value = 2), tile("b", 0, 1, value = 2)),
            ContactUnionMergePolicy(),
        )
        val second = mechanic.resolve(first.board, ContactUnionMergePolicy())
        assertTrue(second.changes.isEmpty())
        assertEquals(first.board, second.board)
    }

    // ---- Both policies through one mechanic instance ----

    @Test
    fun `one mechanic instance serves both consumer policies unchanged`() {
        val pairBoard = boardOf(2, 1, tile("a", 0, 0, value = 2), tile("b", 0, 1, value = 2))
        val pairOutcome = mechanic.resolve(pairBoard, AdjacentPairMergePolicy())
        val unionBoard = boardOf(2, 1, tile("c", 0, 0, value = 2), tile("d", 0, 1, value = 2))
        val unionOutcome = mechanic.resolve(unionBoard, ContactUnionMergePolicy())

        assertEquals("merge-a-b", pairOutcome.changes.single().output.id)
        assertEquals(setOf(pos(0, 0)), pairOutcome.changes.single().output.cells)
        assertEquals(4, pairOutcome.changes.single().output.value)

        assertEquals("union-c-d", unionOutcome.changes.single().output.id)
        assertEquals(setOf(pos(0, 0), pos(0, 1)), unionOutcome.changes.single().output.cells)
        assertEquals(4, unionOutcome.changes.single().output.value)
    }
}
