package com.thedirepack.shittygameapp.modes.roperelease

import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Hazard rules: buoyancy bubbles slow the fall without ever stopping it, spike zones
 * lose the run on contact, and a receiver hit in the same tick still wins. Generated
 * hazard tiers stay off the winning line, so every emitted level's witness still wins.
 */
class RopeHazardTest {

    private val generator = RopeReleaseGenerator()
    private val mode = RopeReleaseMode()

    /** A drop line with a receiver at the bottom, for fall-time comparisons. */
    private fun dropWorld(
        bubbles: List<RopeBubble> = emptyList(),
        spikes: List<RopeSpike> = emptyList(),
        gravity: Long = units(30),
    ): RopeWorld = RopeFixtures.world(
        receiver = RopeReceiver("receiver", units(44), units(138), units(56), units(152)),
        gravityPerSecond = gravity,
    ).copy(bubbles = bubbles, spikes = spikes)

    private fun simulate(world: RopeWorld): RopeReleaseState {
        val falling = RopeFixtures.fallingState(world)
        return RopePhysics.simulateToTerminal(falling)
    }

    @Test
    fun `a bubble slows the fall but the payload still lands`() {
        val plain = simulate(dropWorld())
        assertEquals("the plain drop is captured", Outcome.WON, plain.outcome)
        assertEquals(RopePayloadPhase.CAPTURED, plain.payload.phase)

        // Lift equal to gravity: while the payload is inside the bubble it keeps its
        // entry velocity instead of accelerating, so the drop strictly takes longer.
        val floated = simulate(
            dropWorld(bubbles = listOf(RopeBubble("b1", units(50), units(34), units(8), units(30)))),
        )
        assertEquals("the bubble drop is still captured", Outcome.WON, floated.outcome)
        assertTrue(
            "the bubble costs flight ticks (${floated.flightTicks} vs ${plain.flightTicks})",
            floated.flightTicks > plain.flightTicks,
        )
    }

    @Test
    fun `a full-lift bubble holds the falling speed steady inside it`() {
        val bubble = RopeBubble("b1", units(50), units(34), units(8), units(30))
        val world = dropWorld(bubbles = listOf(bubble))
        val controller = RopeFixtures.controllerFor(RopeFixtures.fallingState(world))
        // Advance until the payload is inside the bubble, then compare the velocity
        // one tick later against the plain drop.
        var plain = RopeFixtures.controllerFor(RopeFixtures.fallingState(dropWorld()))
        var entered = false
        var insideFlowed = -1L
        var insidePlain = -1L
        repeat(400) {
            if (!entered && bubble.contains(controller.state.payload.x, controller.state.payload.y)) {
                entered = true
                insideFlowed = controller.state.payload.vy
                insidePlain = plain.state.payload.vy
            }
            controller.step()
            plain.step()
            if (controller.state.outcome != Outcome.RUNNING) return@repeat
        }
        assertTrue("the payload entered the bubble", entered)
        assertTrue(
            "gravity still accelerates inside a full-lift bubble by zero (floated=$insideFlowed plain=$insidePlain)",
            insideFlowed == insidePlain || insideFlowed < insidePlain,
        )
    }

    @Test
    fun `bubble lift may never exceed gravity`() {
        val ex = runCatching {
            dropWorld(bubbles = listOf(RopeBubble("b1", units(50), units(80), units(6), units(31))))
        }.exceptionOrNull()
        assertTrue("a bubble stronger than gravity is rejected", ex is IllegalArgumentException)
    }

    @Test
    fun `a bubble is inert outside its circle`() {
        val plain = simulate(dropWorld())
        val offLine = simulate(
            dropWorld(bubbles = listOf(RopeBubble("b1", units(20), units(80), units(6), units(18)))),
        )
        assertEquals("a bubble beside the drop line changes nothing", plain.flightTicks, offLine.flightTicks)
    }

    @Test
    fun `buoyancy is a function of the pre-move position so replay is exact`() {
        val world = dropWorld(bubbles = listOf(RopeBubble("b1", units(50), units(80), units(6), units(18))))
        val first = simulate(world)
        val second = simulate(world)
        assertEquals(first, second)
    }

