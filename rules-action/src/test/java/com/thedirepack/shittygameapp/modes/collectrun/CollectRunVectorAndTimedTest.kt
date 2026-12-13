package com.thedirepack.shittygameapp.modes.collectrun

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CollectRunVectorAndTimedTest {
    private fun level(state: CollectRunState) = GameLevel<CollectRunState, CollectRunAction>(
        gameId = "collect_run", rulesVersion = 1, generatorId = "collect_run",
        generatorVersion = 1, seed = 1L, levelIndex = 0, initialState = state, witness = emptyList(),
    )

    @Test
    fun `vector intent moves along both axes and survives restore`() {
        val initial = CollectRunFixtures.simpleState().copy(movePerStep = 0.5)
        val game = CollectRunController(level(initial))
        game.dispatch(CollectRunAction.SetVectorIntent(0.6, 0.8))
        game.step()
        assertEquals(2.8, game.state.player.x, 1e-12)
        assertEquals(2.9, game.state.player.y, 1e-12)
        val restored = CollectRunController(level(initial), game.state)
        game.step()
        restored.step()
        assertEquals(game.state, restored.state)
    }

    @Test
    fun `vector slides along a blocked axis and cannot tunnel through walls`() {
        val initial = CollectRunFixtures.state(
            walls = setOf(Cell(3, 2)),
            pickups = listOf(CollectRunFixtures.pickup("p", 0.5, 0.5)),
            player = CollectRunFixtures.playerAt(2.5, 2.5),
            movePerStep = 1.0,
        )
        val game = CollectRunController(level(initial))
        game.dispatch(CollectRunAction.SetVectorIntent(0.8, 0.6))
        val changes = game.step().changes
        assertEquals(2.5, game.state.player.x, 1e-12)
        assertEquals(3.1, game.state.player.y, 1e-12)
        assertTrue(changes.any { it is CollectRunChange.VectorBlocked })
    }

    @Test
    fun `timed score wins at deadline before loss and restores timer`() {
        val initial = CollectRunFixtures.state(
            pickups = listOf(CollectRunPickup("p", 2.5, 2.5, points = 3)),
            player = CollectRunFixtures.playerAt(2.5, 2.5),
        ).copy(objective = CollectRunObjective.TimedScore(target = 3, timeLimitTicks = 1))
        val game = CollectRunController(level(initial))
        game.step()
        assertEquals(3L, game.state.score)
        assertEquals(Outcome.WON, game.state.outcome)
        assertEquals(game.state, CollectRunController(level(initial), game.state).state)
    }

    @Test
    fun `timer loses on deadline and terminal steps do not advance`() {
        val initial = CollectRunFixtures.simpleState().copy(
            objective = CollectRunObjective.TimedScore(target = 2, timeLimitTicks = 2),
        )
        val game = CollectRunController(level(initial))
        game.step()
        val restored = CollectRunController(level(initial), game.state)
        game.step()
        restored.step()
        assertEquals(game.state, restored.state)
        assertEquals(Outcome.LOST, game.state.outcome)
        game.step()
        assertEquals(2L, game.state.tick)
    }

    @Test
    fun `invalid input and changed objective are rejected`() {
        assertThrows(IllegalArgumentException::class.java) { CollectRunAction.SetVectorIntent(Double.NaN, 0.0) }
        assertThrows(IllegalArgumentException::class.java) { CollectRunAction.SetVectorIntent(1.0, 1.0) }
        val initial = CollectRunFixtures.simpleState()
        assertThrows(IllegalArgumentException::class.java) {
            CollectRunController(level(initial), initial.copy(objective = CollectRunObjective.TimedScore(1, 10)))
        }
    }
}
