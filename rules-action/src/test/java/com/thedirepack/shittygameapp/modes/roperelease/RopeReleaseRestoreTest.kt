package com.thedirepack.shittygameapp.modes.roperelease

import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Restore contract: a supplied state is kept verbatim (including mid-flight
 * counters and terminal outcomes) and its future behavior is identical to the
 * uninterrupted run.
 */
class RopeReleaseRestoreTest {

    private val generator = RopeReleaseGenerator()
    private val mode = RopeReleaseMode()

    private fun witnessActions(level: com.thedirepack.shittygameapp.core.GameLevel<RopeReleaseState, RopeReleaseAction>): List<RopeReleaseAction> =
        level.witness.mapNotNull { step -> (step as? GameWitnessStep.Action)?.action }

    private fun witnessWorkCount(level: com.thedirepack.shittygameapp.core.GameLevel<RopeReleaseState, RopeReleaseAction>): Int =
        level.witness.count { it == GameWitnessStep.Work }

    private fun advance(
        controller: RopeReleaseController,
        ticks: Int,
        changes: MutableList<RopeReleaseChange>,
    ) {
        repeat(ticks) { changes += controller.step().changes }
    }

    @Test
    fun `mid-flight restore reproduces the remaining trajectory exactly`() {
        for (seed in 0L until 5L) {
            for (levelIndex in 0 until 3) {
                val level = generator.generate(seed, levelIndex)
                val actions = witnessActions(level)
                val total = witnessWorkCount(level)
                assertTrue(total >= 2)

                // Reference run: all cuts, then every flight tick.
                val reference = mode.create(level)
                actions.forEach { reference.dispatch(it) }
                val referenceChanges = ArrayList<RopeReleaseChange>()
                advance(reference, total, referenceChanges)
                assertEquals(Outcome.WON, reference.state.outcome)

                for (k in intArrayOf(1, total / 2, total - 1)) {
                    val partial = mode.create(level)
                    actions.forEach { partial.dispatch(it) }
                    val partialChanges = ArrayList<RopeReleaseChange>()
                    advance(partial, k, partialChanges)
                    assertEquals(Outcome.RUNNING, partial.state.outcome)

                    val restored = mode.create(level, partial.state)
                    assertEquals("seed=$seed index=$levelIndex k=$k", partial.state, restored.state)
                    assertEquals(k, restored.state.flightTicks)

                    val tail = ArrayList<RopeReleaseChange>()
                    advance(restored, total - k, tail)
                    assertEquals("seed=$seed index=$levelIndex k=$k", reference.state, restored.state)
                    assertEquals(partialChanges + tail, referenceChanges)
                }
            }
        }
    }

    @Test
    fun `restoring mid-flight then re-restoring converges to the same terminal state`() {
        val level = generator.generate(11L, 1)
        val actions = witnessActions(level)
        val total = witnessWorkCount(level)

        val reference = mode.create(level)
        actions.forEach { reference.dispatch(it) }
        val referenceChanges = ArrayList<RopeReleaseChange>()
        advance(reference, total, referenceChanges)

        val first = mode.create(level)
        actions.forEach { first.dispatch(it) }
        val firstChanges = ArrayList<RopeReleaseChange>()
        advance(first, 3, firstChanges)

        val second = mode.create(level, first.state)
        advance(second, 5, firstChanges)

        val third = mode.create(level, second.state)
        val thirdChanges = ArrayList<RopeReleaseChange>()
        advance(third, total - 8, thirdChanges)

        assertEquals(reference.state, third.state)
        assertEquals(firstChanges + thirdChanges, referenceChanges)
    }

