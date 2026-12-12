package com.thedirepack.shittygameapp.modes.roperelease

import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Adversarial rope_release checks: outcome precedence at the flight-budget and
 * rest-limit boundaries, axis-by-axis corner resolution, release-order
 * invariance, replay determinism, a barrier-interior sweep invariant over
 * generated runs, and restore at every witness prefix (mid-action and
 * mid-step).
 */
class RopeReleaseAdversarialTest {

    // --- outcome precedence --------------------------------------------------

    @Test
    fun `capture on the exact flight budget tick wins instead of losing`() {
        fun run(budget: Int): Pair<Outcome, RopeLossReason?> {
            val receiver = RopeReceiver("receiver", units(45), units(140), units(55), units(152))
            val controller = RopeFixtures.controllerFor(
                RopeFixtures.fallingState(
                    RopeFixtures.world(receiver, maxFlightTicks = budget),
                    y = units(20),
                ),
            )
            var guard = 0
            while (controller.state.outcome == Outcome.RUNNING && guard < budget + 2) {
                controller.step()
                guard++
            }
            return controller.state.outcome to controller.state.terminalReason
        }

        // Reference budget: the payload is captured well inside the default budget.
        val (won, reason) = run(MAX_FLIGHT_TICKS)
        assertEquals(Outcome.WON, won)
        assertEquals(null, reason)

        val receiver = RopeReceiver("receiver", units(45), units(140), units(55), units(152))
        val probe = RopeFixtures.controllerFor(
            RopeFixtures.fallingState(RopeFixtures.world(receiver), y = units(20)),
        )
        var guard = 0
        while (probe.state.outcome == Outcome.RUNNING && guard < MAX_FLIGHT_TICKS + 2) {
            probe.step()
            guard++
        }
        val captureTick = probe.state.flightTicks
        assertTrue(captureTick in 2 until MAX_FLIGHT_TICKS)

        // One tick short of the budget: the flight limit is the declared loss.
        val (shortOutcome, shortReason) = run(captureTick - 1)
        assertEquals(Outcome.LOST, shortOutcome)
        assertEquals(RopeLossReason.FLIGHT_LIMIT, shortReason)

        // Exactly at the budget: capture is evaluated first and wins.
        val (boundaryOutcome, boundaryReason) = run(captureTick)
        assertEquals(Outcome.WON, boundaryOutcome)
        assertEquals(null, boundaryReason)
    }

    @Test
    fun `capture on the exact rest-limit tick wins instead of resting`() {
        // restTickLimit = 1 makes any motionless tick an immediate loss, so the landing
        // tick carries the loss condition and the capture condition simultaneously.
        val shelf = RopeBarrier("shelf", units(40), units(100), units(60), units(104))
        val landingFace = units(100) - units(3)

        val inside = RopeReceiver("receiver", units(40), landingFace, units(60), units(152))
        val controller = RopeFixtures.controllerFor(
            RopeFixtures.fallingState(
                RopeFixtures.world(inside, barriers = listOf(shelf), restTickLimit = 1),
                y = units(20),
            ),
        )
        var guard = 0
        while (controller.state.outcome == Outcome.RUNNING && guard < MAX_FLIGHT_TICKS + 2) {
            controller.step()
            guard++
        }
        assertEquals(Outcome.WON, controller.state.outcome)
        assertEquals(null, controller.state.terminalReason)
        assertEquals(RopePayloadPhase.CAPTURED, controller.state.payload.phase)
        assertEquals(landingFace, controller.state.payload.y)
        assertEquals(0, controller.state.restTicks)

        // Control: with the receiver starting one micro above the landing face the very
        // same trajectory loses on the rest condition instead.
        val outside = RopeReceiver("receiver", units(40), landingFace + 1L, units(60), units(152))
        val control = RopeFixtures.controllerFor(
            RopeFixtures.fallingState(
                RopeFixtures.world(outside, barriers = listOf(shelf), restTickLimit = 1),
                y = units(20),
            ),
        )
        guard = 0
        while (control.state.outcome == Outcome.RUNNING && guard < MAX_FLIGHT_TICKS + 2) {
            control.step()
            guard++
        }
        assertEquals(Outcome.LOST, control.state.outcome)
        assertEquals(RopeLossReason.RESTING, control.state.terminalReason)
        assertEquals(landingFace, control.state.payload.y)
    }

