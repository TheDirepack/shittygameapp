package com.thedirepack.shittygameapp.modes.connectpairs

import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectPairsGeneratorTest {

    private val generator = ConnectPairsGenerator()

    @Test
    fun `generator exposes stable id and version`() {
        assertEquals("connect_pairs", generator.id)
        assertEquals(1, generator.version)
    }

    @Test
    fun `generation is deterministic for the same seed and level index`() {
        val first = generator.generate(seed = 123L, levelIndex = 2)
        val second = generator.generate(seed = 123L, levelIndex = 2)
        assertEquals(first.initialState, second.initialState)
        assertEquals(first.witness, second.witness)
        assertEquals(first.gameId, second.gameId)
        assertEquals(first.rulesVersion, second.rulesVersion)
        assertEquals(first.generatorId, second.generatorId)
        assertEquals(first.generatorVersion, second.generatorVersion)
    }

    @Test
    fun `different level indices produce different puzzles`() {
        // Sizes differ outright for adjacent indices within a variant cycle.
        val first = generator.generate(seed = 99L, levelIndex = 0)
        val second = generator.generate(seed = 99L, levelIndex = 1)
        assertNotEquals(first.initialState.width, second.initialState.width)
        // And the same-size variants still differ for equal seeds.
        val cycleZero = generator.generate(seed = 99L, levelIndex = 0)
        val cycleThree = generator.generate(seed = 99L, levelIndex = 3)
        assertEquals(cycleZero.initialState.width, cycleThree.initialState.width)
        assertNotEquals(cycleZero.witness, cycleThree.witness)
    }

    @Test
    fun `negative level index is rejected`() {
        try {
            generator.generate(seed = 1L, levelIndex = -1)
            throw AssertionError("expected IllegalArgumentException for negative levelIndex")
        } catch (expected: IllegalArgumentException) {
            // expected
        }
    }

    @Test
    fun `generated level metadata matches the contract`() {
        val level = generator.generate(seed = 5L, levelIndex = 3)
        assertEquals("connect_pairs", level.gameId)
        assertEquals(1, level.rulesVersion)
        assertEquals("connect_pairs", level.generatorId)
        assertEquals(1, level.generatorVersion)
        assertEquals(5L, level.seed)
        assertEquals(3, level.levelIndex)
        assertEquals(Outcome.RUNNING, level.initialState.outcome)
        assertTrue(level.initialState.paths.isEmpty())
        assertEquals(null, level.initialState.activePair)
        assertEquals(0, level.initialState.movesMade)
    }

    @Test
    fun `board size varies with the level index within bounded variants`() {
        val sizes = (0 until 6).map { index ->
            val level = generator.generate(seed = 11L, levelIndex = index)
            level.initialState.width to level.initialState.height
        }
        assertEquals(listOf(5 to 5, 6 to 6, 7 to 7, 5 to 5, 6 to 6, 7 to 7), sizes)
    }

    @Test
    fun `one hundred seeds generate winnable levels whose witnesses win through the real controller`() {
        for (seed in 1..100L) {
            val level = generator.generate(seed = seed, levelIndex = (seed % 3).toInt())
            assertEquals(Outcome.RUNNING, level.initialState.outcome)
            val controller = ConnectPairsMode().create(level)
            var acceptedActions = 0
            for (step in level.witness) {
                when (step) {
                    is GameWitnessStep.Action -> {
                        val result = controller.dispatch(step.action)
                        assertTrue(
                            "witness action must be accepted for seed $seed: ${step.action}",
                            result.accepted,
                        )
                        acceptedActions++
                    }
                    GameWitnessStep.Work -> controller.step()
                }
            }
            assertEquals("witness must win for seed $seed", Outcome.WON, controller.state.outcome)
            assertEquals("move count must match witness length for seed $seed",
                acceptedActions, controller.state.movesMade)
        }
    }

    @Test
    fun `one hundred seeds produce structurally sound disjoint covering paths`() {
        for (seed in 1..100L) {
            val level = generator.generate(seed = seed, levelIndex = (seed % 3).toInt())
            val initial = level.initialState
            val cellCount = initial.width * initial.height

            // Board geometry and blocking are bounded and coherent.
            assertTrue("board size bounded for seed $seed", initial.width in 5..7 && initial.height in 5..7)
            assertTrue(initial.blockedCells.all { it in 0 until cellCount })
            assertTrue(initial.requiredCells.none { it in initial.blockedCells })

            // Every pair has exactly two distinct reserved endpoints, never on a wall.
            val pairCount = initial.pairCount
            assertTrue("at least one pair for seed $seed", pairCount >= 1)
            val endpointCounts = initial.endpoints.values.groupingBy { it }.eachCount()
            assertEquals("pair ids contiguous for seed $seed", (0 until pairCount).toSet(), endpointCounts.keys)
            assertTrue(endpointCounts.values.all { it == 2 })
            assertTrue(initial.endpoints.keys.none { it in initial.blockedCells })

            // Replay the witness and verify the covering property through the real rules.
            val controller = ConnectPairsMode().create(level)
            val coveredByPair = mutableMapOf<Int, MutableList<Int>>()
            for (step in level.witness) {
                val action = (step as GameWitnessStep.Action).action
                val draw = action as ConnectPairsAction.Draw
                assertTrue("witness action must be accepted for seed $seed: $action",
                    controller.dispatch(action).accepted)
                coveredByPair.getOrPut(draw.pairId) { mutableListOf() }.add(draw.cell)
            }
            assertEquals("witness must win for seed $seed", Outcome.WON, controller.state.outcome)

            // The replayed paths cover exactly the required cells, so the paths are
            // disjoint and complete by construction of the win rule.
            assertEquals(initial.requiredCells, coveredByPair.values.flatten().toSet())
            for ((pairId, path) in controller.state.paths) {
                val ends = initial.pairEndpoints.getValue(pairId)
                assertTrue("path must run endpoint to endpoint for seed $seed",
                    path.first() in ends && path.last() in ends && path.first() != path.last())
                assertTrue("path must not cover blocked cells for seed $seed",
                    path.none { it in initial.blockedCells })
            }
        }
    }

    @Test
    fun `restoring mid-witness reproduces the remaining run exactly`() {
        for (seed in 1..10L) {
            val level = generator.generate(seed = seed, levelIndex = (seed % 3).toInt())
            val actions = level.witness.map { step -> (step as GameWitnessStep.Action).action }
            val split = actions.size / 2

            val original = ConnectPairsMode().create(level)
            for (action in actions.take(split)) {
                assertTrue("witness action must be accepted for seed $seed: $action",
                    original.dispatch(action).accepted)
            }
            val snapshot = original.state
            val restored = ConnectPairsMode().create(level, snapshot)
            assertSame("restore must reuse the saved state verbatim for seed $seed", snapshot, restored.state)

            for (action in actions.drop(split)) {
                val originalResult = original.dispatch(action)
                val restoredResult = restored.dispatch(action)
                assertEquals(originalResult.accepted, restoredResult.accepted)
                assertTrue("remaining witness must be accepted for seed $seed: $action", restoredResult.accepted)
                assertEquals("states must stay identical for seed $seed", originalResult.state, restoredResult.state)
            }
            assertEquals(Outcome.WON, original.state.outcome)
            assertEquals(Outcome.WON, restored.state.outcome)
        }
    }
}
