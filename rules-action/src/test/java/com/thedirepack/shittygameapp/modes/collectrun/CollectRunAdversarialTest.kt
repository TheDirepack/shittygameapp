package com.thedirepack.shittygameapp.modes.collectrun

import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Adversarial collect_run checks: exclusion of the documented floating-point
 * absorption boundaries, blocked-step absorption ordering, fractional continuous
 * movement determinism, growth taking effect on the next step, generator solvability across
 * level indices, and witness-prefix restore.
 *
 * Every expected value below is derived from the engine arithmetic itself
 * (IEEE-754 doubles), not from an external reference.
 */
class CollectRunAdversarialTest {

    // --- absorption threshold floating-point boundaries ----------------------

    /**
     * The shipped defaults give level radii 0.6499999999999999, exactly 1.0 and
     * 1.3499999999999999. The two decimal-named boundaries are therefore one ulp
     * short: a pickup whose engine-computed distance is exactly the double 0.65
     * or 1.35 is rejected, while 1.0 is exact. Distances produced by the shipped
     * generator (cell centers) are 0/1/sqrt(2)/2, so this only binds for
     * fractional positions; the behaviour is still pinned here because it is
     * deterministic on every platform.
     */
    @Test
    fun `documented decimal boundaries 0,65 and 1,35 are one ulp short while 1,0 is exact`() {
        fun absorbed(collected: Int, distance: Double): Boolean {
            val state = CollectRunFixtures.state(
                pickups = List(collected) { CollectRunFixtures.pickup("c$it", 0.5, 0.5, collected = true) } +
                    CollectRunFixtures.pickup("probe", distance, 0.0),
                player = CollectRunFixtures.playerAt(0.0, 0.0),
            )
            return CollectRunRules.collectInRange(state).second.isNotEmpty()
        }

        // Level 1 (0 collected): radius 0.6499999999999999.
        assertTrue(absorbed(0, 0.6499999999999999))
        assertFalse(absorbed(0, 0.65))
        assertFalse(absorbed(0, 1.0))

        // Level 2 (3 collected): radius exactly 1.0.
        assertTrue(absorbed(3, 1.0))
        assertTrue(absorbed(3, 0.9999999999999999))
        assertFalse(absorbed(3, 1.0000000000000002))

        // Level 3 (6 collected): radius 1.3499999999999999.
        assertTrue(absorbed(6, 1.3499999999999999))
        assertFalse(absorbed(6, 1.35))
    }

    @Test
    fun `growth radius matches the documented per-threshold values`() {
        fun radiusOf(collected: Int): Double {
            val state = CollectRunFixtures.state(
                pickups = List(collected) { CollectRunFixtures.pickup("c$it", 0.5, 0.5, collected = true) },
                player = CollectRunFixtures.playerAt(0.0, 0.0),
            )
            return CollectRunRules.absorbRadius(state)
        }
        assertEquals(0.6499999999999999, radiusOf(0), 0.0)
        assertEquals(1.0, radiusOf(3), 0.0)
        assertEquals(1.3499999999999999, radiusOf(6), 0.0)
    }

    @Test
    fun `the squared comparison never accepts a diagonal inside the same radius`() {
        // dx = dy = sqrt(0.5) gives d^2 = 1.0000000000000002 > 1.0 at level 2.
        val c = sqrt(0.5)
        val state = CollectRunFixtures.state(
            pickups = List(3) { CollectRunFixtures.pickup("c$it", 0.5, 0.5, collected = true) } +
                CollectRunFixtures.pickup("diag", c, c),
            player = CollectRunFixtures.playerAt(0.0, 0.0),
        )
        assertFalse(CollectRunRules.collectInRange(state).second.isNotEmpty())
    }

    // --- step composition ----------------------------------------------------

    @Test
    fun `a blocked step still absorbs a pickup at the current position in stable order`() {
        val state = CollectRunFixtures.state(
            pickups = listOf(CollectRunFixtures.pickup("underfoot", 4.5, 2.5)),
            player = CollectRunFixtures.playerAt(4.5, 2.5),
        )
        val controller = CollectRunController(
            levelOf(state),
        )
        assertTrue(controller.dispatch(CollectRunAction.SetIntent(CollectRunDirection.RIGHT)).accepted)

        val stepped = controller.step()

        assertEquals(
            listOf(
                CollectRunChange.Blocked(CollectRunDirection.RIGHT),
                CollectRunChange.PickupCollected("underfoot", 4.5, 2.5, 1, 1),
            ),
            stepped.changes,
        )
        assertEquals(4.5, stepped.state.player.x, 0.0)
        assertEquals(Outcome.WON, stepped.state.outcome)
    }

