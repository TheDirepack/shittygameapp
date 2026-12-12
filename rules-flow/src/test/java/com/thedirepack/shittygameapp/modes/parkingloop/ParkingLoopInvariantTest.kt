package com.thedirepack.shittygameapp.modes.parkingloop

import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Adversarial invariant sweep for parking_loop: verifies the tick/order rules structurally
 * (not by restating them from a second implementation) across generated levels, including
 * adversarial seeds, and checks that a mid-witness restore produces the identical future.
 */
class ParkingLoopInvariantTest {

    private val generator = ParkingLoopGenerator()

    /** Seed set chosen for boundary values, not for count: negative, extreme, and mixed. */
    private val seeds = listOf(
        0L,
        1L,
        -1L,
        Long.MIN_VALUE,
        Long.MAX_VALUE,
        305419896L, // 0x12345678
        -6909725965990440504L,
        7L,
        42L,
        2026L,
        999999937L,
        1234567891011L,
    )

    private fun perColor(state: ParkingLoopState): Map<Int, Pair<Int, Int>> {
        val demand = HashMap<Int, Int>()
        for (port in state.ports) demand.merge(port.color, port.remainingDemand, Int::plus)
        val cars = HashMap<Int, Int>()
        for (car in state.ring.filterNotNull() + state.sourceQueue) cars.merge(car.color, 1, Int::plus)
        return (demand.keys + cars.keys).associateWith { (demand[it] ?: 0) to (cars[it] ?: 0) }
    }

    private fun assertConservation(state: ParkingLoopState, where: String) {
        perColor(state).forEach { (color, sides) ->
            assertEquals(
                "conservation broken for color $color ($where)",
                sides.second,
                sides.first,
            )
        }
    }