    @Test
    fun `rest loss lands exactly on the rest tick limit boundary`() {
        val shelf = RopeBarrier("shelf", units(40), units(100), units(60), units(104))
        val controller = RopeFixtures.controllerFor(
            RopeFixtures.fallingState(
                RopeFixtures.world(barriers = listOf(shelf), restTickLimit = 7),
                y = units(20),
            ),
        )
        var landingTick = -1
        var guard = 0
        while (controller.state.outcome == Outcome.RUNNING && guard < MAX_FLIGHT_TICKS + 2) {
            val result = controller.step()
            if (landingTick < 0 && result.changes.any { it is RopeReleaseChange.BarrierContact }) {
                landingTick = result.state.ticksElapsed
            }
            guard++
        }
        assertTrue(landingTick > 0)
        assertEquals(RopeLossReason.RESTING, controller.state.terminalReason)
        assertEquals(0L, controller.state.payload.vy)
        assertEquals(units(97), controller.state.payload.y)
        // The landing tick still moves the payload, so the first motionless tick is the
        // next one and the loss lands exactly restTickLimit ticks after that.
        assertEquals(landingTick + 7, controller.state.ticksElapsed)
        assertEquals(7, controller.state.restTicks)
    }

    // --- sweep geometry ------------------------------------------------------

    @Test
    fun `a diagonal approach resolves axis by axis and rests exactly on the expanded corner`() {
        val corner = RopeBarrier("corner", units(40), units(40), units(44), units(44))
        val controller = RopeFixtures.controllerFor(
            RopeFixtures.fallingState(
                RopeFixtures.world(barriers = listOf(corner), gravityPerSecond = 1L),
                x = units(36) + MICROS_PER_UNIT / 2,
                y = units(36) + MICROS_PER_UNIT / 2,
                vx = units(30),
                vy = units(30),
            ),
        )

        val first = controller.step()
        // The horizontal sweep is gated by the pre-move y, which is still above the
        // expanded top face, so only the vertical sweep binds on the first tick and the
        // payload ends exactly on the expanded corner.
        assertEquals(
            listOf(RopeReleaseChange.BarrierContact("corner", RopeContactAxis.VERTICAL, 1)),
            first.changes,
        )
        assertEquals(units(37), first.state.payload.x)
        assertEquals(units(37), first.state.payload.y)
        assertEquals(units(30), first.state.payload.vx)
        assertEquals(0L, first.state.payload.vy)

        val second = controller.step()
        assertEquals(
            listOf(RopeReleaseChange.BarrierContact("corner", RopeContactAxis.HORIZONTAL, 2)),
            second.changes,
        )
        assertEquals(units(37), second.state.payload.x)
        assertEquals(units(37), second.state.payload.y)
        assertEquals(0L, second.state.payload.vx)
        assertEquals(0L, second.state.payload.vy)

        var guard = 2
        while (controller.state.outcome == Outcome.RUNNING && guard < 200) {
            controller.step()
            guard++
        }
        assertEquals(Outcome.LOST, controller.state.outcome)
        assertEquals(RopeLossReason.RESTING, controller.state.terminalReason)
        assertEquals(1 + REST_TICK_LIMIT, controller.state.ticksElapsed)
    }

    @Test
    fun `generated runs never place the payload inside an expanded barrier`() {
        val generator = RopeReleaseGenerator()
        var runs = 0
        for (seed in 0L until 40L) {
            for (levelIndex in 0 until 6) {
                val level = generator.generate(seed, levelIndex)
                val controller = RopeReleaseMode().create(level)
                for (step in level.witness) {
                    when (step) {
                        is GameWitnessStep.Action -> assertTrue(controller.dispatch(step.action).accepted)
                        GameWitnessStep.Work -> {
                            controller.step()
                            val payload = controller.state.payload
                            for (barrier in level.initialState.world.barriers) {
                                val radius = level.initialState.world.payloadRadius
                                val insideX = payload.x > barrier.minX - radius && payload.x < barrier.maxX + radius
                                val insideY = payload.y > barrier.minY - radius && payload.y < barrier.maxY + radius
                                assertFalse(
                                    "seed=$seed index=$levelIndex payload inside expanded barrier ${barrier.id}",
                                    insideX && insideY,
                                )
                            }
                        }
                    }
                }
                assertEquals(Outcome.WON, controller.state.outcome)
                runs++
            }
        }
        assertEquals(240, runs)
    }

    // --- release ordering and determinism -----------------------------------

