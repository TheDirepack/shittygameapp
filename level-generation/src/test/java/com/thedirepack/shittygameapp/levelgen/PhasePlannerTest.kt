package com.thedirepack.shittygameapp.levelgen

import com.thedirepack.shittygameapp.core.ColorId
import com.thedirepack.shittygameapp.core.PixelGrid
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhasePlannerTest {

    @Test fun peelsTheOuterColorFirst() {
        val grid = gridOf(listOf("AAA", "ABA", "AAA"), mapOf('A' to 1, 'B' to 2))
        val plan = PhasePlanner.plan(ints(grid), 3, 3, 2)
        assertEquals(listOf(1, 2), (plan as PhasePlanner.ClearPlan.Complete).order)
    }

    @Test fun reportsStuckForMutuallyEnclosedColors() {
        val plan = PhasePlanner.plan(ints(checkerboard(5)), 5, 5, 2)
        assertTrue(plan is PhasePlanner.ClearPlan.Stuck)
    }

    @Test fun repairBreaksTheEnclosureAndReplans() {
        val pixels = ints(checkerboard(5))
        var repairs = 0
        var plan = PhasePlanner.plan(pixels, 5, 5, 2)
        while (plan is PhasePlanner.ClearPlan.Stuck) {
            assertTrue(PhasePlanner.repairOne(pixels, 5, 5, 2, plan.clearedOrder, horizontallySymmetric = false))
            plan = PhasePlanner.plan(pixels, 5, 5, 2)
            repairs++
            assertTrue("repairs did not converge", repairs < 32)
        }
        assertTrue(plan is PhasePlanner.ClearPlan.Complete)
        assertTrue("expected at least one repair", repairs >= 1)
    }

    @Test fun repairsNestedSameColorRings() {
        val pixels = ints(gridOf(listOf("AAAAA", "ABBBA", "ABABA", "ABBBA", "AAAAA"), mapOf('A' to 1, 'B' to 2)))
        assertTrue(PhasePlanner.repairOne(pixels, 5, 5, 2, emptyList(), horizontallySymmetric = true))
        assertEquals(2, pixels[2 * 5 + 2])
        for (row in 0 until 5) {
            for (column in 0 until 5) {
                assertEquals(pixels[row * 5 + column], pixels[row * 5 + (5 - 1 - column)])
            }
        }
        val plan = PhasePlanner.plan(pixels, 5, 5, 2)
        assertEquals(listOf(1, 2), (plan as PhasePlanner.ClearPlan.Complete).order)
    }

    @Test fun mirroredRepairKeepsEvenWidthArtSymmetric() {
        val pixels = ints(gridOf(listOf("AAAAAA", "ABBBBA", "ABAABA", "ABBBBA", "AAAAAA"), mapOf('A' to 1, 'B' to 2)))
        assertTrue(PhasePlanner.repairOne(pixels, 6, 5, 2, emptyList(), horizontallySymmetric = true))
        for (row in 0 until 5) {
            for (column in 0 until 6) {
                assertEquals(pixels[row * 6 + column], pixels[row * 6 + (6 - 1 - column)])
            }
        }
        assertTrue(PhasePlanner.plan(pixels, 6, 5, 2) is PhasePlanner.ClearPlan.Complete)
    }

    @Test fun threeRingDeadlockConvergesWithinBoundedRepairs() {
        val pixels = ints(
            gridOf(
                listOf("AAAAAAA", "ABBBBBA", "ABCCCBA", "ABCACBA", "ABCCCBA", "ABBBBBA", "AAAAAAA"),
                mapOf('A' to 1, 'B' to 2, 'C' to 3),
            ),
        )
        var repairs = 0
        var plan = PhasePlanner.plan(pixels, 7, 7, 3)
        while (plan is PhasePlanner.ClearPlan.Stuck) {
            assertTrue(PhasePlanner.repairOne(pixels, 7, 7, 3, plan.clearedOrder, horizontallySymmetric = true))
            plan = PhasePlanner.plan(pixels, 7, 7, 3)
            repairs++
            assertTrue("repairs did not converge", repairs < 64)
        }
        assertTrue(plan is PhasePlanner.ClearPlan.Complete)
        assertTrue("expected at least one repair", repairs >= 1)
    }

    @Test fun singleColorArtNeedsNoRepair() {
        val plan = PhasePlanner.plan(ints(gridOf(listOf("AA", "AA"), mapOf('A' to 1))), 2, 2, 2)
        assertEquals(listOf(1), (plan as PhasePlanner.ClearPlan.Complete).order)
    }

    @Test fun holesCountAsExposure() {
        val grid = gridOf(listOf("A.A", "ABA", "A.A"), mapOf('A' to 1, 'B' to 2))
        val plan = PhasePlanner.plan(ints(grid), 3, 3, 2)
        assertEquals(listOf(1, 2), (plan as PhasePlanner.ClearPlan.Complete).order)
    }

    @Test fun repairWithoutEnclosureReportsNothing() {
        val grid = gridOf(listOf("AAA", "AAA", "AAA"), mapOf('A' to 1))
        assertFalse(PhasePlanner.repairOne(ints(grid), 3, 3, 1, emptyList(), horizontallySymmetric = false))
    }

    private fun checkerboard(size: Int): PixelGrid {
        val rows = (0 until size).map { row ->
            (0 until size).joinToString("") { column -> if ((row + column) % 2 == 0) "A" else "B" }
        }
        return gridOf(rows, mapOf('A' to 1, 'B' to 2))
    }

    private fun gridOf(rows: List<String>, palette: Map<Char, Int>): PixelGrid {
        val width = rows.first().length
        require(rows.all { it.length == width })
        val pixels = rows.flatMap { row -> row.map { ch -> if (ch == '.') null else ColorId(palette.getValue(ch)) } }
        return PixelGrid(width, rows.size, pixels)
    }

    private fun ints(grid: PixelGrid): IntArray =
        IntArray(grid.pixels.size) { index -> grid.pixels[index]?.value ?: EMPTY_CELL }
}