    /**
     * Replays the generated witness through the real controller and checks structural invariants
     * at every boundary, independently of the production resolver internals.
     */
    private fun replayChecked(seed: Long, levelIndex: Int): ParkingLoopState {
        val level = generator.generate(seed, levelIndex)
        val controller = ParkingLoopMode().create(level, null)
        var ticks = 0
        for (step in level.witness) {
            val before = controller.state
            when (step) {
                is GameWitnessStep.Action -> {
                    val result = controller.dispatch(step.action)
                    assertTrue(
                        "witness action rejected for seed $seed level $levelIndex: ${step.action} " +
                            "(${result.rejectionCode})",
                        result.accepted,
                    )
                    val after = controller.state
                    // A dispatch relocates exactly one car and touches nothing else.
                    assertEquals("tick must not move on dispatch", before.tick, after.tick)
                    assertEquals("ports unchanged on dispatch", before.ports, after.ports)
                    assertEquals("outcome unchanged on dispatch", before.outcome, after.outcome)
                    assertEquals(before.entrances, after.entrances)
                    assertEquals(before.slotCount, after.slotCount)
                    val removedQueue = before.sourceQueue - after.sourceQueue
                    val addedRing = after.ring.filterNotNull() - before.ring.filterNotNull()
                    assertEquals("one car leaves the queue", 1, removedQueue.size)
                    assertEquals("one car enters the ring", 1, addedRing.size)
                    assertEquals("the same car relocates", removedQueue.single(), addedRing.single())
                    assertConservation(after, "after dispatch for seed $seed level $levelIndex")
                }
                GameWitnessStep.Work -> {
                    val result = controller.step()
                    val after = result.state
                    ticks++
                    assertEquals("one tick per work step", before.tick + 1, after.tick)
                    val slotCount = before.slotCount

                    // Independent expectation: every occupied slot advances exactly one slot.
                    val expectedMoves = before.ring.mapIndexedNotNull { slot, car ->
                        car?.let { ParkingLoopChange.CarMoved(it.id, slot, (slot + 1) % slotCount) }
                    }
                    val moves = result.changes.filterIsInstance<ParkingLoopChange.CarMoved>()
                    assertEquals(
                        "moves must be one per occupied slot in ascending from-slot order " +
                            "for seed $seed level $levelIndex tick $ticks",
                        expectedMoves,
                        moves,
                    )

                    val deliveries = result.changes
                        .filterIsInstance<ParkingLoopChange.CarDelivered>()
                        .sortedBy { it.carId }
                    // Change ordering: every move precedes every delivery.
                    val lastMove = result.changes.indexOfLast { it is ParkingLoopChange.CarMoved }
                    val firstDelivery = result.changes.indexOfFirst {
                        it is ParkingLoopChange.CarDelivered
                    }
                    if (deliveries.isNotEmpty()) {
                        assertTrue(
                            "moves must be reported before deliveries",
                            lastMove < firstDelivery,
                        )
                    }

                    // Reconstruct the post-move ring from the pre-state.
                    val postMove = MutableList<ParkingLoopCar?>(slotCount) { null }
                    before.ring.forEachIndexed { slot, car ->
                        if (car != null) postMove[(slot + 1) % slotCount] = car
                    }
                    val deliveredSlots = mutableSetOf<Int>()
                    val deliveredPorts = HashMap<String, Int>()
                    var expectedDeliveries = 0
                    for (delivery in deliveries) {
                        val port = before.ports.first { it.id == delivery.portId }
                        if (expectedDeliveries == 0) {
                            // First pass only.
                        }
                        // Every delivery is against the slot where the port stands.
                        assertEquals(
                            "delivery slot must be the port slot for seed $seed level $levelIndex",
                            port.slot,
                            delivery.slot,
                        )
                        assertTrue(
                            "delivered car must be a colour match of its port for seed $seed level " +
                                "$levelIndex: ${delivery.carId}",
                            delivery.carColor == port.color,
                        )
                        // The car really was standing on that slot after the advance.
                        val arrived = postMove[port.slot]
                        assertTrue(
                            "delivered car ${delivery.carId} was not on the port slot after the " +
                                "advance for seed $seed level $levelIndex",
                            arrived != null && arrived.id == delivery.carId,
                        )
                        assertTrue(
                            "a slot is drained by at most one delivery per tick",
                            deliveredSlots.add(port.slot),
                        )
                        // Every delivery consumes one unit of demand of the matching port.
                        deliveredPorts[port.id] = (deliveredPorts[port.id] ?: 0) + 1
                    }

                    // Apply the expectation of consumption to the post-move ring.
                    var expectedRing = postMove.toMutableList()
                    before.ports.forEachIndexed { index, port ->
                        val consumedCount = deliveries.count { it.portId == port.id }
                        if (consumedCount > 0) {
                            assertTrue(
                                "a port consumes at most one car per tick for seed $seed level " +
                                    "$levelIndex (port ${port.id} consumed $consumedCount)",
                                consumedCount <= 1,
                            )
                            assertTrue(
                                "port demand was exhausted but the port still consumed for seed " +
                                    "$seed level $levelIndex",
                                port.remainingDemand >= consumedCount,
                            )
                            expectedRing[port.slot] = null
                        }
                    }
                    assertEquals(
                        "final ring must be the post-move ring minus the delivered cars " +
                            "for seed $seed level $levelIndex tick $ticks",
                        expectedRing.map { it?.id },
                        after.ring.map { it?.id },
                    )
                    val expectedPorts = before.ports.map { port ->
                        val consumed = deliveries.count { it.portId == port.id }
                        port.copy(remainingDemand = port.remainingDemand - consumed)
                    }
                    assertEquals(
                        "port demand must drop by exactly the consumed units",
                        expectedPorts,
                        after.ports,
                    )
                    val deliveredIds = deliveries.map { it.carId }
                    assertEquals(
                        "delivery ids must be distinct within a tick for seed $seed level $levelIndex",
                        deliveredIds.distinct().size,
                        deliveredIds.size,
                    )
                    assertConservation(after, "after tick for seed $seed level $levelIndex")
                    assertNotEquals(
                        "parking_loop never produces a loss",
                        Outcome.LOST,
                        after.outcome,
                    )
                }
            }
        }
        val final = controller.state
        assertEquals("witness must win for seed $seed level $levelIndex", Outcome.WON, final.outcome)
        assertTrue("every port drained", final.ports.all { it.remainingDemand == 0 })
        assertTrue("ring empty", final.ring.all { it == null })
        assertTrue("queue empty", final.sourceQueue.isEmpty())
        return final
    }

