package com.thedirepack.shittygameapp.modes.collectrun

import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CollectRunGeneratorTest {

    private val generator = CollectRunGenerator()
    private val mode = CollectRunMode()

    @Test
    fun `generator ids and versions are stable`() {
        assertEquals("collect_run", generator.id)
        assertEquals(1, generator.version)
        assertEquals("collect_run", CollectRunMode.GAME_ID)
        assertEquals(1, CollectRunMode.RULES_VERSION)
    }

    @Test
    fun `same seed and levelIndex produce identical levels`() {
        for (levelIndex in 0..5) {
            val a = generator.generate(1234L, levelIndex)
            val b = generator.generate(1234L, levelIndex)
            assertEquals(a, b)
        }
    }

    @Test
    fun `different seeds produce different layouts`() {
        val a = generator.generate(1L, 0).initialState
        val b = generator.generate(2L, 0).initialState
        assertNotEquals(a.walls to a.pickups, b.walls to b.pickups)
    }

    @Test
    fun `generated levels keep all pickups reachable and inside bounds`() {
        for (seed in 1..100L) {
            val level = generator.generate(seed, 0)
            val state = level.initialState
            val reachable = CollectRunPathing.reachable(
                state.width,
                state.height,
                state.walls,
                CollectRunRules.cellOf(state.player.x, state.player.y),
            )
            assertTrue("seed $seed: no pickups generated", state.pickups.isNotEmpty())
            for (pickup in state.pickups) {
                val cell = CollectRunRules.cellOf(pickup.x, pickup.y)
                assertTrue("seed $seed: pickup ${pickup.id} out of bounds", cell.x in 0 until state.width && cell.y in 0 until state.height)
                assertTrue("seed $seed: pickup ${pickup.id} on a wall", cell !in state.walls)
                assertTrue("seed $seed: pickup ${pickup.id} unreachable", cell in reachable)
            }
            assertEquals(Outcome.RUNNING, state.outcome)
            assertEquals("collect_run", level.gameId)
            assertEquals(1, level.rulesVersion)
            assertEquals("collect_run", level.generatorId)
            assertEquals(1, level.generatorVersion)
        }
    }

    @Test
    fun `witness replays through the real controller and wins for 120 seeds`() {
        var wins = 0
        for (seed in 1..120L) {
            val levelIndex = ((seed - 1) % 4).toInt() // exercise levelIndex scaling too
            val level = generator.generate(seed, levelIndex)
            assertTrue("seed $seed: witness must not be empty", level.witness.isNotEmpty())

            val controller = mode.create(level)
            for (step in level.witness) {
                when (step) {
                    is GameWitnessStep.Action -> {
                        val result = controller.dispatch(step.action)
                        assertTrue("seed $seed: witness action rejected: ${result.rejectionCode}", result.accepted)
                    }
                    GameWitnessStep.Work -> controller.step()
                }
            }
            assertEquals("seed $seed: witness must win", Outcome.WON, controller.state.outcome)
            assertTrue(controller.state.pickups.all { it.collected })
            wins++
        }
        assertEquals(120, wins)
    }

    @Test
    fun `witness wins at higher level indices too`() {
        for (levelIndex in intArrayOf(4, 8, 12)) {
            val level = generator.generate(777L, levelIndex)
            val controller = mode.create(level)
            for (step in level.witness) {
                when (step) {
                    is GameWitnessStep.Action -> controller.dispatch(step.action)
                    GameWitnessStep.Work -> controller.step()
                }
            }
            assertEquals(Outcome.WON, controller.state.outcome)
        }
    }

    @Test
    fun `generator never emits pickups on the spawn cell or on walls`() {
        for (seed in 1..50L) {
            val state = generator.generate(seed, 1).initialState
            val spawn = CollectRunRules.cellOf(state.player.x, state.player.y)
            for (pickup in state.pickups) {
                val cell = CollectRunRules.cellOf(pickup.x, pickup.y)
                assertTrue(cell != spawn)
                assertTrue(cell !in state.walls)
            }
        }
    }
}
