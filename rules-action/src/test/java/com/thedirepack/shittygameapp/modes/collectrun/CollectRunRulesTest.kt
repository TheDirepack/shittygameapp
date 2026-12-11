package com.thedirepack.shittygameapp.modes.collectrun

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CollectRunRulesTest {

    @Test
    fun `growth level is derived from collected count and thresholds`() {
        val thresholds = listOf(3, 6)
        assertEquals(1, CollectRunRules.growthLevel(0, thresholds))
        assertEquals(1, CollectRunRules.growthLevel(2, thresholds))
        assertEquals(2, CollectRunRules.growthLevel(3, thresholds))
        assertEquals(2, CollectRunRules.growthLevel(5, thresholds))
        assertEquals(3, CollectRunRules.growthLevel(6, thresholds))
        assertEquals(3, CollectRunRules.growthLevel(7, thresholds))
    }

    @Test
    fun `empty threshold list keeps level 1 forever`() {
        // Guard rail for the state invariant (thresholds must be non-empty); rules must not crash on edge input.
        assertEquals(1, CollectRunRules.growthLevel(10, emptyList()))
    }

    @Test
    fun `absorb radius grows by radiusPerLevel per level`() {
        val base = CollectRunFixtures.state(pickups = listOf(CollectRunFixtures.pickup("p", 0.5, 0.5)))
        val level2 = base.copy(
            pickups = (1..3).map { CollectRunFixtures.pickup("c$it", 0.5, 0.5, collected = true) },
        )
        assertEquals(0.6499999999999999, CollectRunRules.absorbRadius(base), 1e-12)
        assertEquals(1.0, CollectRunRules.absorbRadius(level2), 1e-12)
    }

    @Test
    fun `circle hits wall cell only when actually overlapping`() {
        val walls = setOf(Cell(2, 2))
        val state = CollectRunFixtures.state(walls = walls, pickups = listOf(CollectRunFixtures.pickup("p", 0.5, 0.5)))

        // Far away: no collision.
        assertFalse(CollectRunRules.circleHitsBlockedCell(state, 0.5, 0.5, 0.35))
        // Center inside the wall cell: collision.
        assertTrue(CollectRunRules.circleHitsBlockedCell(state, 2.5, 2.5, 0.35))
        // Circle edge touches the wall cell boundary: 2.15 - 0.35 = 1.8 > cell left edge 2.0? No: 2.15-0.35=1.8 < 2.0, no overlap horizontally; y overlaps.
        // Distance from (1.64, 2.5) to wall cell [2,3]x[2,3] is 0.36 > 0.35: no collision.
        assertFalse(CollectRunRules.circleHitsBlockedCell(state, 1.64, 2.5, 0.35))
        // Distance from (1.6, 2.5) to the wall cell is 0.4 > 0.35 still no; move closer:
        assertTrue(CollectRunRules.circleHitsBlockedCell(state, 2.3, 2.5, 0.35))
    }

    @Test
    fun `circle outside board bounds is blocked`() {
        val state = CollectRunFixtures.state(pickups = listOf(CollectRunFixtures.pickup("p", 0.5, 0.5)))
        assertTrue(CollectRunRules.circleHitsBlockedCell(state, -0.1, 2.5, 0.35))
        assertTrue(CollectRunRules.circleHitsBlockedCell(state, 2.5, -0.1, 0.35))
        assertTrue(CollectRunRules.circleHitsBlockedCell(state, 5.1, 2.5, 0.35))
        assertTrue(CollectRunRules.circleHitsBlockedCell(state, 2.5, 5.1, 0.35))
        assertFalse(CollectRunRules.circleHitsBlockedCell(state, 2.5, 2.5, 0.35))
    }

    @Test
    fun `cellOf floors toward negative infinity for positions on boundaries`() {
        assertEquals(0, CollectRunRules.cellOf(0.0))
        assertEquals(2, CollectRunRules.cellOf(2.5))
        assertEquals(2, CollectRunRules.cellOf(2.0))
        assertEquals(2, CollectRunRules.cellOf(2.9999999))
    }

    @Test
    fun `evaluate wins only when every pickup is collected`() {
        val none = CollectRunFixtures.state(
            pickups = listOf(CollectRunFixtures.pickup("a", 0.5, 0.5), CollectRunFixtures.pickup("b", 1.5, 1.5)),
        )
        val one = none.copy(pickups = listOf(CollectRunFixtures.pickup("a", 0.5, 0.5, collected = true), CollectRunFixtures.pickup("b", 1.5, 1.5)))
        val all = none.copy(pickups = none.pickups.map { it.copy(collected = true) })
        assertEquals(com.thedirepack.shittygameapp.core.Outcome.RUNNING, CollectRunRules.evaluate(none))
        assertEquals(com.thedirepack.shittygameapp.core.Outcome.RUNNING, CollectRunRules.evaluate(one))
        assertEquals(com.thedirepack.shittygameapp.core.Outcome.WON, CollectRunRules.evaluate(all))
    }

    @Test
    fun `collectInRange absorbs only in range and preserves list order`() {
        val state = CollectRunFixtures.state(
            pickups = listOf(
                CollectRunFixtures.pickup("far", 4.5, 4.5),
                CollectRunFixtures.pickup("near1", 2.4, 2.5),
                CollectRunFixtures.pickup("near2", 2.5, 2.6),
            ),
            player = CollectRunFixtures.playerAt(2.5, 2.5),
        )
        val (pickups, events) = CollectRunRules.collectInRange(state)
        assertEquals(listOf(false, true, true), pickups.map { it.collected })
        assertEquals(listOf("near1", "near2"), events.map { it.pickupId })
    }

    @Test
    fun `sealed off cells are unreachable so impossible spawns cannot be generated inside`() {
        // Wall the whole x=2 column of a 5x5 board: everything at x>=3 is a sealed pocket.
        val walls = setOf(Cell(2, 0), Cell(2, 1), Cell(2, 2), Cell(2, 3), Cell(2, 4))
        val reachable = CollectRunPathing.reachable(5, 5, walls, Cell(1, 1))

        assertTrue(Cell(3, 3) !in reachable)
        assertTrue(Cell(4, 4) !in reachable)
        assertTrue(setOf(Cell(1, 1), Cell(0, 0)).all { it in reachable })
        // The generator's acceptance condition rejects any layout whose pickup cell would be
        // unreachable, so this predicate is what makes impossible spawns unreachable by construction.
    }

    @Test
    fun `nearestPath finds an orthogonal route and never returns diagonal steps`() {
        val path = CollectRunPathing.nearestPath(5, 5, emptySet(), Cell(1, 1), setOf(Cell(3, 3)))
        assertNotNull(path)
        assertEquals(4, path!!.size)
        var cursor = Cell(1, 1)
        for (cell in path) {
            requireNotNull(CollectRunPathing.directionBetween(cursor, cell))
            cursor = cell
        }
        assertEquals(Cell(3, 3), cursor)
    }
}