    @Test
    fun `witnesses replay through the real rules keeping every structural invariant`() {
        for (seed in seeds) {
            for (levelIndex in 0..5) {
                replayChecked(seed, levelIndex)
            }
        }
    }

    @Test
    fun `every delivered car is delivered exactly once per level`() {
        for (seed in seeds) {
            val level = generator.generate(seed, 2)
            val controller = ParkingLoopMode().create(level, null)
            val delivered = mutableListOf<String>()
            for (step in level.witness) {
                when (step) {
                    is GameWitnessStep.Action -> assertTrue(controller.dispatch(step.action).accepted)
                    GameWitnessStep.Work -> {
                        delivered += controller.step().changes
                            .filterIsInstance<ParkingLoopChange.CarDelivered>()
                            .map { it.carId }
                    }
                }
            }
            val supply = level.initialState.sourceQueue.map { it.id }
            assertEquals("delivery set for seed $seed", supply.sorted(), delivered.sorted())
            assertEquals("deliveries are unique for seed $seed", supply.size, delivered.distinct().size)
        }
    }

    @Test
    fun `restoring at every witness step yields the identical final state`() {
        for (seed in listOf(0L, 1L, -1L, Long.MIN_VALUE, 42L, 2026L)) {
            val level = generator.generate(seed, 1)
            val full = ParkingLoopMode().create(level, null)
            for (step in level.witness) {
                when (step) {
                    is GameWitnessStep.Action -> assertTrue(full.dispatch(step.action).accepted)
                    GameWitnessStep.Work -> full.step()
                }
            }
            assertEquals(Outcome.WON, full.state.outcome)
            for (cut in level.witness.indices) {
                val partial = ParkingLoopMode().create(level, null)
                for (step in level.witness.take(cut)) {
                    when (step) {
                        is GameWitnessStep.Action -> assertTrue(partial.dispatch(step.action).accepted)
                        GameWitnessStep.Work -> partial.step()
                    }
                }
                val snapshot = partial.state
                val resumed = ParkingLoopMode().create(level, snapshot)
                for (step in level.witness.drop(cut)) {
                    when (step) {
                        is GameWitnessStep.Action -> assertTrue(resumed.dispatch(step.action).accepted)
                        GameWitnessStep.Work -> resumed.step()
                    }
                }
                assertEquals(
                    "restoring after $cut witness steps diverged for seed $seed",
                    full.state,
                    resumed.state,
                )
            }
        }
    }