    @Test
    fun `growth from a pickup raises the absorb radius from the next step on`() {
        // thresholds [1]: the first absorption immediately reaches level 2 (radius 1.0),
        // but the radius is fixed at the start of a step, so a pickup 1.0 away waits one step.
        val near = CollectRunFixtures.pickup("near", 3.0, 2.5)
        val far = CollectRunFixtures.pickup("far", 3.5, 2.5)
        val state = CollectRunFixtures.state(
            pickups = listOf(near, far),
            player = CollectRunFixtures.playerAt(2.5, 2.5),
            growthThresholds = listOf(1),
        )
        val controller = CollectRunController(levelOf(state))

        val stepped = controller.step()

        val events = stepped.changes.filterIsInstance<CollectRunChange.PickupCollected>()
        assertEquals(listOf("near"), events.map { it.pickupId })
        assertEquals(listOf(2), events.map { it.growthLevel })
        assertEquals(Outcome.RUNNING, stepped.state.outcome)

        val next = controller.step()
        val nextEvents = next.changes.filterIsInstance<CollectRunChange.PickupCollected>()
        assertEquals(listOf("far"), nextEvents.map { it.pickupId })
        assertEquals(Outcome.WON, next.state.outcome)
    }

    @Test
    fun `with the shipped thresholds the same second pickup is not absorbed in the same step`() {
        val near = CollectRunFixtures.pickup("near", 3.0, 2.5)
        val far = CollectRunFixtures.pickup("far", 3.5, 2.5)
        val state = CollectRunFixtures.state(pickups = listOf(near, far), player = CollectRunFixtures.playerAt(2.5, 2.5))
        val controller = CollectRunController(levelOf(state))

        val stepped = controller.step()

        assertEquals(listOf("near"), stepped.changes.filterIsInstance<CollectRunChange.PickupCollected>().map { it.pickupId })
        assertFalse(stepped.state.pickups.single { it.id == "far" }.collected)
        assertEquals(Outcome.RUNNING, stepped.state.outcome)
    }

    // --- continuous movement -------------------------------------------------

    @Test
    fun `fractional movement approaches a wall deterministically and then blocks forever`() {
        val state = CollectRunFixtures.state(
            walls = setOf(Cell(3, 2)),
            pickups = listOf(CollectRunFixtures.pickup("p", 0.5, 0.5)),
            player = CollectRunFixtures.playerAt(1.5, 2.5),
            movePerStep = 0.1,
        )
        val controller = CollectRunController(levelOf(state))
        assertTrue(controller.dispatch(CollectRunAction.SetIntent(CollectRunDirection.RIGHT)).accepted)

        val moved = ArrayList<Double>()
        var blockedAt = -1
        repeat(40) { index ->
            val result = controller.step()
            val block = result.changes.filterIsInstance<CollectRunChange.Blocked>().firstOrNull()
            if (block != null) {
                if (blockedAt < 0) blockedAt = index
            } else {
                moved.add(controller.state.player.x)
            }
        }

        assertEquals(11, moved.size)
        assertTrue("blocking must start once the target circle would overlap the wall", blockedAt == 11)
        val resting = controller.state.player.x
        // The last accepted target keeps the body circle clear of the wall cell.
        assertTrue("resting x $resting must stay clear of the wall at x=3", resting < 3.0 - CollectRunRules.PLAYER_BODY_RADIUS)
        assertTrue(resting > 2.5)

        // Identical replay on a fresh controller reproduces the same position.
        val replay = CollectRunController(levelOf(state))
        replay.dispatch(CollectRunAction.SetIntent(CollectRunDirection.RIGHT))
        repeat(40) { replay.step() }
        assertEquals(resting, replay.state.player.x, 0.0)
        assertEquals(controller.state, replay.state)
    }

    @Test
    fun `intent can be changed between steps and only the latest applies`() {
        val state = CollectRunFixtures.state(
            pickups = listOf(CollectRunFixtures.pickup("p", 4.5, 2.5)),
            player = CollectRunFixtures.playerAt(2.5, 2.5),
        )
        val controller = CollectRunController(levelOf(state))
        controller.dispatch(CollectRunAction.SetIntent(CollectRunDirection.RIGHT))
        controller.dispatch(CollectRunAction.SetIntent(CollectRunDirection.DOWN))
        controller.dispatch(CollectRunAction.SetIntent(CollectRunDirection.RIGHT))

        controller.step()
        controller.step()

        assertEquals(4.5, controller.state.player.x, 0.0)
        assertEquals(2.5, controller.state.player.y, 0.0)
    }

