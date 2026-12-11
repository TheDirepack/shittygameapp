package com.thedirepack.shittygameapp.modes.roperelease

import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Hand-authored end-to-end courses played through the real controller: multi-support
 * cuts, obstacle contact on a winning run, and each loss mode with terminal inertia.
 */
class RopeReleaseScenarioTest {

    private fun runUntilTerminal(controller: RopeReleaseController): List<RopeReleaseChange> {
        val changes = ArrayList<RopeReleaseChange>()
        var guard = 0
        while (controller.state.outcome == Outcome.RUNNING && guard < MAX_FLIGHT_TICKS + 2) {
            changes += controller.step().changes
            guard++
        }
        return changes
    }

    @Test
    fun `multi support suspension holds until the final cut`() {
        val receiver = RopeReceiver("receiver", units(40), units(140), units(60), units(152))
        val controller = RopeFixtures.controllerFor(
            RopeFixtures.suspendedState(RopeFixtures.world(receiver), jointIds = listOf("j1", "j2", "j3")),
        )

        assertTrue(controller.dispatch(RopeReleaseAction.CutJoint("j1")).accepted)
        repeat(5) {
            val result = controller.step()
            assertEquals(emptyList<RopeReleaseChange>(), result.changes)
            assertEquals(RopePayloadPhase.SUSPENDED, controller.state.payload.phase)
            assertEquals(units(20), controller.state.payload.y)
        }
        assertTrue(controller.dispatch(RopeReleaseAction.CutJoint("j3")).accepted)
        repeat(5) {
            controller.step()
            assertEquals(RopePayloadPhase.SUSPENDED, controller.state.payload.phase)
        }

        assertTrue(controller.dispatch(RopeReleaseAction.CutJoint("j2")).accepted)
        assertEquals(RopePayloadPhase.FALLING, controller.state.payload.phase)

        runUntilTerminal(controller)

        assertEquals(Outcome.WON, controller.state.outcome)
        assertEquals(RopePayloadPhase.CAPTURED, controller.state.payload.phase)
    }

    @Test
    fun `winning run records an obstacle contact on the way down`() {
        val wall = RopeBarrier("wall", units(70), 0L, units(74), units(160))
        val receiver = RopeReceiver("receiver", units(64), units(140), units(70), units(152))
        val controller = RopeFixtures.controllerFor(
            RopeFixtures.fallingState(
                RopeFixtures.world(receiver, barriers = listOf(wall)),
                x = units(60),
                y = units(80),
                vx = units(30),
            ),
        )

        val changes = runUntilTerminal(controller)

        assertEquals(Outcome.WON, controller.state.outcome)
        assertEquals(RopePayloadPhase.CAPTURED, controller.state.payload.phase)
        assertEquals(null, controller.state.terminalReason)
        // The wall clamped the payload onto its expanded face at x = 67.
        assertEquals(units(67), controller.state.payload.x)
        val contacts = changes.filterIsInstance<RopeReleaseChange.BarrierContact>()
        assertTrue(contacts.isNotEmpty())
        assertEquals("wall", contacts.first().barrierId)
        assertEquals(RopeContactAxis.HORIZONTAL, contacts.first().axis)
        assertTrue(changes.any { it is RopeReleaseChange.PayloadCaptured })
    }

    @Test
    fun `payload leaves bounds and loses when no receiver is on its path`() {
        val controller = RopeFixtures.controllerFor(
            RopeFixtures.fallingState(RopeFixtures.world(), y = units(20)),
        )

        runUntilTerminal(controller)

        assertEquals(Outcome.LOST, controller.state.outcome)
        assertEquals(RopeLossReason.OUT_OF_BOUNDS, controller.state.terminalReason)
        assertEquals(RopePayloadPhase.GONE, controller.state.payload.phase)

        // Terminal inertia: further steps and dispatches change nothing.
        val terminal = controller.state
        val stepped = controller.step()
        assertEquals(terminal, stepped.state)
        assertEquals(emptyList<RopeReleaseChange>(), stepped.changes)
        val dispatched = controller.dispatch(RopeReleaseAction.CutJoint("j1"))
        assertEquals(RopeReleaseController.REJECTED_GAME_FINISHED, dispatched.rejectionCode)
        assertEquals(terminal, dispatched.state)
    }

    @Test
    fun `payload resting on a shelf loses without reaching the receiver`() {
        val shelf = RopeBarrier("shelf", units(40), units(60), units(60), units(63))
        val controller = RopeFixtures.controllerFor(
            RopeFixtures.fallingState(RopeFixtures.world(barriers = listOf(shelf)), y = units(20)),
        )

        runUntilTerminal(controller)

        assertEquals(Outcome.LOST, controller.state.outcome)
        assertEquals(RopeLossReason.RESTING, controller.state.terminalReason)
        assertEquals(units(57), controller.state.payload.y)
        assertEquals(0L, controller.state.payload.vy)
    }

    @Test
    fun `flight limit ends a course whose receiver is unreachable`() {
        val bounds = RopeBounds(0L, 0L, units(100), units(10000))
        val receiver = RopeReceiver("receiver", units(45), units(9990), units(55), units(9998))
        val controller = RopeFixtures.controllerFor(
            RopeFixtures.fallingState(RopeFixtures.world(receiver, bounds = bounds), y = units(20)),
        )

        runUntilTerminal(controller)

        assertEquals(Outcome.LOST, controller.state.outcome)
        assertEquals(RopeLossReason.FLIGHT_LIMIT, controller.state.terminalReason)
        assertEquals(MAX_FLIGHT_TICKS, controller.state.flightTicks)
        assertEquals(MAX_FLIGHT_TICKS, controller.state.ticksElapsed)
    }

    @Test
    fun `generated levels win end to end through the real mode`() {
        val generator = RopeReleaseGenerator()
        val mode = RopeReleaseMode()
        for (seed in 0L until 10L) {
            for (levelIndex in 0 until 3) {
                val level = generator.generate(seed, levelIndex)
                val controller = mode.create(level)
                for (step in level.witness) {
                    when (step) {
                        is GameWitnessStep.Action ->
                            assertTrue(controller.dispatch(step.action).accepted)
                        GameWitnessStep.Work -> controller.step()
                    }
                }
                assertEquals("seed=$seed index=$levelIndex", Outcome.WON, controller.state.outcome)
                assertEquals(RopePayloadPhase.CAPTURED, controller.state.payload.phase)
            }
        }
    }
}
