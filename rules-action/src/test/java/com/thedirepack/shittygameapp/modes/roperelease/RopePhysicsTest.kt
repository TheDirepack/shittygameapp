package com.thedirepack.shittygameapp.modes.roperelease

import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RopePhysicsTest {

    /** Independent fixed-step integrator reimplemented from the contract, not the engine. */
    private inner class ExpectedFall(startY: Long) {
        var y: Long = startY
            private set
        var vy: Long = 0
            private set

        fun tick(gravity: Long = units(30), maxSpeed: Long = units(60)) {
            vy = expectedClamp(vy + gravity / TICK_DENOMINATOR, maxSpeed)
            y += vy / TICK_DENOMINATOR
        }
    }

    private fun expectedClamp(v: Long, max: Long): Long =
        if (v > max) max else if (v < -max) -max else v

    @Test
    fun `free fall matches an independent fixed-step integrator`() {
        val bounds = RopeBounds(0L, 0L, units(100), units(360))
        val receiver = RopeReceiver("receiver", units(45), units(300), units(55), units(320))
        val controller = RopeFixtures.controllerFor(
            RopeFixtures.fallingState(RopeFixtures.world(receiver, bounds = bounds), y = units(10)),
        )
        val expected = ExpectedFall(units(10))
        val checkpoints = setOf(1, 2, 3, 10, 60, 120, 180)

        repeat(180) { index ->
            val tick = index + 1
            val result = controller.step()
            expected.tick()
            assertEquals(tick, result.state.ticksElapsed)
            assertEquals(tick, result.state.flightTicks)
            if (tick in checkpoints) {
                assertEquals("y at tick $tick", expected.y, result.state.payload.y)
                assertEquals("vy at tick $tick", expected.vy, result.state.payload.vy)
            }
        }
        assertTrue(controller.state.payload.vy > 0)
    }

    @Test
    fun `falling velocity is clamped to the world speed cap`() {
        val controller = RopeFixtures.controllerFor(
            RopeFixtures.fallingState(
                RopeFixtures.world(
                    receiver = RopeReceiver("receiver", units(45), units(700), units(55), units(720)),
                    bounds = RopeBounds(0L, 0L, units(100), units(760)),
                ),
                y = units(10),
            ),
        )
        repeat(200) { controller.step() }
        assertEquals(units(60), controller.state.payload.vy)
    }

    @Test
    fun `payload lands exactly on a barrier face then rests into a loss`() {
        val floor = RopeBarrier("floor", units(40), units(100), units(60), units(104))
        val controller = RopeFixtures.controllerFor(
            RopeFixtures.fallingState(RopeFixtures.world(barriers = listOf(floor)), y = units(20)),
        )

        // Analytic landing tick: first tick whose free-fall position reaches face y = 100 - 3.
        val expected = ExpectedFall(units(20))
        var landingTick = -1
        repeat(MAX_FLIGHT_TICKS) {
            expected.tick()
            if (landingTick < 0 && expected.y >= units(97)) landingTick = it + 1
        }
        assertTrue(landingTick > 0)

        var firstContact: RopeReleaseChange.BarrierContact? = null
        var guard = 0
        while (controller.state.outcome == Outcome.RUNNING && guard < MAX_FLIGHT_TICKS + 2) {
            val result = controller.step()
            if (firstContact == null) {
                firstContact = result.changes.filterIsInstance<RopeReleaseChange.BarrierContact>().firstOrNull()
            }
            guard++
        }

        assertEquals("contact tick", landingTick, firstContact?.tick)
        assertEquals("contact barrier", "floor", firstContact?.barrierId)
        assertEquals(RopeContactAxis.VERTICAL, firstContact?.axis)
        assertEquals(units(97), controller.state.payload.y)
        assertEquals(0L, controller.state.payload.vy)
        assertEquals(Outcome.LOST, controller.state.outcome)
        assertEquals(RopeLossReason.RESTING, controller.state.terminalReason)
        assertEquals(landingTick + REST_TICK_LIMIT, controller.state.ticksElapsed)
    }

    @Test
    fun `horizontal motion clamps on a wall face and zeroes the velocity`() {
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

        // dx = 0.5 units/tick; the wall's expanded face sits at 70 - 3 = 67 units.
        var contact: RopeReleaseChange.BarrierContact? = null
        var guard = 0
        while (contact == null && guard < 200) {
            val result = controller.step()
            contact = result.changes.filterIsInstance<RopeReleaseChange.BarrierContact>()
                .firstOrNull { it.axis == RopeContactAxis.HORIZONTAL }
            guard++
        }

        assertEquals(RopeContactAxis.HORIZONTAL, contact?.axis)
        assertEquals("wall", contact?.barrierId)
        assertEquals(units(67), controller.state.payload.x)
        assertEquals(0L, controller.state.payload.vx)

        // The payload keeps falling along the wall face afterwards.
        val yAtContact = controller.state.payload.y
        val next = controller.step()
        assertTrue(next.state.payload.y > yAtContact)
        assertEquals(units(67), next.state.payload.x)
    }

    @Test
    fun `upward motion clamps under a ceiling face`() {
        val ceiling = RopeBarrier("ceiling", units(40), units(10), units(60), units(12))
        val receiver = RopeReceiver("receiver", units(40), units(140), units(60), units(152))
        val controller = RopeFixtures.controllerFor(
            RopeFixtures.fallingState(
                RopeFixtures.world(receiver, barriers = listOf(ceiling), gravityPerSecond = 1L),
                x = units(50),
                y = units(50),
                vy = -units(30),
            ),
        )

        var contact: RopeReleaseChange.BarrierContact? = null
        var guard = 0
        while (contact == null && guard < 200) {
            val result = controller.step()
            contact = result.changes.filterIsInstance<RopeReleaseChange.BarrierContact>()
                .firstOrNull { it.axis == RopeContactAxis.VERTICAL }
            guard++
        }

        assertEquals(RopeContactAxis.VERTICAL, contact?.axis)
        assertEquals("ceiling", contact?.barrierId)
        // Expanded bottom face at 12 + 3 = 15 units.
        assertEquals(units(15), controller.state.payload.y)
        assertEquals(0L, controller.state.payload.vy)
    }

    @Test
    fun `payload leaving bounds is lost with the GONE phase`() {
        val controller = RopeFixtures.controllerFor(
            RopeFixtures.fallingState(RopeFixtures.world(), y = units(20)),
        )

        var lost: RopeReleaseChange.PayloadLost? = null
        var guard = 0
        while (controller.state.outcome == Outcome.RUNNING && guard < MAX_FLIGHT_TICKS + 2) {
            val result = controller.step()
            lost = result.changes.filterIsInstance<RopeReleaseChange.PayloadLost>().firstOrNull()
            guard++
        }

        assertEquals(Outcome.LOST, controller.state.outcome)
        assertEquals(RopeLossReason.OUT_OF_BOUNDS, controller.state.terminalReason)
        assertEquals(RopePayloadPhase.GONE, controller.state.payload.phase)
        assertEquals(RopeLossReason.OUT_OF_BOUNDS, lost?.reason)
        assertTrue(controller.state.payload.y > units(160))
    }

    @Test
    fun `flight budget ends an unreachable course`() {
        val bounds = RopeBounds(0L, 0L, units(100), units(10000))
        val receiver = RopeReceiver("receiver", units(45), units(9990), units(55), units(9998))
        val controller = RopeFixtures.controllerFor(
            RopeFixtures.fallingState(RopeFixtures.world(receiver, bounds = bounds), y = units(20)),
        )

        var lost: RopeReleaseChange.PayloadLost? = null
        repeat(MAX_FLIGHT_TICKS + 2) {
            val stepped = controller.step()
            if (stepped.state.outcome != Outcome.RUNNING && lost == null) {
                lost = stepped.changes.filterIsInstance<RopeReleaseChange.PayloadLost>().firstOrNull()
            }
        }

        assertEquals(Outcome.LOST, controller.state.outcome)
        assertEquals(RopeLossReason.FLIGHT_LIMIT, controller.state.terminalReason)
        assertEquals(MAX_FLIGHT_TICKS, controller.state.flightTicks)
        assertEquals(MAX_FLIGHT_TICKS, lost?.flightTicks)
    }

    @Test
    fun `capture wins at the exact crossing tick with an inclusive edge`() {
        val receiver = RopeReceiver("receiver", units(50), units(140), units(54), units(152))
        val controller = RopeFixtures.controllerFor(
            RopeFixtures.fallingState(RopeFixtures.world(receiver), y = units(20)),
        )

        // Analytic capture tick: first tick whose free-fall position reaches y = 140.
        val expected = ExpectedFall(units(20))
        var captureTick = -1
        repeat(MAX_FLIGHT_TICKS) {
            expected.tick()
            if (captureTick < 0 && expected.y >= units(140)) captureTick = it + 1
        }
        assertTrue(captureTick > 0)

        var captured: RopeReleaseChange.PayloadCaptured? = null
        repeat(captureTick) {
            val result = controller.step()
            captured = result.changes.filterIsInstance<RopeReleaseChange.PayloadCaptured>().firstOrNull()
        }

        assertEquals(Outcome.WON, controller.state.outcome)
        assertEquals(RopePayloadPhase.CAPTURED, controller.state.payload.phase)
        assertEquals("receiver", captured?.receiverId)
        assertEquals(captureTick, captured?.tick)
        assertEquals(captureTick, controller.state.flightTicks)
    }

    @Test
    fun `capture takes precedence over leaving bounds at the bottom edge`() {
        // Receiver sits flush with the bottom bound; a payload reaching it is won,
        // never lost, even though the next free tick would leave the bounds.
        val receiver = RopeReceiver("receiver", units(45), units(158), units(55), units(160))
        val controller = RopeFixtures.controllerFor(
            RopeFixtures.fallingState(RopeFixtures.world(receiver), y = units(20)),
        )

        var guard = 0
        while (controller.state.outcome == Outcome.RUNNING && guard < MAX_FLIGHT_TICKS + 2) {
            controller.step()
            guard++
        }

        assertEquals(Outcome.WON, controller.state.outcome)
        assertEquals(null, controller.state.terminalReason)
        assertEquals(RopePayloadPhase.CAPTURED, controller.state.payload.phase)
    }
}
