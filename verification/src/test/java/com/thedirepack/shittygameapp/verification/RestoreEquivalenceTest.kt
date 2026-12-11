package com.thedirepack.shittygameapp.verification

import com.thedirepack.shittygameapp.core.AntArtGame
import com.thedirepack.shittygameapp.core.GameState
import com.thedirepack.shittygameapp.core.LevelGenerator
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.levelgen.FallingArtGenerator
import com.thedirepack.shittygameapp.levelgen.SymmetricArtGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Verifies that restoring a [com.thedirepack.shittygameapp.core.GameState] into a fresh
 * [AntArtGame] preserves future behavior exactly, across varied legal action/step traces.
 */
class RestoreEquivalenceTest {

    private val strategies: List<LevelGenerator> = listOf(SymmetricArtGenerator(), FallingArtGenerator())

    private sealed interface TraceAction {
        /** Dispatch whatever source is at the front of the queue at this point. */
        data object DispatchHead : TraceAction

        /** Illegal dispatch of a bogus id; must be an atomic no-op. */
        data object BogusDispatch : TraceAction

        data object Step : TraceAction
    }

    private data class TraceEntry(val action: TraceAction, val stateAfter: GameState)

    /** Plays a deterministic pseudo-random mixed trace, recording the state after each action. */
    private fun recordTrace(spec: com.thedirepack.shittygameapp.core.LevelSpec, random: Random, maxActions: Int): List<TraceEntry> {
        val game = AntArtGame(spec)
        val entries = mutableListOf<TraceEntry>()
        repeat(maxActions) {
            if (game.state.outcome != Outcome.RUNNING) return entries
            val roll = random.nextInt(100)
            val action = when {
                roll < 45 -> TraceAction.DispatchHead
                roll < 55 -> TraceAction.BogusDispatch
                else -> TraceAction.Step
            }
            when (action) {
                TraceAction.DispatchHead -> {
                    val head = game.state.queuedSources.firstOrNull()
                    if (head != null) {
                        game.dispatch(head.id)
                    } else {
                        game.dispatch("no-such-source")
                    }
                }
                TraceAction.BogusDispatch -> game.dispatch("bogus-${random.nextInt(1000)}")
                TraceAction.Step -> game.step()
            }
            entries += TraceEntry(action, game.state)
            assertMassInvariant(spec, game.state)
        }
        return entries
    }

    private fun applyAction(game: AntArtGame, action: TraceAction, stateAtThatPoint: GameState) {
        when (action) {
            TraceAction.DispatchHead -> {
                val head = stateAtThatPoint.queuedSources.firstOrNull()
                game.dispatch(head?.id ?: "no-such-source")
            }
            TraceAction.BogusDispatch -> game.dispatch("bogus-replay")
            TraceAction.Step -> game.step()
        }
    }

    @Test
    fun `restored game reproduces the recorded future exactly across many split points`() {
        for (strategy in strategies) {
            for (seed in 1L..12L) {
                val spec = strategy.generate(seed)
                val random = Random(seed * 7919 + 13)
                val trace = recordTrace(spec, random, maxActions = 240)
                assertTrue("${strategy.id} seed=$seed trace too short (${trace.size})", trace.size >= 10)

                // Walk the trace, restoring from a fresh AntArtGame at sampled split points
                // and replaying the remainder; states must match one by one.
                val splitPoints = trace.indices.filter { it % 17 == 5 || it == trace.size - 1 }
                for (split in splitPoints) {
                    val restored = AntArtGame(spec, /* snapshot taken after action [split] */ trace[split].stateAfter)
                    assertEquals(trace[split].stateAfter, restored.state)
                    var cursor = restored
                    var expectedState = trace[split].stateAfter
                    for (i in split + 1 until trace.size) {
                        applyAction(cursor, trace[i].action, expectedState)
                        assertEquals(
                            "${strategy.id} seed=$seed split=$split action=$i (${trace[i].action}) diverged",
                            trace[i].stateAfter, cursor.state,
                        )
                        expectedState = trace[i].stateAfter
                    }
                }
            }
        }
    }

    @Test
    fun `restore from the initial state replays the whole trace identically`() {
        for (strategy in strategies) {
            for (seed in 101L..108L) {
                val spec = strategy.generate(seed)
                val random = Random(seed * 31 + 7)
                val recorded = recordTrace(spec, Random(seed * 31 + 7), maxActions = 200)
                val fresh = AntArtGame(spec, spec.initialState)
                var expected = spec.initialState
                for (entry in recorded) {
                    applyAction(fresh, entry.action, expected)
                    assertEquals(entry.stateAfter, fresh.state)
                    expected = entry.stateAfter
                }
            }
        }
    }

    @Test
    fun `bogus dispatches in the trace are atomic no-ops`() {
        for (strategy in strategies) {
            for (seed in 201L..206L) {
                val spec = strategy.generate(seed)
                val game = AntArtGame(spec)
                val random = Random(seed)
                repeat(120) {
                    if (game.state.outcome != Outcome.RUNNING) return@repeat
                    val before = game.state
                    val result = game.dispatch("definitely-not-a-source-${random.nextInt()}")
                    // Bogus id is never the head (heads have generator-specific ids),
                    // so this must always be rejected and never mutate state.
                    assertEquals(false, result.accepted)
                    assertEquals(before, result.state)
                    assertEquals(before, game.state)
                    if (random.nextBoolean()) game.step()
                }
            }
        }
    }

    @Test
    fun `witness-driven restore mid-game continues to a win`() {
        for (strategy in strategies) {
            for (seed in 301L..312L) {
                val spec = strategy.generate(seed)
                val game = AntArtGame(spec)
                // Play the first half of the witness, snapshot, restore, finish.
                val half = spec.witness.size / 2
                for (step in spec.witness.take(half)) {
                    when (step) {
                        is com.thedirepack.shittygameapp.core.WitnessStep.Dispatch -> game.dispatch(step.sourceId)
                        com.thedirepack.shittygameapp.core.WitnessStep.Work -> game.step()
                    }
                }
                val restored = AntArtGame(spec, game.state)
                for (step in spec.witness.drop(half)) {
                    when (step) {
                        is com.thedirepack.shittygameapp.core.WitnessStep.Dispatch -> {
                            val r = restored.dispatch(step.sourceId)
                            assertTrue(r.accepted)
                        }
                        com.thedirepack.shittygameapp.core.WitnessStep.Work -> restored.step()
                    }
                }
                assertEquals(Outcome.WON, restored.state.outcome)
            }
        }
    }
}
