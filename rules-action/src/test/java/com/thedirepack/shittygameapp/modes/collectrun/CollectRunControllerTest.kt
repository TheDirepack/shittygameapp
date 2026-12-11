package com.thedirepack.shittygameapp.modes.collectrun

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.core.RejectionReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CollectRunControllerTest {

    private fun levelOf(state: CollectRunState) = GameLevel<CollectRunState, CollectRunAction>(
        gameId = "collect_run",
        rulesVersion = 1,
        generatorId = "collect_run",
        generatorVersion = 1,
        seed = 42L,
        levelIndex = 0,
        initialState = state,
        witness = emptyList(),
    )

    private fun controllerOf(state: CollectRunState): CollectRunController =
        CollectRunController(levelOf(state))

    @Test
    fun `dispatch SetIntent records intent without moving the collector`() {
        val controller = controllerOf(CollectRunFixtures.simpleState())

        val result = controller.dispatch(CollectRunAction.SetIntent(CollectRunDirection.RIGHT))

        assertTrue(result.accepted)
        assertEquals(CollectRunDirection.RIGHT, result.state.player.intent)
        assertEquals(2.5, result.state.player.x, 0.0)
        assertEquals(2.5, result.state.player.y, 0.0)
        assertEquals(0L, result.state.tick)
    }

    @Test
    fun `dispatch of intent NONE pauses without moving on step but still advances tick`() {
        val controller = controllerOf(CollectRunFixtures.simpleState())
        controller.dispatch(CollectRunAction.SetIntent(CollectRunDirection.RIGHT))
        controller.dispatch(CollectRunAction.SetIntent(CollectRunDirection.NONE))

        val stepped = controller.step()

        assertEquals(1L, stepped.state.tick)
        assertEquals(2.5, stepped.state.player.x, 0.0)
        assertTrue(stepped.changes.isEmpty())
    }

    @Test
    fun `step moves the collector exactly one cell along the intent`() {
        val controller = controllerOf(CollectRunFixtures.simpleState())
        controller.dispatch(CollectRunAction.SetIntent(CollectRunDirection.RIGHT))

        val stepped = controller.step()

        assertEquals(3.5, stepped.state.player.x, 0.0)
        assertEquals(2.5, stepped.state.player.y, 0.0)
        assertEquals(
            listOf(CollectRunChange.Moved(2.5, 2.5, 3.5, 2.5)),
            stepped.changes,
        )
    }

    @Test
    fun `wall blocks movement and reports Blocked without moving or collecting`() {
        val state = CollectRunFixtures.state(
            walls = setOf(Cell(3, 2)),
            pickups = listOf(CollectRunFixtures.pickup("p1", 4.5, 2.5)),
        )
        val controller = controllerOf(state)
        controller.dispatch(CollectRunAction.SetIntent(CollectRunDirection.RIGHT))

        val stepped = controller.step()

        assertEquals(2.5, stepped.state.player.x, 0.0)
        assertEquals(listOf(CollectRunChange.Blocked(CollectRunDirection.RIGHT)), stepped.changes)
        assertFalse(stepped.state.pickups.single().collected)
    }

    @Test
    fun `board boundary blocks movement`() {
        val state = CollectRunFixtures.state(
            pickups = listOf(CollectRunFixtures.pickup("p1", 0.5, 0.5)),
            player = CollectRunFixtures.playerAt(0.5, 2.5),
        )
        val controller = controllerOf(state)
        controller.dispatch(CollectRunAction.SetIntent(CollectRunDirection.LEFT))

        val stepped = controller.step()

        assertEquals(0.5, stepped.state.player.x, 0.0)
        assertEquals(listOf(CollectRunChange.Blocked(CollectRunDirection.LEFT)), stepped.changes)
    }

    @Test
    fun `step absorbs a pickup entered by the collector and keeps stable change order`() {
        val controller = controllerOf(CollectRunFixtures.simpleState())
        controller.dispatch(CollectRunAction.SetIntent(CollectRunDirection.RIGHT))

        controller.step() // 3.5 — not yet in range (distance 1.0 > 0.65)
        val second = controller.step() // 4.5 — collects p1

        assertEquals(1, second.state.pickups.count { it.collected })
        val collected = second.changes.filterIsInstance<CollectRunChange.PickupCollected>()
        assertEquals(1, collected.size)
        assertEquals("p1", collected.single().pickupId)
        assertEquals(1, collected.single().collected)
        assertEquals(1, collected.single().growthLevel)
    }

    @Test
    fun `win is declared exactly when the last pickup is absorbed`() {
        val controller = controllerOf(CollectRunFixtures.simpleState())
        controller.dispatch(CollectRunAction.SetIntent(CollectRunDirection.RIGHT))

        controller.step()
        val final = controller.step()

        assertEquals(Outcome.WON, final.state.outcome)
    }

    @Test
    fun `dispatch and step are rejected with unchanged state after the win`() {
        val state = CollectRunFixtures.simpleState()
        val controller = controllerOf(state)
        controller.dispatch(CollectRunAction.SetIntent(CollectRunDirection.RIGHT))
        controller.step()
        val terminal = controller.step().state
        assertEquals(Outcome.WON, terminal.outcome)

        val dispatchAttempt = controller.dispatch(CollectRunAction.SetIntent(CollectRunDirection.LEFT))
        assertFalse(dispatchAttempt.accepted)
        assertEquals(RejectionReason.GAME_FINISHED.name, dispatchAttempt.rejectionCode)
        assertTrue(dispatchAttempt.state === terminal)

        val stepAttempt = controller.step()
        assertEquals(terminal, stepAttempt.state)
        assertTrue(stepAttempt.changes.isEmpty())
    }

    @Test
    fun `rejection after terminal outcome leaves state instance identical`() {
        val controller = controllerOf(CollectRunFixtures.simpleState())
        controller.dispatch(CollectRunAction.SetIntent(CollectRunDirection.RIGHT))
        controller.step()
        val terminal = controller.step().state
        assertEquals(Outcome.WON, terminal.outcome)

        val result = controller.dispatch(CollectRunAction.SetIntent(CollectRunDirection.UP))

        assertFalse(result.accepted)
        assertTrue(result.state === terminal)
    }

    @Test
    fun `growth threshold equality absorbs a pickup exactly one cell away`() {
        // 3 pickups already absorbed -> growth level 2 -> absorb radius exactly 1.0
        val collected = listOf(
            CollectRunFixtures.pickup("p1", 0.5, 0.5, collected = true),
            CollectRunFixtures.pickup("p2", 1.5, 0.5, collected = true),
            CollectRunFixtures.pickup("p3", 2.5, 0.5, collected = true),
        )
        val neighbor = CollectRunFixtures.pickup("p4", 3.5, 2.5)
        val state = CollectRunFixtures.state(
            pickups = collected + neighbor,
            player = CollectRunFixtures.playerAt(2.5, 2.5),
        )
        val controller = controllerOf(state)

        val stepped = controller.step() // intent NONE; absorb only

        val p4 = stepped.state.pickups.single { it.id == "p4" }
        assertTrue("distance exactly 1.0 must be absorbed at level 2", p4.collected)
        val event = stepped.changes.filterIsInstance<CollectRunChange.PickupCollected>().single()
        assertEquals(4, event.collected)
        assertEquals(2, event.growthLevel)
    }

    @Test
    fun `below growth threshold the same distance does not absorb`() {
        val collected = listOf(
            CollectRunFixtures.pickup("p1", 0.5, 0.5, collected = true),
            CollectRunFixtures.pickup("p2", 1.5, 0.5, collected = true),
        )
        val neighbor = CollectRunFixtures.pickup("p4", 3.5, 2.5)
        val state = CollectRunFixtures.state(
            pickups = collected + neighbor,
            player = CollectRunFixtures.playerAt(2.5, 2.5),
        )
        val controller = controllerOf(state)

        val stepped = controller.step()

        assertFalse(stepped.state.pickups.single { it.id == "p4" }.collected)
    }

    @Test
    fun `absorb radius boundary is squared-distance exact`() {
        val state = CollectRunFixtures.state(pickups = listOf(CollectRunFixtures.pickup("p1", 4.5, 2.5)))
        // level 1 absorb radius is 0.6499999999999999; adjacent cell distance is 1.0 -> miss
        assertEquals(0.65, CollectRunRules.absorbRadius(state), 1e-9)
        assertTrue(CollectRunRules.squaredDistance(2.5, 2.5, 3.5, 2.5) > CollectRunRules.absorbRadiusSquared(state))
    }

    @Test
    fun `growth level derivation matches thresholds`() {
        assertEquals(1, CollectRunRules.growthLevel(0, listOf(3, 6)))
        assertEquals(1, CollectRunRules.growthLevel(2, listOf(3, 6)))
        assertEquals(2, CollectRunRules.growthLevel(3, listOf(3, 6)))
        assertEquals(2, CollectRunRules.growthLevel(5, listOf(3, 6)))
        assertEquals(3, CollectRunRules.growthLevel(6, listOf(3, 6)))
        assertEquals(3, CollectRunRules.growthLevel(100, listOf(3, 6)))
    }

    @Test
    fun `two pickups absorbed on the same step are reported in stable list order`() {
        val state = CollectRunFixtures.state(
            pickups = listOf(
                CollectRunFixtures.pickup("first", 2.5, 2.5),
                CollectRunFixtures.pickup("second", 2.4, 2.5),
            ),
            player = CollectRunFixtures.playerAt(2.5, 2.5),
        )
        val controller = controllerOf(state)

        val stepped = controller.step()

        val ids = stepped.changes.filterIsInstance<CollectRunChange.PickupCollected>().map { it.pickupId }
        assertEquals(listOf("first", "second"), ids)
        assertEquals(Outcome.WON, stepped.state.outcome)
    }

    @Test
    fun `win takes precedence and is sticky across further steps and dispatches`() {
        val controller = controllerOf(
            CollectRunFixtures.state(pickups = listOf(CollectRunFixtures.pickup("only", 2.5, 2.5))),
        )
        val stepped = controller.step()
        assertEquals(Outcome.WON, stepped.state.outcome)
        assertEquals(Outcome.WON, controller.state.outcome)
        assertTrue(controller.step().changes.isEmpty())
        assertFalse(controller.dispatch(CollectRunAction.SetIntent(CollectRunDirection.UP)).accepted)
    }
}
