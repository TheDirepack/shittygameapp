package com.thedirepack.shittygameapp.modes.cargosort

import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.*
import org.junit.Test

class CargoSortAdversarialTest {
    @Test fun extremeSeedsRestoreAtEveryWitnessBoundary() {
        for (seed in listOf(Long.MIN_VALUE, -1L, 0L, Long.MAX_VALUE)) for (index in listOf(0, 1, 2, Int.MAX_VALUE)) {
            val level = CargoSortGenerator().generate(seed, index)
            val game = CargoSortMode().create(level, null)
            for ((i, step) in level.witness.withIndex()) {
                val restored = CargoSortMode().create(level, game.state)
                when (step) {
                    is GameWitnessStep.Action -> {
                        val a = game.dispatch(step.action)
                        assertTrue("seed=$seed index=$index step=$i", a.accepted)
                        assertEquals(a, restored.dispatch(step.action))
                    }
                    GameWitnessStep.Work -> assertEquals(game.step(), restored.step())
                }
                CargoSortTestSupport.assertConservation(game.state, "seed=$seed index=$index step=$i")
            }
            assertEquals(Outcome.WON, game.state.outcome)
        }
    }
}
