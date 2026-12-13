package com.thedirepack.shittygameapp.modes.roperelease

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RopeSwingTest {
    @Test
    fun `partial cut swings on remaining tether and restored motion matches`() {
        val world = RopeFixtures.world().copy(
            anchors = listOf(RopeAnchor("left", units(30), units(10)), RopeAnchor("right", units(70), units(10))),
        )
        val initial = RopeReleaseState(
            world = world,
            joints = listOf(RopeJoint("left", "left"), RopeJoint("right", "right")),
            payload = RopePayload(units(50), units(20)),
        )
        val controller = RopeFixtures.controllerFor(initial)
        controller.dispatch(RopeReleaseAction.CutJoint("left"))
        repeat(20) { controller.step() }
        val saved = controller.state
        assertNotEquals(initial.payload.x, saved.payload.x)
        assertTrue(saved.payload.vx != 0L)
        assertEquals(RopePayloadPhase.SUSPENDED, saved.payload.phase)
        val restored = RopeReleaseController(controller.level, saved)
        repeat(30) {
            assertEquals(controller.step().state, restored.step().state)
        }
        val velocity = controller.state.payload.vx
        controller.dispatch(RopeReleaseAction.CutJoint("right"))
        assertEquals(velocity, controller.state.payload.vx)
    }
}
