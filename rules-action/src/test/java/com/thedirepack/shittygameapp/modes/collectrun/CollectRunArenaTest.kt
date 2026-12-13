package com.thedirepack.shittygameapp.modes.collectrun

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CollectRunArenaTest {

    @Test
    fun `size gated pickups cannot be swallowed until hole reaches required level`() {
        val state = CollectRunState(
            width = 6,
            height = 6,
            walls = emptySet(),
            pickups = listOf(
                CollectRunPickup("small1", 2.5, 2.5, points = 1, requiredLevel = 1),
                CollectRunPickup("big1", 2.5, 2.5, points = 5, requiredLevel = 2),
            ),
            player = CollectRunPlayer(2.5, 2.5),
            tick = 0L,
            growthThresholds = listOf(1, 3),
            baseAbsorbRadius = 0.4,
            radiusPerLevel = 0.3,
            pickupRadius = 0.25,
            movePerStep = 0.08,
            outcome = Outcome.RUNNING,
            objective = CollectRunObjective.CollectAll,
        )
        val level = GameLevel<CollectRunState, CollectRunAction>(
            gameId = "collect_run", rulesVersion = 1, generatorId = "collect_run_arena",
            generatorVersion = 1, seed = 1L, levelIndex = 0, initialState = state, witness = emptyList(),
        )
        val controller = CollectRunController(level)

        // Tick 1: at Size 1, absorbs small1 (reaching threshold 1 -> Size 2 next tick), skips big1.
        controller.step()
        assertTrue(controller.state.pickups.first { it.id == "small1" }.collected)
        assertFalse(controller.state.pickups.first { it.id == "big1" }.collected)

        // Tick 2: now Size 2, absorbs big1 and wins.
        controller.step()
        assertTrue(controller.state.pickups.first { it.id == "big1" }.collected)
        assertEquals(Outcome.WON, controller.state.outcome)
    }

    @Test
    fun `arena generator produces deterministic multi tier layouts`() {
        val gen = CollectRunArenaGenerator()
        val a = gen.generate(7L, 0)
        val b = gen.generate(7L, 0)
        assertEquals(a, b)
        val tiers = a.initialState.pickups.map { it.requiredLevel }.toSet()
        assertEquals(setOf(1, 2, 3), tiers)
        assertEquals(CollectRunArenaGenerator.MOVE_PER_STEP, a.initialState.movePerStep, 1e-12)
    }
}