    @Test
    fun `suspended restore preserves suspension and future cuts`() {
        val level = (0L..20L).asSequence()
            .map { generator.generate(it, 0) }
            .first { witnessActions(it).size >= 2 }
        val actions = witnessActions(level)
        assertTrue(actions.size >= 2)

        val direct = mode.create(level)
        actions.forEach { direct.dispatch(it) }
        val directChanges = ArrayList<RopeReleaseChange>()
        advance(direct, witnessWorkCount(level), directChanges)

        val partial = mode.create(level)
        assertTrue(partial.dispatch(actions.first()).accepted)
        val suspended = partial.state
        assertEquals(RopePayloadPhase.SUSPENDED, suspended.payload.phase)
        assertEquals(0, suspended.flightTicks)

        val restored = mode.create(level, suspended)
        assertEquals(suspended, restored.state)
        assertEquals(0, restored.state.ticksElapsed)
        actions.drop(1).forEach { assertTrue(restored.dispatch(it).accepted) }
        val restoredChanges = ArrayList<RopeReleaseChange>()
        advance(restored, witnessWorkCount(level), restoredChanges)

        assertEquals(direct.state, restored.state)
        assertEquals(directChanges, restoredChanges)
    }

    @Test
    fun `terminal won restore is verbatim and inert`() {
        val level = generator.generate(6L, 2)
        val controller = mode.create(level)
        for (step in level.witness) {
            when (step) {
                is GameWitnessStep.Action -> controller.dispatch(step.action)
                GameWitnessStep.Work -> controller.step()
            }
        }
        assertEquals(Outcome.WON, controller.state.outcome)
        val won = controller.state
        assertEquals(RopePayloadPhase.CAPTURED, won.payload.phase)

        val restored = mode.create(level, won)
        assertEquals(won, restored.state)
        assertSame(won.outcome, restored.state.outcome)
        assertEquals(won.ticksElapsed, restored.state.ticksElapsed)
        assertEquals(won.flightTicks, restored.state.flightTicks)
        assertNull(restored.state.terminalReason)

        val dispatched = restored.dispatch(RopeReleaseAction.CutJoint("j1"))
        assertFalse(dispatched.accepted)
        assertEquals(RopeReleaseController.REJECTED_GAME_FINISHED, dispatched.rejectionCode)
        assertEquals(won, dispatched.state)

        val stepped = restored.step()
        assertEquals(won, stepped.state)
        assertEquals(emptyList<RopeReleaseChange>(), stepped.changes)
        assertEquals(won, restored.state)
    }

    @Test
    fun `terminal lost restore is verbatim and inert`() {
        val shelf = RopeBarrier("shelf", units(40), units(60), units(60), units(63))
        val controller = RopeFixtures.controllerFor(
            RopeFixtures.fallingState(RopeFixtures.world(barriers = listOf(shelf)), y = units(20)),
        )
        var guard = 0
        while (controller.state.outcome == Outcome.RUNNING && guard < MAX_FLIGHT_TICKS + 2) {
            controller.step()
            guard++
        }
        assertEquals(Outcome.LOST, controller.state.outcome)
        val lost = controller.state

        val level = com.thedirepack.shittygameapp.core.GameLevel<RopeReleaseState, RopeReleaseAction>(
            gameId = RopeReleaseMode.GAME_ID,
            rulesVersion = RopeReleaseMode.RULES_VERSION,
            generatorId = "rope_release",
            generatorVersion = RopeReleaseGenerator.GENERATOR_VERSION,
            seed = 1L,
            levelIndex = 0,
            initialState = RopeFixtures.suspendedState(RopeFixtures.world(barriers = listOf(shelf))),
            witness = emptyList(),
        )
        val restored = RopeReleaseController(level, lost)

        assertEquals(lost, restored.state)
        assertEquals(RopeLossReason.RESTING, restored.state.terminalReason)
        val stepped = restored.step()
        assertEquals(lost, stepped.state)
        assertEquals(emptyList<RopeReleaseChange>(), stepped.changes)
        val dispatched = restored.dispatch(RopeReleaseAction.CutJoint("j1"))
        assertEquals(RopeReleaseController.REJECTED_GAME_FINISHED, dispatched.rejectionCode)
        assertEquals(lost, dispatched.state)
    }
}
