package com.thedirepack.shittygameapp.modes.gatebattle

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class GateBattleGeneratorTest {

    private val generator = GateBattleGenerator()
    private val mode = GateBattleMode()

    private fun generate(seed: Long, levelIndex: Int = 0): GameLevel<GateBattleState, GateBattleAction> =
        generator.generate(seed, levelIndex)

    @Test
    fun `entry points carry the contract ids and versions`() {
        assertEquals("gate_battle", mode.id)
        assertEquals(1, mode.rulesVersion)
        assertEquals("gate_battle", generator.id)
        assertEquals(1, generator.version)
    }

    @Test
    fun `negative level indexes are rejected`() {
        assertThrows(IllegalArgumentException::class.java) { generator.generate(1L, -1) }
    }

    @Test
    fun `generated levels are deterministic per seed and level index`() {
        for (seed in 1L..120L) {
            val levelIndex = (seed % 3).toInt()
            assertEquals(generate(seed, levelIndex), generate(seed, levelIndex))
        }
    }

    @Test
    fun `generated witnesses win through the real controller for over 100 seeds`() {
        for (seed in 1L..120L) {
            val levelIndex = (seed % 3).toInt()
            val level = generate(seed, levelIndex)
            val controller = mode.create(level)
            for (witnessStep in level.witness) {
                when (witnessStep) {
                    is GameWitnessStep.Action -> assertTrue(
                        "seed $seed levelIndex $levelIndex rejected ${witnessStep.action}",
                        controller.dispatch(witnessStep.action).accepted,
                    )
                    GameWitnessStep.Work -> controller.step()
                }
            }
            assertEquals("seed $seed levelIndex $levelIndex", Outcome.WON, controller.state.outcome)
            assertEquals(
                "seed $seed levelIndex $levelIndex",
                level.witness.count { it is GameWitnessStep.Work }.toLong(),
                controller.state.tick,
            )
        }
    }

    @Test
    fun `generated levels stay within bounded layouts`() {
        for (seed in 1L..120L) {
            val level = generate(seed, (seed % 3).toInt())
            val state = level.initialState
            assertTrue("track slots", state.trackSlots in 2..3)
            assertTrue("pool size", state.availableGates.size in 2..5)
            assertTrue("wave count", state.waveDefenses.size in 1..3)
            assertTrue("defenses", state.waveDefenses.all { it in 1..200 })
            assertTrue("shots", state.shotsTotal in 1..13)
            assertTrue("base strength", state.baseStrength in 1..2)
            assertEquals("cap", 100, state.strengthCap)
            assertTrue("gate ids unique", state.availableGates.map { it.id }.distinct().size == state.availableGates.size)
            assertTrue("track starts empty", state.assignedGates.all { it == null })
            assertTrue("pipeline starts empty", state.groups.isEmpty())
            assertEquals(Outcome.RUNNING, state.outcome)
            assertTrue("witness exists", level.witness.isNotEmpty())
        }
    }

    @Test
    fun `witnesses reference only pool gates at valid slots`() {
        for (seed in 1L..40L) {
            val level = generate(seed, seed.toInt() % 3)
            val state = level.initialState
            val poolIds = state.availableGates.map { it.id }.toSet()
            for (witnessStep in level.witness) {
                val action = (witnessStep as? GameWitnessStep.Action)?.action ?: continue
                if (action is GateBattleAction.AssignGate) {
                    assertTrue(action.gateId in poolIds)
                    assertTrue(action.slot in 0 until state.trackSlots)
                }
            }
        }
    }

    @Test
    fun `wave count follows the level index deterministically`() {
        for (seed in 1L..40L) {
            assertEquals(1, generate(seed, 0).initialState.waveDefenses.size)
            assertEquals(2, generate(seed, 1).initialState.waveDefenses.size)
            assertEquals(3, generate(seed, 2).initialState.waveDefenses.size)
            assertEquals(1, generate(seed, 3).initialState.waveDefenses.size)
        }
    }

    @Test
    fun `different seeds produce different levels`() {
        val levels = (1L..100L).map { generate(it, 0) }.toSet()
        assertTrue("expected variety across seeds, got ${levels.size}", levels.size > 1)
    }

    @Test
    fun `invalid actions are rejected atomically on generated levels`() {
        for (seed in 1L..20L) {
            val level = generate(seed, 0)
            val controller = mode.create(level)
            val before = controller.state

            val outOfBounds = controller.dispatch(
                GateBattleAction.AssignGate(-1, level.initialState.availableGates.first().id),
            )
            assertEquals(GateBattleController.REJECTION_SLOT_OUT_OF_BOUNDS, outOfBounds.rejectionCode)
            assertSame(before, outOfBounds.state)

            val tooFar = controller.dispatch(
                GateBattleAction.AssignGate(level.initialState.trackSlots, "g0"),
            )
            assertEquals(GateBattleController.REJECTION_SLOT_OUT_OF_BOUNDS, tooFar.rejectionCode)
            assertSame(before, tooFar.state)

            val unknown = controller.dispatch(GateBattleAction.AssignGate(0, "nope"))
            assertEquals(GateBattleController.REJECTION_UNKNOWN_GATE, unknown.rejectionCode)
            assertSame(before, unknown.state)
        }
    }

    @Test
    fun `spare shots may remain when the win lands`() {
        var winsWithSpare = 0
        var winsExact = 0
        for (seed in 1L..120L) {
            val level = generate(seed, seed.toInt() % 3)
            val controller = mode.create(level)
            for (witnessStep in level.witness) {
                when (witnessStep) {
                    is GameWitnessStep.Action -> assertTrue(controller.dispatch(witnessStep.action).accepted)
                    GameWitnessStep.Work -> controller.step()
                }
            }
            if (controller.state.shotsRemaining > 0) winsWithSpare += 1 else winsExact += 1
        }
        assertTrue("expected both win shapes across seeds", winsWithSpare > 0 && winsExact > 0)
    }
}
