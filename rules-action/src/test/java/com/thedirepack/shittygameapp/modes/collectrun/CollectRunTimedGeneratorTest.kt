package com.thedirepack.shittygameapp.modes.collectrun

import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CollectRunTimedGeneratorTest {

    private val generator = CollectRunTimedGenerator()
    private val mode = CollectRunMode()

    @Test
    fun `generator produces deterministic reachable timed score levels`() {
        assertEquals("collect_run_timed", generator.id)
        assertEquals(1, generator.version)

        for (seed in 1L..120L) {
            val levelIndex = ((seed - 1L) % 6L).toInt()
            val level = generator.generate(seed, levelIndex)
            assertEquals(level, generator.generate(seed, levelIndex))
            val state = level.initialState
            val objective = state.objective as CollectRunObjective.TimedScore
            val totalPoints = state.pickups.sumOf { it.points.toLong() }
            assertTrue(objective.target in 1L..totalPoints)
            assertTrue(objective.timeLimitTicks >= 12L)

            val reachable = CollectRunPathing.reachable(
                state.width,
                state.height,
                state.walls,
                CollectRunRules.cellOf(state.player.x, state.player.y),
            )
            for (pickup in state.pickups) {
                assertTrue(CollectRunRules.cellOf(pickup.x, pickup.y) in reachable)
            }

            val controller = mode.create(level)
            for (step in level.witness) {
                when (step) {
                    is GameWitnessStep.Action -> assertTrue(controller.dispatch(step.action).accepted)
                    GameWitnessStep.Work -> controller.step()
                }
            }
            assertEquals("seed=$seed index=$levelIndex", Outcome.WON, controller.state.outcome)
            assertTrue(controller.state.score >= objective.target)
            assertTrue(controller.state.tick <= objective.timeLimitTicks)
        }
    }

    @Test
    fun `timed level loses at exact deadline when idle and restores mid run`() {
        val level = generator.generate(42L, 2)
        val objective = level.initialState.objective as CollectRunObjective.TimedScore
        val controller = mode.create(level)
        val half = objective.timeLimitTicks / 2L

        repeat(half.toInt()) { controller.step() }
        assertEquals(Outcome.RUNNING, controller.state.outcome)

        // Dispatch a vector intent, restore mid-run, and confirm identical trajectory to timeout.
        assertTrue(controller.dispatch(CollectRunAction.SetVectorIntent(0.0, 0.0)).accepted)
        val restored = mode.create(level, controller.state)
        assertEquals(controller.state, restored.state)

        while (controller.state.outcome == Outcome.RUNNING) {
            controller.step()
            restored.step()
            assertEquals(controller.state, restored.state)
        }
        assertEquals(Outcome.LOST, controller.state.outcome)
        assertEquals(objective.timeLimitTicks, controller.state.tick)
    }
}
