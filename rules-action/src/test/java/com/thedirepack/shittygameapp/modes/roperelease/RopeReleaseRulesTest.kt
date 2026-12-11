package com.thedirepack.shittygameapp.modes.roperelease

import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class RopeReleaseRulesTest {

    private fun landingReceiver(): RopeReceiver =
        RopeReceiver("receiver", units(40), units(140), units(60), units(152))

    private fun world(): RopeWorld = RopeFixtures.world(receiver = landingReceiver())

    @Test
    fun `cut is accepted and mutates only the targeted joint`() {
        val controller = RopeFixtures.controllerFor(
            RopeFixtures.suspendedState(world(), jointIds = listOf("j1", "j2")),
        )
        val before = controller.state

        val result = controller.dispatch(RopeReleaseAction.CutJoint("j1"))

        assertTrue(result.accepted)
        assertNull(result.rejectionCode)
        assertSame(result.state, controller.state)
        assertEquals(listOf(true, false), controller.state.joints.map { it.cut })
        assertEquals(RopePayloadPhase.SUSPENDED, controller.state.payload.phase)
        // The pre-dispatch snapshot is untouched.
        assertEquals(listOf(false, false), before.joints.map { it.cut })
        assertEquals(before.payload, controller.state.payload)
        assertEquals(before.ticksElapsed, controller.state.ticksElapsed)
    }

    @Test
    fun `cutting the last joint releases the payload without moving it`() {
        val controller = RopeFixtures.controllerFor(
            RopeFixtures.suspendedState(world(), jointIds = listOf("j1", "j2")),
        )
        controller.dispatch(RopeReleaseAction.CutJoint("j1"))
        assertEquals(RopePayloadPhase.SUSPENDED, controller.state.payload.phase)

        val result = controller.dispatch(RopeReleaseAction.CutJoint("j2"))

        assertTrue(result.accepted)
        assertEquals(RopePayloadPhase.FALLING, controller.state.payload.phase)
        assertEquals(Outcome.RUNNING, controller.state.outcome)
        assertEquals(0, controller.state.flightTicks)
        assertEquals(0, controller.state.ticksElapsed)
        assertEquals(RopePayload(units(50), units(20), 0L, 0L, RopePayloadPhase.FALLING), controller.state.payload)
    }

    @Test
    fun `unknown joint is rejected atomically`() {
        val controller = RopeFixtures.controllerFor(RopeFixtures.suspendedState(world()))
        val before = controller.state

        val result = controller.dispatch(RopeReleaseAction.CutJoint("nope"))

        assertFalse(result.accepted)
        assertEquals(RopeReleaseController.REJECTED_JOINT_NOT_FOUND, result.rejectionCode)
        assertSame(before, result.state)
        assertSame(before, controller.state)
    }

    @Test
    fun `already cut joint is rejected atomically`() {
        val controller = RopeFixtures.controllerFor(
            RopeFixtures.suspendedState(world(), jointIds = listOf("j1", "j2")),
        )
        assertTrue(controller.dispatch(RopeReleaseAction.CutJoint("j1")).accepted)
        val before = controller.state

        val result = controller.dispatch(RopeReleaseAction.CutJoint("j1"))

        assertFalse(result.accepted)
        assertEquals(RopeReleaseController.REJECTED_JOINT_ALREADY_CUT, result.rejectionCode)
        assertSame(before, result.state)
        assertSame(before, controller.state)
    }

    @Test
    fun `suspended step is a documented no-op`() {
        val controller = RopeFixtures.controllerFor(
            RopeFixtures.suspendedState(world(), jointIds = listOf("j1", "j2")),
        )
        val before = controller.state

        val result = controller.step()

        assertEquals(emptyList<RopeReleaseChange>(), result.changes)
        assertSame(before, result.state)
        assertSame(before, controller.state)
    }

    @Test
    fun `cut order among remaining joints does not matter`() {
        val first = RopeFixtures.controllerFor(
            RopeFixtures.suspendedState(world(), jointIds = listOf("j1", "j2", "j3")),
        )
        first.dispatch(RopeReleaseAction.CutJoint("j1"))
        first.dispatch(RopeReleaseAction.CutJoint("j2"))

        val second = RopeFixtures.controllerFor(
            RopeFixtures.suspendedState(world(), jointIds = listOf("j1", "j2", "j3")),
        )
        second.dispatch(RopeReleaseAction.CutJoint("j2"))
        second.dispatch(RopeReleaseAction.CutJoint("j1"))

        assertEquals(first.state, second.state)
    }

    @Test
    fun `step advances the falling payload exactly one fixed tick`() {
        val controller = RopeFixtures.controllerFor(
            RopeFixtures.suspendedState(world(), jointIds = listOf("j1")),
        )
        controller.dispatch(RopeReleaseAction.CutJoint("j1"))

        val result = controller.step()

        assertEquals(1, result.state.ticksElapsed)
        assertEquals(1, result.state.flightTicks)
        assertEquals(0, result.state.restTicks)
        // vy = 30 units/s^2 / 60 ticks = 0.5 units/s; dy = 0.5/60 units = 8333 micros.
        assertEquals(units(20) + 8_333L, result.state.payload.y)
        assertEquals(500_000L, result.state.payload.vy)
        assertEquals(0L, result.state.payload.vx)
    }

    @Test
    fun `terminal states reject dispatch without mutation and step inertly`() {
        val controller = RopeFixtures.controllerFor(
            RopeFixtures.suspendedState(world(), jointIds = listOf("j1")),
        )
        controller.dispatch(RopeReleaseAction.CutJoint("j1"))
        var steps = 0
        while (controller.state.outcome == Outcome.RUNNING && steps < MAX_FLIGHT_TICKS + 2) {
            controller.step()
            steps++
        }
        assertEquals(Outcome.WON, controller.state.outcome)
        val terminal = controller.state

        val rejectedKnown = controller.dispatch(RopeReleaseAction.CutJoint("j1"))
        val rejectedUnknown = controller.dispatch(RopeReleaseAction.CutJoint("other"))

        assertFalse(rejectedKnown.accepted)
        assertEquals(RopeReleaseController.REJECTED_GAME_FINISHED, rejectedKnown.rejectionCode)
        assertFalse(rejectedUnknown.accepted)
        assertEquals(RopeReleaseController.REJECTED_GAME_FINISHED, rejectedUnknown.rejectionCode)
        assertSame(terminal, rejectedKnown.state)
        assertSame(terminal, rejectedUnknown.state)

        val stepped = controller.step()
        assertSame(terminal, stepped.state)
        assertEquals(emptyList<RopeReleaseChange>(), stepped.changes)
        assertSame(terminal, controller.state)
    }
}
