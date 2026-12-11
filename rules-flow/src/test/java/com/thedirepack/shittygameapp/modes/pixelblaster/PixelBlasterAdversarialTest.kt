package com.thedirepack.shittygameapp.modes.pixelblaster

import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.*
import org.junit.Test

class PixelBlasterAdversarialTest {
    @Test fun extremeSeedsRestoreAtEveryWitnessBoundary() {
        for (seed in listOf(Long.MIN_VALUE, -1L, 0L, Long.MAX_VALUE)) for (index in listOf(0, 1, Int.MAX_VALUE)) {
            val level = PixelBlasterGenerator().generate(seed, index)
            val game = PixelBlasterMode().create(level, null)
            for ((i, step) in level.witness.withIndex()) {
                val restored = PixelBlasterMode().create(level, game.state)
                when (step) {
                    is GameWitnessStep.Action -> {
                        val a = game.dispatch(step.action)
                        assertTrue("seed=$seed index=$index step=$i", a.accepted)
                        assertEquals(a, restored.dispatch(step.action))
                    }
                    GameWitnessStep.Work -> assertEquals(game.step(), restored.step())
                }
            }
            assertEquals(Outcome.WON, game.state.outcome)
        }
    }
}
