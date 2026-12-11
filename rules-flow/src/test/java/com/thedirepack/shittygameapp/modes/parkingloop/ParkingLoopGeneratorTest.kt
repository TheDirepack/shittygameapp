package com.thedirepack.shittygameapp.modes.parkingloop

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class ParkingLoopGeneratorTest {

    private val generator = ParkingLoopGenerator()

    private fun assertThrowsIllegalArgument(block: () -> Unit) {
        try {
            block()
            fail("expected IllegalArgumentException")
        } catch (expected: IllegalArgumentException) {
            // expected
        }
    }

    private fun replay(level: GameLevel<ParkingLoopState, ParkingLoopAction>): Pair<ParkingLoopState, List<ParkingLoopChange>> {
        val controller = ParkingLoopMode().create(level, null)
        val changes = mutableListOf<ParkingLoopChange>()
        for (step in level.witness) {
            when (step) {
                is GameWitnessStep.Action -> {
                    val result = controller.dispatch(step.action)
                    assertTrue("witness action must be accepted for seed ${level.seed}: $step", result.accepted)
                }
                GameWitnessStep.Work -> changes += controller.step().changes
            }
        }
        assertEquals(
            "witness must win through the real controller for seed ${level.seed}",
            Outcome.WON,
            controller.state.outcome,
        )
        return controller.state to changes
    }

    @Test
    fun `generator exposes stable id and version`() {
        assertEquals("parking_loop", generator.id)
        assertEquals(1, generator.version)
    }

    @Test
    fun `generation is deterministic for the same seed and level index`() {
        val first = generator.generate(seed = 123L, levelIndex = 2)
        val second = generator.generate(seed = 123L, levelIndex = 2)
        val third = ParkingLoopGenerator().generate(seed = 123L, levelIndex = 2)
        assertEquals(first, second)
        assertEquals(first, third)
    }

    @Test
    fun `different seeds and level indices produce different levels`() {
        val base = generator.generate(seed = 99L, levelIndex = 0)
        assertNotEquals(base.initialState, generator.generate(seed = 100L, levelIndex = 0).initialState)
        assertNotEquals(base.initialState, generator.generate(seed = 99L, levelIndex = 1).initialState)
    }

    @Test
    fun `generated level metadata matches the contract`() {
        val level = generator.generate(seed = 5L, levelIndex = 3)
        assertEquals("parking_loop", level.gameId)
        assertEquals(1, level.rulesVersion)
        assertEquals("parking_loop", level.generatorId)
        assertEquals(1, level.generatorVersion)
        assertEquals(5L, level.seed)
        assertEquals(3, level.levelIndex)
        assertEquals(Outcome.RUNNING, level.initialState.outcome)
        assertTrue("a finite puzzle level carries a witness", level.witness.isNotEmpty())
    }

    @Test
    fun `negative level index is rejected`() {
        assertThrowsIllegalArgument { generator.generate(seed = 1L, levelIndex = -1) }
    }

    @Test
    fun `layout parameters scale with the level index inside bounded sets`() {
        assertEquals(8, generator.generate(seed = 1L, levelIndex = 0).initialState.slotCount)
        assertEquals(10, generator.generate(seed = 1L, levelIndex = 1).initialState.slotCount)
        assertEquals(12, generator.generate(seed = 1L, levelIndex = 2).initialState.slotCount)
        assertEquals(8, generator.generate(seed = 1L, levelIndex = 3).initialState.slotCount)
    }

    @Test
    fun `one hundred seeds generate well-formed compatible levels`() {
        for (seed in 1..100L) {
            val level = generator.generate(seed = seed, levelIndex = 0)
            val initial = level.initialState

            assertEquals("ring size for seed $seed", initial.slotCount, initial.ring.size)
            assertTrue("slot count for seed $seed", initial.slotCount in 8..12)
            assertTrue("car count for seed $seed", initial.sourceQueue.size in 3..6)

            val queueIds = initial.sourceQueue.map { it.id }
            assertEquals("distinct car ids for seed $seed", queueIds.size, queueIds.distinct().size)
            assertTrue("queue nonempty for seed $seed", initial.sourceQueue.isNotEmpty())

            assertEquals("two entrances for seed $seed", 2, initial.entrances.size)
            assertEquals("distinct entrances for seed $seed", initial.entrances.size, initial.entrances.distinct().size)
            assertTrue("entrances in range for seed $seed", initial.entrances.all { it in 0 until initial.slotCount })
            assertTrue("entrances sorted for seed $seed", initial.entrances == initial.entrances.sorted())

            val portIds = initial.ports.map { it.id }
            assertEquals("distinct port ids for seed $seed", portIds.size, portIds.distinct().size)
            assertTrue("ports in range for seed $seed", initial.ports.all { it.slot in 0 until initial.slotCount })
            assertTrue("fresh port demand positive for seed $seed", initial.ports.all { it.remainingDemand >= 1 })
            // Generator policy: entrances never share a slot with a port.
            val portSlots = initial.ports.mapTo(HashSet()) { it.slot }
            assertTrue(
                "entrances disjoint from ports for seed $seed",
                initial.entrances.none { it in portSlots },
            )

            // Compatible demand: per color, total port demand equals the car supply.
            val demandByColor = HashMap<Int, Int>()
            for (p in initial.ports) demandByColor.merge(p.color, p.remainingDemand, Int::plus)
            val supplyByColor = HashMap<Int, Int>()
            for (c in initial.sourceQueue) supplyByColor.merge(c.color, 1, Int::plus)
            assertEquals("per-color demand equals supply for seed $seed", supplyByColor, demandByColor)
        }
    }

    @Test
    fun `witnesses win through the real controller for one hundred seeds`() {
        for (seed in 1..100L) {
            val level = generator.generate(seed = seed, levelIndex = 0)
            val (finalState, changes) = replay(level)
            val deliveries = changes.filterIsInstance<ParkingLoopChange.CarDelivered>()
            // Every car is delivered exactly once.
            val deliveredIds = deliveries.map { it.carId }
            assertEquals(
                "every car delivered exactly once for seed $seed",
                level.initialState.sourceQueue.map { it.id }.distinct().sorted(),
                deliveredIds.distinct().sorted(),
            )
            // Win means all demand consumed and no car left anywhere.
            assertTrue("all ports exhausted for seed $seed", finalState.ports.all { it.remainingDemand == 0 })
            assertTrue("ring empty for seed $seed", finalState.ring.all { it == null })
            assertTrue("queue empty for seed $seed", finalState.sourceQueue.isEmpty())
        }
    }

    @Test
    fun `witnesses stay inside the bounded step budget and use the declared entrances`() {
        for (seed in 1..100L) {
            val level = generator.generate(seed = seed, levelIndex = 0)
            val initial = level.initialState
            val budget = 4 * initial.slotCount * initial.sourceQueue.size + 64
            assertTrue(
                "witness bounded for seed $seed: ${level.witness.size} > $budget",
                level.witness.size <= budget,
            )
            assertTrue("witness ticks for seed $seed", level.witness.any { it is GameWitnessStep.Work })
            for (step in level.witness) {
                if (step is GameWitnessStep.Action) {
                    val dispatch = step.action as ParkingLoopAction.Dispatch
                    assertTrue(
                        "dispatch targets a declared entrance for seed $seed",
                        dispatch.entranceSlot in initial.entrances,
                    )
                }
            }
        }
    }

    @Test
    fun `deterministic fixed-step regression across seeds`() {
        for (seed in listOf(1L, 7L, 42L, 2026L)) {
            val levelA = generator.generate(seed = seed, levelIndex = 1)
            val levelB = generator.generate(seed = seed, levelIndex = 1)
            assertEquals(levelA, levelB)
            assertEquals(replay(levelA), replay(levelB))
        }
    }
}
