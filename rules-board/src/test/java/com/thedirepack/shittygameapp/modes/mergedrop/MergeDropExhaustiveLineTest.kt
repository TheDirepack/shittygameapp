package com.thedirepack.shittygameapp.modes.mergedrop

import com.thedirepack.shittygameapp.mechanics.drop.DropDirection
import org.junit.Assert.assertEquals
import org.junit.Test

class MergeDropExhaustiveLineTest {
    @Test
    fun `all four-cell lines follow independent slide oracle in every direction`() {
        val values = listOf(0, 2, 4, 1024, 2048)
        val policy = MergeDropSlidePolicy()
        for (a in values) for (b in values) for (c in values) for (d in values) {
            val line = listOf(a, b, c, d)
            for (direction in DropDirection.entries) {
                val indices = when (direction) {
                    DropDirection.LEFT -> listOf(0, 1, 2, 3)
                    DropDirection.RIGHT -> listOf(3, 2, 1, 0)
                    DropDirection.UP -> listOf(0, 4, 8, 12)
                    DropDirection.DOWN -> listOf(12, 8, 4, 0)
                }
                val grid = MutableList(16) { 0 }
                indices.forEachIndexed { i, cell -> grid[cell] = line[i] }
                val compact = line.filter { it != 0 }
                val expected = mutableListOf<Int>()
                val merged = mutableListOf<Int>()
                var i = 0
                while (i < compact.size) {
                    if (i + 1 < compact.size && compact[i] == compact[i + 1] && compact[i] < 2048) {
                        expected += compact[i] * 2
                        merged += compact[i] * 2
                        i += 2
                    } else {
                        expected += compact[i++]
                    }
                }
                val result = policy.apply(mergeDropBoard(grid), direction, 5)
                val actualGrid = mergeDropGrid(result.board)
                val actual = indices.map { actualGrid[it] }
                val padded = expected + List(4 - expected.size) { 0 }
                assertEquals("line=$line direction=$direction", padded, actual)
                assertEquals("changed line=$line direction=$direction", line != padded, result.changed)
                assertEquals("merges line=$line direction=$direction", merged, result.mergeOutputs.map { it.value })
            }
        }
    }
}