    @Test
    fun `every cut order releases the same trajectory and holds until the final cut`() {
        val generator = RopeReleaseGenerator()
        val mode = RopeReleaseMode()
        for (seed in 0L until 20L) {
            for (levelIndex in 0 until 3) {
                val level = generator.generate(seed, levelIndex)
                val jointIds = level.initialState.joints.map { it.id }
                if (jointIds.size < 2) continue

                val reference = mode.create(level)
                for (step in level.witness) {
                    when (step) {
                        is GameWitnessStep.Action -> reference.dispatch(step.action)
                        GameWitnessStep.Work -> reference.step()
                    }
                }
                val expected = reference.state

                val orders = listOf(
                    jointIds,
                    jointIds.reversed(),
                    jointIds.drop(1) + jointIds.first(),
                )
                for (order in orders) {
                    val controller = mode.create(level)
                    order.forEachIndexed { index, jointId ->
                        assertTrue(controller.dispatch(RopeReleaseAction.CutJoint(jointId)).accepted)
                        if (index < order.lastIndex) {
                            assertEquals(
                                "seed=$seed index=$levelIndex order=$order",
                                RopePayloadPhase.SUSPENDED,
                                controller.state.payload.phase,
                            )
                            val noop = controller.step()
                            assertEquals(emptyList<RopeReleaseChange>(), noop.changes)
                        }
                    }
                    assertEquals(RopePayloadPhase.FALLING, controller.state.payload.phase)
                    assertEquals(0, controller.state.flightTicks)
                    val workSteps = level.witness.count { it == GameWitnessStep.Work }
                    repeat(workSteps) { controller.step() }
                    assertEquals("seed=$seed index=$levelIndex order=$order", expected, controller.state)
                }
            }
        }
    }

    @Test
    fun `replaying the same witness twice produces bit-identical trajectories`() {
        val generator = RopeReleaseGenerator()
        val mode = RopeReleaseMode()
        for (seed in 0L until 30L) {
            for (levelIndex in 0 until 3) {
                val level = generator.generate(seed, levelIndex)
                val first = mode.create(level)
                val second = mode.create(level)
                val firstTrace = ArrayList<RopeReleaseState>()
                val secondTrace = ArrayList<RopeReleaseState>()
                for (step in level.witness) {
                    when (step) {
                        is GameWitnessStep.Action -> {
                            assertTrue(first.dispatch(step.action).accepted)
                            assertTrue(second.dispatch(step.action).accepted)
                        }
                        GameWitnessStep.Work -> {
                            firstTrace.add(first.step().state)
                            secondTrace.add(second.step().state)
                        }
                    }
                }
                assertEquals("seed=$seed index=$levelIndex", firstTrace, secondTrace)
            }
        }
    }

    // --- restore -------------------------------------------------------------

    @Test
    fun `restore at every witness prefix reproduces the exact remaining run`() {
        val generator = RopeReleaseGenerator()
        val mode = RopeReleaseMode()
        for (seed in listOf(0L, 7L, 11L)) {
            for (levelIndex in listOf(0, 1, 2)) {
                val level = generator.generate(seed, levelIndex)

                val reference = mode.create(level)
                val referenceChanges = ArrayList<RopeReleaseChange>()
                for (step in level.witness) {
                    when (step) {
                        is GameWitnessStep.Action -> reference.dispatch(step.action)
                        GameWitnessStep.Work -> referenceChanges += reference.step().changes
                    }
                }
                assertEquals(Outcome.WON, reference.state.outcome)

                for (prefix in 0 until level.witness.size) {
                    val partial = mode.create(level)
                    for (step in level.witness.take(prefix)) {
                        when (step) {
                            is GameWitnessStep.Action -> partial.dispatch(step.action)
                            GameWitnessStep.Work -> partial.step()
                        }
                    }
                    val snapshot = partial.state

                    val restored = mode.create(level, snapshot)
                    assertEquals("seed=$seed index=$levelIndex prefix=$prefix", snapshot, restored.state)

                    val tail = ArrayList<RopeReleaseChange>()
                    for (step in level.witness.drop(prefix)) {
                        when (step) {
                            is GameWitnessStep.Action -> assertTrue(
                                "seed=$seed index=$levelIndex prefix=$prefix",
                                restored.dispatch(step.action).accepted,
                            )
                            GameWitnessStep.Work -> tail += restored.step().changes
                        }
                    }
                    val expectedTail = referenceChanges.takeLast(
                        level.witness.drop(prefix).count { it == GameWitnessStep.Work },
                    )
                    assertEquals("seed=$seed index=$levelIndex prefix=$prefix", expectedTail, tail)
                    assertEquals("seed=$seed index=$levelIndex prefix=$prefix", reference.state, restored.state)
                }
            }
        }
    }
}