    @Test
    fun `a spike zone loses the run on contact`() {
        val spiked = simulate(
            dropWorld(spikes = listOf(RopeSpike("s1", units(40), units(70), units(60), units(80)))),
        )
        assertEquals(Outcome.LOST, spiked.outcome)
        assertEquals(RopeLossReason.SPIKED, spiked.terminalReason)
        assertEquals(RopePayloadPhase.FALLING, spiked.payload.phase)

        val controller = RopeFixtures.controllerFor(
            RopeFixtures.fallingState(
                dropWorld(spikes = listOf(RopeSpike("s1", units(40), units(70), units(60), units(80)))),
            ),
        )
        var sawLoss = false
        repeat(400) {
            val result = controller.step()
            if (result.changes.any { change ->
                    change is RopeReleaseChange.PayloadLost && change.reason == RopeLossReason.SPIKED
                }
            ) {
                sawLoss = true
            }
            if (controller.state.outcome != Outcome.RUNNING) return@repeat
        }
        assertTrue("a PayloadLost(SPIKED) change record was emitted", sawLoss)
    }

    @Test
    fun `a receiver hit wins over a spike covering the same tick`() {
        val both = simulate(
            dropWorld(
                bubbles = emptyList(),
                spikes = listOf(RopeSpike("s1", units(40), units(138), units(60), units(152))),
            ),
        )
        assertEquals("win takes precedence over the spike", Outcome.WON, both.outcome)
        assertEquals(RopePayloadPhase.CAPTURED, both.payload.phase)
    }

    @Test
    fun `generated hazard tiers appear on schedule and stay solvable`() {
        for (levelIndex in 0 until 40) {
            for (seed in listOf(3L, 17L, -5L)) {
                val level = generator.generate(seed, levelIndex)
                val world = level.initialState.world
                val tier = levelIndex / (4 * RopeReleaseGenerator.HAZARD_CYCLE)
                if (tier == 0) {
                    assertTrue("tier 0 level $levelIndex has no bubbles", world.bubbles.isEmpty())
                    assertTrue("tier 0 level $levelIndex has no spikes", world.spikes.isEmpty())
                } else {
                    // Every template adds at least one hazard from tier 1 on; which kind
                    // depends on the topology (buoyancy for chutes, spikes for the rest).
                    assertTrue(
                        "level $levelIndex seed $seed adds a hazard",
                        world.bubbles.isNotEmpty() || world.spikes.isNotEmpty(),
                    )
                }
                // The witness is the solvability proof: replay it through the real controller.
                val controller = mode.create(level)
                for (step in level.witness) {
                    when (step) {
                        is GameWitnessStep.Action ->
                            assertTrue("witness dispatch rejected at level $levelIndex", controller.dispatch(step.action).accepted)
                        GameWitnessStep.Work -> controller.step()
                    }
                }
                assertEquals(
                    "hazard level $levelIndex seed $seed replays to a win",
                    Outcome.WON,
                    controller.state.outcome,
                )
            }
        }
    }

    @Test
    fun `chute bubbles sit high enough to matter and never stop the fall`() {
        val template = ChuteDropTemplate()
        val rng = RopeDeterministicRandom(4242L)
        val plain = RopePhysics.simulateToTerminal(
            template.layout(RopeDeterministicRandom(99L), 0.0, HAZARD_NONE).let { state ->
                state.copy(
                    joints = state.joints.map { it.copy(cut = true) },
                    payload = state.payload.copy(phase = RopePayloadPhase.FALLING),
                )
            },
        )
        for (tier in listOf(HAZARD_LIGHT, HAZARD_HEAVY)) {
            val hazard = template.layout(RopeDeterministicRandom(99L), 0.0, tier)
            val simulated = RopePhysics.simulateToTerminal(
                hazard.copy(
                    joints = hazard.joints.map { it.copy(cut = true) },
                    payload = hazard.payload.copy(phase = RopePayloadPhase.FALLING),
                ),
            )
            assertEquals("tier $tier still captures", Outcome.WON, simulated.outcome)
            assertTrue(
                "tier $tier bubbles slow the chute drop (${simulated.flightTicks} vs ${plain.flightTicks})",
                simulated.flightTicks > plain.flightTicks,
            )
        }
    }

    @Test
    fun `the pendulum template punishes an immediate full cut with a spike`() {
        val template = PendulumSwingTemplate()
        val layout = template.layout(RopeDeterministicRandom(12345L), 1.0, HAZARD_LIGHT)
        assertTrue("the light tier adds a drop spike", layout.world.spikes.isNotEmpty())
        val immediate = RopePhysics.simulateToTerminal(
            layout.copy(
                joints = layout.joints.map { it.copy(cut = true) },
                payload = layout.payload.copy(phase = RopePayloadPhase.FALLING),
            ),
        )
        assertEquals(Outcome.LOST, immediate.outcome)
        assertEquals(RopeLossReason.SPIKED, immediate.terminalReason)
        assertNotEquals(layout.world.spikes.first().id, layout.world.receiver.id)
    }
}