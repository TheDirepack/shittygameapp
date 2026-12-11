package com.thedirepack.shittygameapp.modes.cargosort

import com.thedirepack.shittygameapp.core.GameActionResult
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CargoSortControllerTest {

    // ---------------------------------------------------------------- fixtures
    // All fixtures satisfy the per-color conservation invariant:
    // queued + in-flight == remaining receiver demand for every color.

    /** Loop 6, batch cap 2, one source with a mixed queue, two receivers. Fully hand-traced. */
    private fun fixtureA(): CargoSortState = CargoSortState(
        loopSize = 6,
        maxBatchSize = 2,
        loop = List(6) { null },
        sources = listOf(CargoSortSource(id = "source-1", entranceSlot = 0, queue = listOf(1, 1, 2))),
        receivers = listOf(
            CargoSortReceiver(id = "receiver-1", slot = 3, color = 1, demand = 2),
            CargoSortReceiver(id = "receiver-2", slot = 4, color = 2, demand = 1),
        ),
    )

    /** Loop 4, batch cap 2, four boxes of one color, receiver mid-loop. Blocking and retry. */
    private fun fixtureE(): CargoSortState = CargoSortState(
        loopSize = 4,
        maxBatchSize = 2,
        loop = List(4) { null },
        sources = listOf(CargoSortSource(id = "source-1", entranceSlot = 0, queue = listOf(1, 1, 1, 1))),
        receivers = listOf(CargoSortReceiver(id = "receiver-1", slot = 2, color = 1, demand = 4)),
    )

    /** Hand-built mid-game state with a completely full, rotating ring. */
    private fun fixtureF(): CargoSortState = CargoSortState(
        loopSize = 4,
        maxBatchSize = 2,
        loop = listOf(
            CargoSortBox("box-1", color = 2),
            CargoSortBox("box-2", color = 2),
            CargoSortBox("box-3", color = 1),
            CargoSortBox("box-4", color = 2),
        ),
        sources = listOf(
            CargoSortSource(id = "source-1", entranceSlot = 0, queue = emptyList()),
            CargoSortSource(id = "source-2", entranceSlot = 1, queue = emptyList()),
        ),
        receivers = listOf(
            CargoSortReceiver(id = "receiver-1", slot = 2, color = 1, demand = 1),
            CargoSortReceiver(id = "receiver-2", slot = 3, color = 2, demand = 3),
        ),
        nextBoxId = 4,
        tick = 7,
    )

    /** Two same-color receivers: proves queue-front-first placement and the per-receiver demand guard. */
    private fun fixtureG(): CargoSortState = CargoSortState(
        loopSize = 6,
        maxBatchSize = 2,
        loop = List(6) { null },
        sources = listOf(CargoSortSource(id = "source-1", entranceSlot = 0, queue = listOf(1, 1))),
        receivers = listOf(
            CargoSortReceiver(id = "receiver-1", slot = 3, color = 1, demand = 1),
            CargoSortReceiver(id = "receiver-2", slot = 4, color = 1, demand = 1),
        ),
    )

    /** Receiver sitting inside the loading zone behind the entrance. */
    private fun fixtureH(): CargoSortState = CargoSortState(
        loopSize = 6,
        maxBatchSize = 2,
        loop = List(6) { null },
        sources = listOf(CargoSortSource(id = "source-1", entranceSlot = 0, queue = listOf(1, 1))),
        receivers = listOf(CargoSortReceiver(id = "receiver-1", slot = 5, color = 1, demand = 2)),
    )

    /** One drained source and one loaded source. */
    private fun fixtureI(): CargoSortState = CargoSortState(
        loopSize = 6,
        maxBatchSize = 2,
        loop = List(6) { null },
        sources = listOf(
            CargoSortSource(id = "source-1", entranceSlot = 0, queue = emptyList()),
            CargoSortSource(id = "source-2", entranceSlot = 2, queue = listOf(1)),
        ),
        receivers = listOf(CargoSortReceiver(id = "receiver-1", slot = 3, color = 1, demand = 1)),
    )

    private fun levelOf(
        state: CargoSortState,
        seed: Long = 0L,
        levelIndex: Int = 0,
    ): GameLevel<CargoSortState, CargoSortAction> = GameLevel(
        gameId = "cargo_sort",
        rulesVersion = 1,
        generatorId = "cargo_sort",
        generatorVersion = 1,
        seed = seed,
        levelIndex = levelIndex,
        initialState = state,
        witness = emptyList(),
    )

    private val mode = CargoSortMode()

    private fun controllerOf(state: CargoSortState): CargoSortController =
        mode.create(levelOf(state), null) as CargoSortController

    private fun release(controller: CargoSortController, sourceId: String): GameActionResult<CargoSortState> =
        controller.dispatch(CargoSortAction.Release(sourceId))

    // ------------------------------------------------------------------- mode

    @Test
    fun `mode exposes stable identity and passes restored state through`() {
        assertEquals("cargo_sort", mode.id)
        assertEquals(1, mode.rulesVersion)
        val state = fixtureA()
        val fresh = mode.create(levelOf(state), null)
        assertEquals(state, fresh.state)
        assertEquals(state, fresh.level.initialState)
        val restored = mode.create(levelOf(state), state)
        assertEquals(state, restored.state)
    }

    // ----------------------------------------------------------- release rules

    @Test
    fun `release places the front same-color batch with the queue front at the entrance`() {
        val controller = controllerOf(fixtureA())
        val result = release(controller, "source-1")
        assertTrue(result.accepted)
        // Batch [1, 1]: queue front at the entrance slot 0, second box one slot behind it.
        assertEquals(listOf(1, 0, 0, 0, 0, 1), result.state.loopOccupancy)
        assertEquals(listOf("box-1" to 1, "box-2" to 1), result.state.loopOccupancyBoxIds())
        assertEquals(listOf(2), result.state.sources.single().queue)
        assertEquals(2, result.state.nextBoxId)
        assertEquals(0L, result.state.tick)
        assertEquals(Outcome.RUNNING, result.state.outcome)
        CargoSortTestSupport.assertConservation(result.state, "after first release")
    }

    @Test
    fun `batch helpers follow front-run and cap semantics`() {
        assertEquals(listOf(1, 1), CargoSortRules.nextBatch(listOf(1, 1, 2), 2))
        assertEquals(listOf(2), CargoSortRules.nextBatch(listOf(2, 1, 1), 3))
        assertEquals(listOf(1, 1), CargoSortRules.nextBatch(listOf(1, 1), 5))
        assertEquals(emptyList<Int>(), CargoSortRules.nextBatch(emptyList(), 2))
        assertEquals(listOf(0, 5), CargoSortRules.batchTargetSlots(0, 2, 6))
        assertEquals(listOf(2, 1, 0), CargoSortRules.batchTargetSlots(2, 3, 6))
        assertEquals(listOf(0, 5, 4, 3, 2, 1), CargoSortRules.batchTargetSlots(0, 6, 6))
    }

    @Test
    fun `release rejections are reported without any mutation`() {
        // Unknown source.
        val unknownController = controllerOf(fixtureI())
        val beforeUnknown = unknownController.state
        val unknown = release(unknownController, "ghost")
        assertEquals(false, unknown.accepted)
        assertEquals(CargoSortRejection.UNKNOWN_SOURCE, unknown.rejectionCode)
        assertEquals(beforeUnknown, unknown.state)

        // Empty source queue.
        val empty = release(unknownController, "source-1")
        assertEquals(false, empty.accepted)
        assertEquals(CargoSortRejection.EMPTY_SOURCE, empty.rejectionCode)
        assertEquals(beforeUnknown, empty.state)

        // Occupied loading zone.
        val blockedController = controllerOf(fixtureE())
        assertTrue(release(blockedController, "source-1").accepted)
        val afterFirstRelease = blockedController.state
        val blocked = release(blockedController, "source-1")
        assertEquals(false, blocked.accepted)
        assertEquals(CargoSortRejection.ENTRANCE_BLOCKED, blocked.rejectionCode)
        assertEquals(afterFirstRelease, blocked.state)
    }

    @Test
    fun `receiver slots inside the loading zone structurally block releases`() {
        val controller = controllerOf(fixtureH())
        repeat(2) {
            val before = controller.state
            val result = release(controller, "source-1")
            assertEquals(false, result.accepted)
            assertEquals(CargoSortRejection.RECEIVER_SLOT_BLOCKED, result.rejectionCode)
            assertEquals("receiver-slot rejection must not mutate", before, result.state)
            // Time passing does not help: the batch never changes shape.
            controller.step()
        }
        assertEquals(2L, controller.state.tick)
        assertEquals(listOf(1, 1), controller.state.sources.single().queue)
        assertEquals("nothing entered the loop", 0, controller.state.nextBoxId)
    }

    @Test
    fun `entrance occupancy clears after the batch rotates forward`() {
        val controller = controllerOf(fixtureE())
        assertTrue(release(controller, "source-1").accepted)
        assertEquals(listOf(1, 0, 0, 1), controller.state.loopOccupancy)
        controller.step()
        // Slot 0 is occupied again by the box that wrapped behind.
        assertEquals(CargoSortRejection.ENTRANCE_BLOCKED, release(controller, "source-1").rejectionCode)
        val afterStep2 = controller.step()
        // The first box arrived at receiver-1 and was consumed; slot 2 is empty again.
        assertEquals(listOf(0, 1, 0, 0), afterStep2.state.loopOccupancy)
        assertTrue("release succeeds once the zone is clear", release(controller, "source-1").accepted)
        assertEquals(listOf(1, 1, 0, 1), controller.state.loopOccupancy)
        assertEquals(emptyList<Int>(), controller.state.sources.single().queue)
        assertEquals("ids stay unique across batches", 4, controller.state.nextBoxId)
        assertEquals(
            "delivered ids never return and on-loop ids stay unique",
            setOf("box-2", "box-3", "box-4"),
            controller.state.loop.mapNotNull { it?.id }.toSet(),
        )
    }

    @Test
    fun `rejection order is deterministic`() {
        // Finished beats everything.
        val finishedController = controllerOf(fixtureA())
        playFixtureAToWin(finishedController)
        val finishedState = finishedController.state
        val finishedUnknown = release(finishedController, "ghost")
        assertEquals(CargoSortRejection.GAME_FINISHED, finishedUnknown.rejectionCode)
        val finishedKnown = release(finishedController, "source-1")
        assertEquals(CargoSortRejection.GAME_FINISHED, finishedKnown.rejectionCode)
        assertEquals(finishedState, finishedKnown.state)

        // Unknown source beats empty source (lookup precedes batch computation).
        val runningController = controllerOf(fixtureI())
        assertEquals(CargoSortRejection.UNKNOWN_SOURCE, release(runningController, "ghost").rejectionCode)
        assertEquals(CargoSortRejection.EMPTY_SOURCE, release(runningController, "source-1").rejectionCode)
    }

    // -------------------------------------------------------------- step rules

    @Test
    fun `step rotates every box one slot forward and delivers on arrival`() {
        val controller = controllerOf(fixtureA())
        release(controller, "source-1")
        val step1 = controller.step()
        assertEquals(listOf(1, 1, 0, 0, 0, 0), step1.state.loopOccupancy)
        assertEquals(1L, step1.state.tick)
        val step2 = controller.step()
        assertEquals(listOf(0, 1, 1, 0, 0, 0), step2.state.loopOccupancy)
        val step3 = controller.step()
        // The front box arrived at receiver-1 (slot 3) and was consumed in the same tick.
        assertEquals(listOf(0, 0, 1, 0, 0, 0), step3.state.loopOccupancy)
        assertEquals(1, step3.state.receivers.first { it.id == "receiver-1" }.delivered)
        assertEquals(3L, step3.state.tick)
    }

    @Test
    fun `a full ring rotates synchronously and nothing is lost`() {
        val controller = controllerOf(fixtureF())
        assertEquals(7L, controller.state.tick)
        val step = controller.step()
        assertEquals(listOf(2, 2, 2, 1), step.state.loopOccupancy)
        // Every box rotated; the arrivals at both receivers mismatch, so nothing is consumed.
        assertEquals(
            listOf<CargoSortChange>(
                CargoSortChange.Moved(fromSlot = 0, toSlot = 1, color = 2),
                CargoSortChange.Moved(fromSlot = 1, toSlot = 2, color = 2),
                CargoSortChange.Moved(fromSlot = 2, toSlot = 3, color = 1),
                CargoSortChange.Moved(fromSlot = 3, toSlot = 0, color = 2),
            ),
            step.changes,
        )
        assertEquals(8L, step.state.tick)
        assertEquals("a full but moving loop is not a failure", Outcome.RUNNING, step.state.outcome)
        assertEquals("box identity is preserved by the transport", fixtureF().loop.sortedBy { it!!.id }, step.state.loop.sortedBy { it!!.id })
        CargoSortTestSupport.assertConservation(step.state, "full ring rotation")
    }

    @Test
    fun `full ring keeps rotating and winning never turns into a loss`() {
        val controller = controllerOf(fixtureF())
        var last = controller.state
        for (i in 1..7) {
            last = controller.step().state
            CargoSortTestSupport.assertConservation(last, "fixture F step $i")
            assertNotEquals("cargo_sort never loses", Outcome.LOST, last.outcome)
        }
        assertEquals("the ring drains to a win", Outcome.WON, last.outcome)
        assertTrue(last.loop.all { it == null })
        assertTrue(last.sources.all { it.queue.isEmpty() })
        assertTrue(last.receivers.all { it.delivered == it.demand })
    }

    @Test
    fun `moved records precede delivered records in stable order`() {
        val controller = controllerOf(fixtureE())
        release(controller, "source-1")
        val step1 = controller.step()
        assertEquals(
            listOf<CargoSortChange>(
                CargoSortChange.Moved(fromSlot = 0, toSlot = 1, color = 1),
                CargoSortChange.Moved(fromSlot = 3, toSlot = 0, color = 1),
            ),
            step1.changes,
        )
        val step2 = controller.step()
        assertEquals(
            listOf<CargoSortChange>(
                CargoSortChange.Moved(fromSlot = 0, toSlot = 1, color = 1),
                CargoSortChange.Moved(fromSlot = 1, toSlot = 2, color = 1),
                CargoSortChange.Delivered(receiverId = "receiver-1", color = 1),
            ),
            step2.changes,
        )
    }

    @Test
    fun `an empty loop step advances the tick without changes`() {
        val controller = controllerOf(fixtureA())
        val step = controller.step()
        assertEquals(emptyList<CargoSortChange>(), step.changes)
        assertEquals(1L, step.state.tick)
        assertEquals(fixtureA().copy(tick = 1L), step.state)
    }

    @Test
    fun `cargo is delivered exactly once and never re-delivered`() {
        val controller = controllerOf(fixtureE())
        release(controller, "source-1")
        controller.step()
        val firstDelivery = controller.step()
        assertEquals(1, firstDelivery.state.receivers.single().delivered)
        assertTrue(
            "the delivered box left the loop and cannot be delivered again",
            controller.state.loop.none { it?.id == "box-1" },
        )
        // Release the second batch now that the zone cleared, then drain.
        assertTrue(release(controller, "source-1").accepted)
        val deliveries = mutableListOf<CargoSortChange.Delivered>()
        var guard = 0
        while (controller.state.outcome == Outcome.RUNNING && guard++ < 64) {
            controller.step().changes.forEach { change ->
                if (change is CargoSortChange.Delivered) deliveries += change
            }
        }
        // Three further boxes, one delivery each; the first was consumed before the release.
        assertEquals(3, deliveries.size)
        assertTrue(deliveries.all { it.receiverId == "receiver-1" && it.color == 1 })
        assertEquals(Outcome.WON, controller.state.outcome)
    }

    @Test
    fun `queue-front box is placed to arrive first at same-color receivers`() {
        val controller = controllerOf(fixtureG())
        assertTrue(release(controller, "source-1").accepted)
        val deliveredAt = mutableListOf<Pair<String, Long>>()
        var guard = 0
        while (controller.state.outcome == Outcome.RUNNING && guard++ < 32) {
            val result = controller.step()
            result.changes.forEach { change ->
                if (change is CargoSortChange.Delivered) deliveredAt += change.receiverId to result.state.tick
            }
        }
        assertEquals(Outcome.WON, controller.state.outcome)
        // FIFO placement: the front box reaches receiver-1 at tick 3; the second box finds
        // receiver-1's demand exhausted and continues to receiver-2, arriving at tick 5.
        assertEquals(listOf("receiver-1" to 3L, "receiver-2" to 5L), deliveredAt)
    }

    // -------------------------------------------------------- conservation etc

    @Test
    fun `conservation and capacity hold after every accepted action and tick`() {
        val controller = controllerOf(fixtureE())
        CargoSortTestSupport.assertConservation(controller.state, "initial")
        var guard = 0
        release(controller, "source-1")
        while (controller.state.outcome == Outcome.RUNNING && guard++ < 64) {
            val before = controller.state
            if (before.sources.single().queue.isNotEmpty()) {
                val result = release(controller, "source-1")
                if (result.accepted) CargoSortTestSupport.assertConservation(result.state, "after release")
            }
            val stepped = controller.step()
            CargoSortTestSupport.assertConservation(stepped.state, "after tick ${stepped.state.tick}")
            assertEquals("loop capacity is fixed", before.loopSize, stepped.state.loop.size)
        }
        assertEquals(Outcome.WON, controller.state.outcome)
    }

    // --------------------------------------------------------------- terminals

    @Test
    fun `reaching the win flips the outcome exactly when the last box is delivered`() {
        val controller = controllerOf(fixtureA())
        playFixtureAToWin(controller)
        assertEquals(Outcome.WON, controller.state.outcome)
        assertEquals(8L, controller.state.tick)
        assertTrue(controller.state.loop.all { it == null })
        assertTrue(controller.state.sources.single().queue.isEmpty())
        assertEquals(2, controller.state.receivers.first { it.id == "receiver-1" }.delivered)
        assertEquals(1, controller.state.receivers.first { it.id == "receiver-2" }.delivered)
    }

    @Test
    fun `terminal states reject dispatch and step without mutation`() {
        val controller = controllerOf(fixtureA())
        playFixtureAToWin(controller)
        val won = controller.state
        val dispatch = release(controller, "source-1")
        assertEquals(false, dispatch.accepted)
        assertEquals(CargoSortRejection.GAME_FINISHED, dispatch.rejectionCode)
        assertEquals(won, dispatch.state)
        val step = controller.step()
        assertEquals(won, step.state)
        assertEquals(emptyList<CargoSortChange>(), step.changes)
        assertEquals(won, controller.state)
    }

    // ----------------------------------------------------------------- restore

    @Test
    fun `restore resumes an interrupted run exactly`() {
        val original = controllerOf(fixtureE())
        release(original, "source-1")
        original.step()
        // First blocked attempt: rejected identically on both runs below.
        release(original, "source-1")
        original.step()
        val snapshot = original.state

        val resumed = mode.create(levelOf(snapshot, seed = 11L, levelIndex = 4), snapshot) as CargoSortController
        assertEquals(snapshot, resumed.state)

        // Same operation sequence on both: release (now accepted), then drain.
        assertTrue(release(original, "source-1").accepted)
        assertTrue(release(resumed, "source-1").accepted)
        var guard = 0
        while (original.state.outcome == Outcome.RUNNING && guard++ < 64) {
            val originalStep = original.step()
            val resumedStep = resumed.step()
            assertEquals(originalStep, resumedStep)
        }
        assertEquals(original.state, resumed.state)
        assertEquals(Outcome.WON, resumed.state.outcome)
    }

    @Test
    fun `restore preserves a terminal outcome without recomputation`() {
        // GameLevel initial states must be RUNNING, so the won state arrives as a restore
        // of the same level's structure — exactly how a saved finished game resumes.
        val level = levelOf(fixtureA())
        val finished = controllerOf(fixtureA())
        playFixtureAToWin(finished)
        val wonState = finished.state
        assertEquals(Outcome.WON, wonState.outcome)
        val restored = mode.create(level, wonState) as CargoSortController
        assertEquals(Outcome.WON, restored.state.outcome)
        assertEquals(wonState, restored.state)
        val dispatch = release(restored, "source-1")
        assertEquals(CargoSortRejection.GAME_FINISHED, dispatch.rejectionCode)
        val step = restored.step()
        assertEquals(wonState, step.state)
        assertEquals(emptyList<CargoSortChange>(), step.changes)
    }

    @Test
    fun `restore rejects states that do not belong to the level structure`() {
        val initial = fixtureA()
        // Same shape but a different loop size.
        val wider = CargoSortState(
            loopSize = 7,
            maxBatchSize = 2,
            loop = List(7) { null },
            sources = listOf(CargoSortSource(id = "source-1", entranceSlot = 0, queue = listOf(1, 1, 2))),
            receivers = listOf(
                CargoSortReceiver(id = "receiver-1", slot = 3, color = 1, demand = 2),
                CargoSortReceiver(id = "receiver-2", slot = 4, color = 2, demand = 1),
            ),
        )
        assertThrows(IllegalArgumentException::class.java) { mode.create(levelOf(initial), wider) }
        assertThrows(IllegalArgumentException::class.java) {
            mode.create(levelOf(initial), initial.copy(maxBatchSize = 3))
        }
        assertThrows(IllegalArgumentException::class.java) {
            mode.create(
                levelOf(initial),
                initial.copy(
                    sources = listOf(
                        CargoSortSource(id = "source-1", entranceSlot = 1, queue = listOf(1, 1, 2)),
                    ),
                ),
            )
        }
        // Delivered count compensates the demand change so the state itself stays valid.
        assertThrows(IllegalArgumentException::class.java) {
            mode.create(
                levelOf(initial),
                initial.copy(
                    receivers = listOf(
                        CargoSortReceiver(id = "receiver-1", slot = 3, color = 1, demand = 3, delivered = 1),
                        CargoSortReceiver(id = "receiver-2", slot = 4, color = 2, demand = 1),
                    ),
                ),
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            mode.create(
                levelOf(initial),
                initial.copy(
                    receivers = listOf(
                        CargoSortReceiver(id = "receiver-9", slot = 3, color = 1, demand = 2),
                        CargoSortReceiver(id = "receiver-2", slot = 4, color = 2, demand = 1),
                    ),
                ),
            )
        }
    }

    @Test
    fun `restored mid-run states keep tick, boxes, and queue positions`() {
        val controller = controllerOf(fixtureA())
        release(controller, "source-1")
        controller.step()
        val snapshot = controller.state
        assertEquals(1L, snapshot.tick)
        val restored = mode.create(levelOf(snapshot), snapshot) as CargoSortController
        assertEquals(snapshot, restored.state)
        assertEquals(listOf(1, 1, 0, 0, 0, 0), restored.state.loopOccupancy)
        restored.step()
        assertEquals(
            "tick continues from the restored value",
            snapshot.tick + 1,
            restored.state.tick,
        )
    }

    // ----------------------------------------------------------- witness shape

    @Test
    fun `witness steps replay through the real controller`() {
        // A hand-written witness for fixture E: release, step past the block, release again, drain.
        val state = fixtureE()
        val witness: List<GameWitnessStep<CargoSortAction>> = listOf(
            GameWitnessStep.Action(CargoSortAction.Release("source-1")),
            GameWitnessStep.Work,
            GameWitnessStep.Work,
            GameWitnessStep.Action(CargoSortAction.Release("source-1")),
            GameWitnessStep.Work,
            GameWitnessStep.Work,
            GameWitnessStep.Work,
        )
        val level = GameLevel(
            gameId = "cargo_sort",
            rulesVersion = 1,
            generatorId = "cargo_sort",
            generatorVersion = 1,
            seed = 3L,
            levelIndex = 1,
            initialState = state,
            witness = witness,
        )
        assertEquals(Outcome.WON, CargoSortTestSupport.replay(level))
    }

    // ---------------------------------------------------------------- helpers

    private fun playFixtureAToWin(controller: CargoSortController) {
        assertTrue(release(controller, "source-1").accepted)
        // Drain the first batch completely, then release the remaining box.
        var guard = 0
        while (controller.state.loop.any { it != null } &&
            controller.state.outcome == Outcome.RUNNING &&
            guard++ < 16
        ) {
            controller.step()
        }
        assertTrue(release(controller, "source-1").accepted)
        guard = 0
        while (controller.state.outcome == Outcome.RUNNING && guard++ < 16) controller.step()
    }

    private fun CargoSortState.loopOccupancyBoxIds(): List<Pair<String, Int>> =
        loop.filterNotNull().sortedBy { it.id }.map { it.id to it.color }
}
