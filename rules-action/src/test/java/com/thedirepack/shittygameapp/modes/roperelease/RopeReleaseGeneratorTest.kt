package com.thedirepack.shittygameapp.modes.roperelease

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RopeReleaseGeneratorTest {

    private val generator = RopeReleaseGenerator()
    private val mode = RopeReleaseMode()

    private fun replay(level: GameLevel<RopeReleaseState, RopeReleaseAction>): RopeReleaseState {
        val controller = mode.create(level)
        for (step in level.witness) {
            when (step) {
                is GameWitnessStep.Action -> {
                    val result = controller.dispatch(step.action)
                    assertTrue("dispatch ${step.action}", result.accepted)
                }
                GameWitnessStep.Work -> controller.step()
            }
        }
        return controller.state
    }

    @Test
    fun `generator identity and level metadata are stable`() {
        assertEquals("rope_release", generator.id)
        assertEquals(1, generator.version)
        for (seed in listOf(0L, 42L, -7L)) {
            for (levelIndex in 0 until 3) {
                val level = generator.generate(seed, levelIndex)
                assertEquals(RopeReleaseMode.GAME_ID, level.gameId)
                assertEquals(RopeReleaseMode.RULES_VERSION, level.rulesVersion)
                assertEquals(generator.id, level.generatorId)
                assertEquals(generator.version, level.generatorVersion)
                assertEquals(seed, level.seed)
                assertEquals(levelIndex, level.levelIndex)
                assertEquals(Outcome.RUNNING, level.initialState.outcome)
                assertEquals(RopePayloadPhase.SUSPENDED, level.initialState.payload.phase)
            }
        }
    }

    @Test
    fun `generation is deterministic for identical seeds`() {
        for (seed in 0L until 30L) {
            for (levelIndex in 0 until 3) {
                assertEquals(generator.generate(seed, levelIndex), generator.generate(seed, levelIndex))
            }
        }
    }

    @Test
    fun `witness wins through the real controller for 120 seeds across all templates`() {
        for (seed in 0L until 120L) {
            for (levelIndex in 0 until 3) {
                val level = generator.generate(seed, levelIndex)
                val finalState = replay(level)
                assertEquals("seed=$seed index=$levelIndex", Outcome.WON, finalState.outcome)
                assertEquals(RopePayloadPhase.CAPTURED, finalState.payload.phase)
                val workSteps = level.witness.count { it == GameWitnessStep.Work }
                assertEquals("flight ticks match witness", workSteps, finalState.flightTicks)
            }
        }
    }

    @Test
    fun `witness cuts every joint exactly once in stable id order`() {
        for (seed in 0L until 40L) {
            for (levelIndex in 0 until 3) {
                val level = generator.generate(seed, levelIndex)
                val joints = level.initialState.joints
                assertTrue(joints.isNotEmpty())
                assertEquals(joints.size, joints.map { it.id }.toSet().size)
                val actions = level.witness.mapNotNull { step ->
                    (step as? GameWitnessStep.Action)?.action
                }
                val expected = joints.sortedBy { it.id }.map { RopeReleaseAction.CutJoint(it.id) }
                assertEquals("seed=$seed index=$levelIndex", expected, actions)
                val workSteps = level.witness.count { it == GameWitnessStep.Work }
                assertTrue(workSteps >= 1)
                assertEquals(joints.size + workSteps, level.witness.size)
            }
        }
    }

    @Test
    fun `levels vary across seeds for each template`() {
        for (levelIndex in 0 until 3) {
            val fingerprints = HashSet<Int>()
            for (seed in 0L until 120L) {
                fingerprints.add(generator.generate(seed, levelIndex).initialState.hashCode())
            }
            assertTrue("template $levelIndex produced only ${fingerprints.size} distinct layouts", fingerprints.size >= 20)
        }
    }

    @Test
    fun `different level indices route to different templates`() {
        for (seed in 0L until 10L) {
            val first = generator.generate(seed, 0).initialState
            val second = generator.generate(seed, 1).initialState
            val third = generator.generate(seed, 2).initialState
            assertNotEquals(first, second)
            assertNotEquals(second, third)
            assertNotEquals(first, third)
        }
    }

    @Test
    fun `generated geometry stays inside bounds with tunnel-proof barriers`() {
        for (seed in 0L until 30L) {
            for (levelIndex in 0 until 3) {
                val state = generator.generate(seed, levelIndex).initialState
                val world = state.world
                val bounds = world.bounds
                val receiver = world.receiver
                assertTrue(receiver.minX >= bounds.minX && receiver.maxX <= bounds.maxX)
                assertTrue(receiver.minY >= bounds.minY && receiver.maxY <= bounds.maxY)
                for (barrier in world.barriers) {
                    assertTrue(barrier.minX >= bounds.minX && barrier.maxX <= bounds.maxX)
                    assertTrue(barrier.minY >= bounds.minY && barrier.maxY <= bounds.maxY)
                    assertTrue("barrier ${barrier.id} too thin", barrier.maxX - barrier.minX >= units(2))
                    assertTrue("barrier ${barrier.id} too thin", barrier.maxY - barrier.minY >= units(2))
                }
                val payload = state.payload
                assertTrue(payload.x >= bounds.minX && payload.x <= bounds.maxX)
                assertTrue(payload.y >= bounds.minY && payload.y <= bounds.maxY)
                val obstacleIds = world.barriers.map { it.id } + receiver.id
                assertEquals(obstacleIds.size, obstacleIds.toSet().size)
                assertTrue(state.joints.isNotEmpty())
                assertTrue(world.anchors.isNotEmpty())
            }
        }
    }

    @Test
    fun `joint count and suspension vary within bounded range`() {
        val jointCounts = HashSet<Int>()
        for (seed in 0L until 120L) {
            val state = generator.generate(seed, 0).initialState
            jointCounts.add(state.joints.size)
            assertTrue(state.joints.size in 1..3)
            state.joints.forEachIndexed { index, joint ->
                assertEquals("j${index + 1}", joint.id)
                assertEquals("a$index", joint.anchorId)
                assertFalse(joint.cut)
            }
        }
        assertTrue("expected multiple joint counts, got $jointCounts", jointCounts.size >= 2)
    }
}
