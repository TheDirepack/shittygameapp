package com.thedirepack.shittygameapp.modes.sandpits

import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SandPitsAdversarialTest {
    @Test
    fun generatedWitnessesSurviveRestoreAtEveryBoundary() {
        val seeds = (0L..99L).toList() + listOf(Long.MIN_VALUE, Long.MAX_VALUE, -1L)
        for (seed in seeds) {
            val index = (seed and 7).toInt()
            val level = SandPitsGenerator().generate(seed, index)
            val game = SandPitsMode().create(level, null)
            for ((i, step) in level.witness.withIndex()) {
                val restored = SandPitsMode().create(level, game.state)
                when (step) {
                    is GameWitnessStep.Action -> {
                        val a = game.dispatch(step.action)
                        val b = restored.dispatch(step.action)
                        assertTrue("seed=$seed index=$index step=$i", a.accepted)
                        assertEquals(a, b)
                    }
                    GameWitnessStep.Work -> assertEquals(game.step(), restored.step())
                }
                assertEquals("seed=$seed index=$index step=$i", game.state, restored.state)
                assertTrue(game.state.conservation().balanced)
            }
            assertEquals("seed=$seed index=$index", Outcome.WON, game.state.outcome)
            assertEquals(game.state, SandPitsMode().create(level, game.state).step().state)
        }
    }

    @Test
    fun largestValidLevelIndexCanGenerate() {
        val level = SandPitsGenerator().generate(0L, Int.MAX_VALUE)
        assertTrue(level.witness.isNotEmpty())
    }
}
