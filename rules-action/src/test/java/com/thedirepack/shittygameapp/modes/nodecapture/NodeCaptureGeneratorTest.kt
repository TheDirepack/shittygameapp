package com.thedirepack.shittygameapp.modes.nodecapture

import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NodeCaptureGeneratorTest {

    private val generator = NodeCaptureGenerator()

    private fun replay(level: com.thedirepack.shittygameapp.core.GameLevel<NodeCaptureState, NodeCaptureAction>): Outcome {
        val controller = NodeCaptureMode().create(level)
        for (step in level.witness) {
            when (step) {
                is GameWitnessStep.Action -> {
                    val result = controller.dispatch(step.action)
                    assertTrue("witness action must be accepted: ${step.action}", result.accepted)
                }
                GameWitnessStep.Work -> controller.step()
            }
        }
        return controller.state.outcome
    }

    @Test
    fun `generator exposes stable id and version`() {
        assertEquals("node_capture", generator.id)
        assertEquals(1, generator.version)
    }

    @Test
    fun `generation is deterministic for the same seed and level index`() {
        val first = generator.generate(seed = 123L, levelIndex = 2)
        val second = generator.generate(seed = 123L, levelIndex = 2)
        assertEquals(first, second)
    }

    @Test
    fun `generated level metadata matches the contract`() {
        val level = generator.generate(seed = 5L, levelIndex = 3)
        assertEquals("node_capture", level.gameId)
        assertEquals(1, level.rulesVersion)
        assertEquals("node_capture", level.generatorId)
        assertEquals(1, level.generatorVersion)
        assertEquals(5L, level.seed)
        assertEquals(3, level.levelIndex)
        assertEquals(Outcome.RUNNING, level.initialState.outcome)
    }

    @Test
    fun `different level indices produce different maps`() {
        var distinct = 0
        for (seed in 1..30L) {
            val maps = (0..4L).map { generator.generate(seed = seed, levelIndex = it.toInt()).initialState }
            if (maps.toSet().size > 1) distinct++
        }
        assertEquals(30, distinct)
    }

    @Test
    fun `one hundred twenty seeds generate connected bounded maps with both bases`() {
        for (seed in 1..120L) {
            val level = generator.generate(seed = seed, levelIndex = 0)
            val initial = level.initialState
            val nodes = initial.nodes
            assertTrue("node count for seed $seed", nodes.size in 6..9)
            assertTrue("map connected for seed $seed", NodeCaptureRules.isConnected(initial))
            assertEquals("exactly one player base for seed $seed", 1, nodes.count { it.owner == NodeCaptureOwner.PLAYER })
            assertEquals("exactly one rival base for seed $seed", 1, nodes.count { it.owner == NodeCaptureOwner.RIVAL })
            val base = nodes.first { it.owner == NodeCaptureOwner.PLAYER }
            assertEquals(10, base.strength)
            assertEquals(1, base.productionCadence)
            val rival = nodes.first { it.owner == NodeCaptureOwner.RIVAL }
            assertEquals(2, rival.strength)
            // Edges: spanning tree plus at most two extras, normalized and unique (state enforces).
            assertTrue("edge count for seed $seed", initial.edges.size in nodes.size - 1..2 * nodes.size - 1)
            // Fresh play: no routes, no packets, no moves.
            assertTrue(initial.links.isEmpty())
            assertTrue(initial.packets.isEmpty())
            assertEquals(0, initial.tick)
            assertEquals(1L, initial.nextPacketSeq)
            assertEquals(0, initial.movesMade)
        }
    }

    @Test
    fun `witnesses win through the real controller for one hundred twenty seeds`() {
        for (seed in 1..120L) {
            val level = generator.generate(seed = seed, levelIndex = 0)
            assertEquals("witness must win for seed $seed", Outcome.WON, replay(level))
        }
    }

    @Test
    fun `witnesses stay bounded and use legal route actions`() {
        for (seed in 1..120L) {
            val level = generator.generate(seed = seed, levelIndex = 0)
            assertTrue(
                "witness length ${level.witness.size} for seed $seed",
                level.witness.size <= NODE_CAPTURE_WITNESS_STEP_BOUND,
            )
            assertTrue(level.witness.isNotEmpty())
            for (step in level.witness) {
                if (step is GameWitnessStep.Action) {
                    assertTrue(step.action is NodeCaptureAction.Launch || step.action is NodeCaptureAction.CancelLink)
                }
            }
        }
    }

    @Test
    fun `level index and seed change the generated map`() {
        val byIndex = (0..3).map { generator.generate(seed = 4242L, levelIndex = it).initialState }
        assertNotEquals(byIndex[0], byIndex[1])
        val bySeed = (0..3).map { generator.generate(seed = 1000L + it, levelIndex = 0).initialState }
        assertTrue(bySeed.toSet().size > 1)
    }

    @Test
    fun `generated play supports an exact save and replay round trip`() {
        for (seed in 1..20L) {
            val level = generator.generate(seed = seed, levelIndex = 1)
            val original = NodeCaptureMode().create(level)
            // Drive a fixed prefix: replay the first witness actions, then forty work steps.
            var applied = 0
            for (step in level.witness) {
                if (applied >= 8) break
                when (step) {
                    is GameWitnessStep.Action -> assertTrue(original.dispatch(step.action).accepted)
                    GameWitnessStep.Work -> original.step()
                }
                applied++
            }
            repeat(40) { original.step() }
            val saved = original.state
            val restored = NodeCaptureMode().create(level, restoredState = saved)
            assertEquals(saved, restored.state)
            repeat(30) {
                original.step()
                restored.step()
                assertEquals("seed $seed diverged at tick ${original.state.tick}", original.state, restored.state)
            }
        }
    }

    @Test
    fun `witness replay is idempotent across a fresh controller`() {
        val level = generator.generate(seed = 555L, levelIndex = 4)
        assertEquals(Outcome.WON, replay(level))
        assertEquals(Outcome.WON, replay(level))
    }
}