    // --- generator solvability ----------------------------------------------

    @Test
    fun `generated levels across level indices are deterministic reachable and witness-solvable`() {
        val generator = CollectRunGenerator()
        var levels = 0
        for (seed in 1L..40L) {
            for (levelIndex in 0..8) {
                val first = generator.generate(seed, levelIndex)
                val second = generator.generate(seed, levelIndex)
                assertEquals("seed=$seed index=$levelIndex", first, second)

                val state = first.initialState
                val reachable = CollectRunPathing.reachable(
                    state.width,
                    state.height,
                    state.walls,
                    CollectRunRules.cellOf(state.player.x, state.player.y),
                )
                assertTrue("seed=$seed index=$levelIndex must place pickups", state.pickups.isNotEmpty())
                for (pickup in state.pickups) {
                    val cell = CollectRunRules.cellOf(pickup.x, pickup.y)
                    assertTrue("pickup ${pickup.id} on a wall", cell !in state.walls)
                    assertTrue("pickup ${pickup.id} unreachable", cell in reachable)
                }

                val controller = CollectRunMode().create(first)
                for (step in first.witness) {
                    when (step) {
                        is GameWitnessStep.Action -> assertTrue(
                            "seed=$seed index=$levelIndex rejected ${step.action}",
                            controller.dispatch(step.action).accepted,
                        )
                        GameWitnessStep.Work -> controller.step()
                    }
                }
                assertEquals("seed=$seed index=$levelIndex", Outcome.WON, controller.state.outcome)
                assertTrue(controller.state.pickups.all { it.collected })
                levels++
            }
        }
        assertEquals(360, levels)
    }

    // --- restore -------------------------------------------------------------

    @Test
    fun `restoring at every sampled witness prefix reproduces the remaining trajectory`() {
        val generator = CollectRunGenerator()
        val mode = CollectRunMode()
        for (seed in listOf(555L, 91L, 7L)) {
            for (levelIndex in listOf(2, 5)) {
                val level = generator.generate(seed, levelIndex)

                val reference = mode.create(level) as CollectRunController
                val referenceTrace = ArrayList<CollectRunState>()
                val referenceChanges = ArrayList<List<CollectRunChange>>()
                for (step in level.witness) {
                    when (step) {
                        is GameWitnessStep.Action -> reference.dispatch(step.action)
                        GameWitnessStep.Work -> {
                            referenceChanges.add(reference.step().changes)
                            referenceTrace.add(reference.state)
                        }
                    }
                }
                assertEquals(Outcome.WON, reference.state.outcome)

                val size = level.witness.size
                val prefixes = linkedSetOf(0, 1, 2, size / 4, size / 2, (3 * size) / 4, size - 2, size - 1, size)
                for (prefix in prefixes) {
                    val partial = mode.create(level) as CollectRunController
                    for (step in level.witness.take(prefix)) {
                        when (step) {
                            is GameWitnessStep.Action -> partial.dispatch(step.action)
                            GameWitnessStep.Work -> partial.step()
                        }
                    }
                    val snapshot = partial.state

                    val restored = mode.create(level, snapshot) as CollectRunController
                    assertEquals("seed=$seed index=$levelIndex prefix=$prefix", snapshot, restored.state)

                    val tailChanges = ArrayList<CollectRunChange>()
                    for (step in level.witness.drop(prefix)) {
                        when (step) {
                            is GameWitnessStep.Action -> restored.dispatch(step.action)
                            GameWitnessStep.Work -> tailChanges += restored.step().changes
                        }
                    }
                    val expectedTail = referenceChanges.takeLast(
                        level.witness.drop(prefix).count { it == GameWitnessStep.Work },
                    ).flatten()
                    assertEquals("seed=$seed index=$levelIndex prefix=$prefix", expectedTail, tailChanges)
                    assertEquals("seed=$seed index=$levelIndex prefix=$prefix", reference.state, restored.state)
                }
            }
        }
    }

    private fun levelOf(state: CollectRunState) = com.thedirepack.shittygameapp.core.GameLevel<CollectRunState, CollectRunAction>(
        gameId = CollectRunMode.GAME_ID,
        rulesVersion = CollectRunMode.RULES_VERSION,
        generatorId = "collect_run",
        generatorVersion = 1,
        seed = 42L,
        levelIndex = 0,
        initialState = state,
        witness = emptyList(),
    )
}
