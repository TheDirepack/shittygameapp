package com.thedirepack.shittygameapp.mechanics.merge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GridMergeMechanicRejectionTest {

    private val mechanic = GridMergeMechanic()

    @Test
    fun `candidate with a missing input id is rejected outright`() {
        val a = tile("a", 0, 0)
        val b = tile("b", 0, 1)
        val board = boardOf(3, 1, a, b)
        val ghost = tile("zz", 2, 2)
        val result = mechanic.resolve(board) {
            listOf(MergeCandidate(listOf(a, ghost), tile("m", 0, 0, value = 4)))
        }
        assertTrue(result.changes.isEmpty())
        assertEquals(listOf("a", "b"), idsOf(result))
    }

    @Test
    fun `a rejected candidate leaves its inputs usable by later candidates`() {
        val a = tile("a", 0, 0)
        val b = tile("b", 0, 1)
        val board = boardOf(3, 1, a, b)
        val ghost = tile("zz", 2, 2)
        val output = tile("m", 0, 0, value = 4)
        val result = mechanic.resolve(board) {
            listOf(
                MergeCandidate(listOf(a, ghost), output),
                MergeCandidate(listOf(a, b), output),
            )
        }
        assertEquals(listOf("m"), idsOf(result))
        assertEquals(listOf(MergeChange(listOf("a", "b"), output)), result.changes)
    }

    @Test
    fun `an input consumed by an earlier commit cannot be reused in the same step`() {
        val a = tile("a", 0, 0)
        val b = tile("b", 0, 1)
        val c = tile("c", 0, 2)
        val board = boardOf(3, 1, a, b, c)
        val m = tile("m", 0, 0, value = 4)
        val m2 = tile("m2", 0, 2, value = 6)
        val result = mechanic.resolve(board) {
            listOf(
                MergeCandidate(listOf(a, b), m),
                MergeCandidate(listOf(a, c), m2),
            )
        }
        assertEquals(listOf("c", "m"), idsOf(result))
        assertEquals(listOf(MergeChange(listOf("a", "b"), m)), result.changes)
    }

    @Test
    fun `second candidate proposing a committed output's cell is rejected`() {
        val a = tile("a", 0, 0)
        val b = tile("b", 0, 1)
        val c = tile("c", 1, 0)
        val d = tile("d", 1, 1)
        val board = boardOf(2, 2, a, b, c, d)
        val m1 = tile("m1", 0, 0, value = 4)
        val m2 = tile("m2", 0, 0, value = 8)
        val result = mechanic.resolve(board) {
            listOf(
                MergeCandidate(listOf(a, b), m1),
                MergeCandidate(listOf(c, d), m2),
            )
        }
        assertEquals(listOf("c", "d", "m1"), idsOf(result))
        assertEquals(listOf(MergeChange(listOf("a", "b"), m1)), result.changes)
    }

    @Test
    fun `output overlapping an unrelated live item is rejected`() {
        val a = tile("a", 0, 0)
        val b = tile("b", 0, 1)
        val z = tile("z", 1, 1)
        val board = boardOf(2, 2, a, b, z)
        val result = mechanic.resolve(board) {
            listOf(MergeCandidate(listOf(a, b), body("m", pos(0, 0), pos(1, 1), value = 4)))
        }
        assertTrue(result.changes.isEmpty())
        assertEquals(listOf("a", "b", "z"), idsOf(result))
    }

    @Test
    fun `output overlapping another pending candidate's input is rejected`() {
        val a = tile("a", 0, 0)
        val b = tile("b", 0, 1)
        val c = tile("c", 1, 1)
        val d = tile("d", 1, 0)
        val board = boardOf(2, 2, a, b, c, d)
        val m1 = body("m1", pos(0, 0), pos(1, 1), value = 4)
        val m2 = tile("m2", 1, 1, value = 8)
        val result = mechanic.resolve(board) {
            listOf(
                MergeCandidate(listOf(a, b), m1),
                MergeCandidate(listOf(c, d), m2),
            )
        }
        assertEquals(listOf("a", "b", "m2"), idsOf(result))
        assertEquals(listOf(MergeChange(listOf("c", "d"), m2)), result.changes)
    }

    @Test
    fun `output id colliding with a live item is rejected`() {
        val a = tile("a", 0, 0)
        val b = tile("b", 0, 1)
        val z = tile("z", 1, 0)
        val board = boardOf(2, 2, a, b, z)
        val result = mechanic.resolve(board) {
            listOf(MergeCandidate(listOf(a, b), tile("z", 0, 0, value = 4)))
        }
        assertTrue(result.changes.isEmpty())
        assertEquals(listOf("a", "b", "z"), idsOf(result))
    }

    @Test
    fun `output id colliding with a committed output is rejected`() {
        val a = tile("a", 0, 0)
        val b = tile("b", 0, 1)
        val c = tile("c", 1, 0)
        val d = tile("d", 1, 1)
        val board = boardOf(2, 2, a, b, c, d)
        val m1 = tile("m1", 0, 0, value = 4)
        val recycled = tile("m1", 1, 0, value = 8)
        val result = mechanic.resolve(board) {
            listOf(
                MergeCandidate(listOf(a, b), m1),
                MergeCandidate(listOf(c, d), recycled),
            )
        }
        assertEquals(listOf("c", "d", "m1"), idsOf(result))
        assertEquals(1, result.changes.size)
        assertEquals("m1", result.changes.single().output.id)
        assertEquals(4, result.changes.single().output.value)
    }

    @Test
    fun `output id reusing a freed input id is rejected`() {
        val a = tile("a", 0, 0)
        val b = tile("b", 0, 1)
        val c = tile("c", 1, 0)
        val d = tile("d", 1, 1)
        val board = boardOf(2, 2, a, b, c, d)
        val m = tile("m", 0, 0, value = 4)
        val recycled = tile("a", 1, 0, value = 8)
        val result = mechanic.resolve(board) {
            listOf(
                MergeCandidate(listOf(a, b), m),
                MergeCandidate(listOf(c, d), recycled),
            )
        }
        assertEquals(listOf("c", "d", "m"), idsOf(result))
        assertEquals(1, result.changes.size)
    }

    @Test
    fun `output footprint outside the board is rejected`() {
        val a = tile("a", 0, 0)
        val b = tile("b", 0, 1)
        val board = boardOf(2, 2, a, b)
        val result = mechanic.resolve(board) {
            listOf(MergeCandidate(listOf(a, b), body("m", pos(0, 0), pos(2, 0), value = 4)))
        }
        assertTrue(result.changes.isEmpty())
        assertEquals(listOf("a", "b"), idsOf(result))
    }

    @Test
    fun `output footprint on an obstacle is rejected`() {
        val a = tile("a", 0, 0)
        val b = tile("b", 0, 1)
        val board = boardOf(2, 2, a, b, obstacles = setOf(pos(1, 0)))
        val result = mechanic.resolve(board) {
            listOf(MergeCandidate(listOf(a, b), body("m", pos(0, 0), pos(1, 0), value = 4)))
        }
        assertTrue(result.changes.isEmpty())
        assertEquals(listOf("a", "b"), idsOf(result))
    }

    @Test
    fun `a rejected candidate never applies partially`() {
        val a = tile("a", 0, 0, value = 2)
        val b = tile("b", 0, 1, value = 2)
        val z = tile("z", 1, 1, value = 7)
        val board = boardOf(2, 2, a, b, z)
        val result = mechanic.resolve(board) {
            listOf(MergeCandidate(listOf(a, b), body("m", pos(0, 0), pos(1, 1), value = 4)))
        }
        assertEquals(listOf("a", "b", "z"), idsOf(result))
        assertEquals(a, itemOf(result, "a"))
        assertEquals(b, itemOf(result, "b"))
    }
}
