package com.thedirepack.shittygameapp.modes.collectrun

import com.thedirepack.shittygameapp.core.GameLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CollectRunBoundaryRegressionTest {
    @Test
    fun `movement cannot cross a wall between endpoints`() {
        val state = CollectRunFixtures.state(
            walls = setOf(Cell(2, 2)),
            pickups = listOf(CollectRunFixtures.pickup("p", 4.5, 4.5)),
            player = CollectRunFixtures.playerAt(1.5, 2.5, CollectRunDirection.RIGHT),
            movePerStep = 2.0,
        )
        val level = GameLevel<CollectRunState, CollectRunAction>(
            "collect_run", 1, "collect_run", 1, 0L, 0, state, emptyList(),
        )
        val result = CollectRunController(level).step()
        assertEquals(1.5, result.state.player.x, 0.0)
        assertTrue(result.changes.contains(CollectRunChange.Blocked(CollectRunDirection.RIGHT)))
    }

    @Test
    fun `vertical movement cannot cross a wall between endpoints`() {
        val state = CollectRunFixtures.state(
            walls = setOf(Cell(2, 2)),
            pickups = listOf(CollectRunFixtures.pickup("p", 4.5, 4.5)),
            player = CollectRunFixtures.playerAt(2.5, 1.5, CollectRunDirection.DOWN),
            movePerStep = 2.0,
        )
        val level = GameLevel<CollectRunState, CollectRunAction>(
            "collect_run", 1, "collect_run", 1, 0L, 0, state, emptyList(),
        )
        val result = CollectRunController(level).step()
        assertEquals(1.5, result.state.player.y, 0.0)
        assertTrue(result.changes.contains(CollectRunChange.Blocked(CollectRunDirection.DOWN)))
    }

    @Test
    fun `maximum level index keeps pickup count capped`() {
        val level = CollectRunGenerator().generate(0L, Int.MAX_VALUE)
        assertEquals(CollectRunGenerator.MAX_PICKUPS, level.initialState.pickups.size)
    }
}