    @Test
    fun `a completely full ring with a port on every slot drains one car per tick in port order`() {
        // slotCount 4 with all four slots occupied and a port on each slot: the full ring
        // rotates, then the ports consume in stable list order, one per tick.
        val car = { id: String, color: Int -> ParkingLoopCar(id, color) }
        val port = { id: String, color: Int, slot: Int, demand: Int ->
            ParkingLoopPort(id, color, slot, demand)
        }
        val state = ParkingLoopState(
            slotCount = 4,
            entrances = listOf(0, 1, 2, 3),
            ports = listOf(
                port("p4", 4, 3, 1),
                port("p1", 1, 0, 1),
                port("p3", 3, 2, 1),
                port("p2", 2, 1, 1),
            ),
            ring = listOf(car("a", 1), car("b", 2), car("c", 3), car("d", 4)),
        )
        val controller = ParkingLoopMode().create(
            com.thedirepack.shittygameapp.core.GameLevel(
                gameId = "parking_loop",
                rulesVersion = 1,
                generatorId = "parking_loop",
                generatorVersion = 1,
                seed = 0L,
                levelIndex = 0,
                initialState = state,
                witness = emptyList(),
            ),
            null,
        )
        // Tick 1: a(0)->1, b(1)->2, c(2)->3, d(3)->0. Port list order is p4,p1,p3,p2, so
        // p4 stands on slot 3 which now holds c: c is delivered first, not in slot order.
        val first = controller.step()
        assertEquals(
            listOf(
                ParkingLoopChange.CarMoved("a", 0, 1),
                ParkingLoopChange.CarMoved("b", 1, 2),
                ParkingLoopChange.CarMoved("c", 2, 3),
                ParkingLoopChange.CarMoved("d", 3, 0),
                ParkingLoopChange.CarDelivered("c", 3, "p4", 3, 3),
            ),
            first.changes,
        )
        assertEquals(listOf("d", "a", "b", null), first.state.ring.map { it?.id })
        assertEquals(Outcome.RUNNING, first.state.outcome)
        assertConservation(first.state, "full ring tick 1")

        val second = controller.step() // d reaches slot 1 (p2), a reaches 2 (p3)
        assertEquals(
            listOf(
                ParkingLoopChange.CarMoved("d", 0, 1),
                ParkingLoopChange.CarMoved("a", 1, 2),
                ParkingLoopChange.CarMoved("b", 2, 3),
                ParkingLoopChange.CarDelivered("d", 4, "p2", 2, 1),
                ParkingLoopChange.CarDelivered("a", 1, "p3", 1, 2),
            ),
            second.changes,
        )
        val third = controller.step() // b reaches slot 3 (p4, exhausted), then slot 0 (p1)
        val thirdDeliveries = third.changes.filterIsInstance<ParkingLoopChange.CarDelivered>()
        assertEquals(listOf("p1"), thirdDeliveries.map { it.portId })
        assertEquals(Outcome.RUNNING, third.state.outcome)
        assertConservation(third.state, "full ring tick 3")

        // b wraps from slot 3 to slot 0 where p1 stands: delivered next tick.
        val fourth = controller.step()
        val fourthDeliveries = fourth.changes.filterIsInstance<ParkingLoopChange.CarDelivered>()
        assertEquals(listOf("p1"), fourthDeliveries.map { it.portId })
        assertEquals(Outcome.WON, fourth.state.outcome)
    }

    @Test
    fun `a dispatch onto a port slot is never consumed by that port in the same instant`() {
        val state = ParkingLoopState(
            slotCount = 3,
            entrances = listOf(1),
            ports = listOf(ParkingLoopPort("p1", 1, 1, 1)),
            ring = listOf(null, null, null),
            sourceQueue = listOf(ParkingLoopCar("solo", 1)),
        )
        val controller = ParkingLoopMode().create(
            com.thedirepack.shittygameapp.core.GameLevel(
                gameId = "parking_loop",
                rulesVersion = 1,
                generatorId = "parking_loop",
                generatorVersion = 1,
                seed = 4L,
                levelIndex = 0,
                initialState = state,
                witness = emptyList(),
            ),
            null,
        )
        val dispatched = controller.dispatch(ParkingLoopAction.Dispatch("solo", 1))
        assertTrue(dispatched.accepted)
        assertEquals("solo", dispatched.state.ring[1]?.id)
        assertEquals("the port keeps its demand until the car moves onto it", 1, dispatched.state.ports.single().remainingDemand)
        val stepped = controller.step() // solo: 1 -> 2, the port at slot 1 sees an empty slot
        assertTrue(stepped.changes.none { it is ParkingLoopChange.CarDelivered })
        val wrapped = controller.step() // solo: 2 -> 1 lands exactly on the port slot
        assertEquals(
            listOf(ParkingLoopChange.CarDelivered("solo", 1, "p1", 1, 1)),
            wrapped.changes.filterIsInstance<ParkingLoopChange.CarDelivered>(),
        )
        assertEquals(Outcome.WON, wrapped.state.outcome)
    }
}