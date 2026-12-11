package com.thedirepack.shittygameapp.modes.blockexit

import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockExitGeneratorCoverageTest {
    @Test fun `restore preserves pending changes and the witness continuation`() {
        val level = BlockExitGenerator().generate(42L, 1)
        val original = BlockExitMode().create(level)
        for (step in level.witness) {
            if (step is GameWitnessStep.Action) {
                assertTrue(original.dispatch(step.action).accepted)
                val restored = BlockExitMode().create(level, original.state)
                assertEquals(original.step(), restored.step())
                assertEquals(original.state, restored.state)
            }
        }
        assertEquals(Outcome.WON, original.state.outcome)
    }

    @Test fun `seeded generated witnesses win and produce varied layouts`() {
        val generator = BlockExitGenerator()
        val boards = mutableSetOf<List<BlockExitPiece>>()
        for (seed in 0L..99L) {
            val level = generator.generate(seed, 0)
            assertTrue("seed=$seed has too many blockers: ${level.initialState.pieces.count { !it.required }}", level.initialState.pieces.count { !it.required } <= 1)
            boards += level.initialState.pieces
            val game = BlockExitMode().create(level)
            for (step in level.witness) {
                if (step is GameWitnessStep.Action) assertTrue("seed=$seed action=${step.action}", game.dispatch(step.action).accepted)
            }
            assertEquals("seed=$seed", Outcome.WON, game.state.outcome)
        }
        assertTrue("expected seeded layout variation, got ${boards.size} layouts", boards.size > 1)
    }
}
