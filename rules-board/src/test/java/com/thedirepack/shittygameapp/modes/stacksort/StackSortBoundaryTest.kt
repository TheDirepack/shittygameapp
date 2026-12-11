package com.thedirepack.shittygameapp.modes.stacksort

import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Test

class StackSortBoundaryTest {
    @Test fun `large level index generates a solvable capped level`() {
        val level = StackSortGenerator().generate(0L, 357913938)
        val game = StackSortMode.create(level, null)
        for (step in level.witness) {
            if (step is com.thedirepack.shittygameapp.core.GameWitnessStep.Action) {
                org.junit.Assert.assertTrue(game.dispatch(step.action).accepted)
            }
        }
        assertEquals(Outcome.WON, game.state.outcome)
    }
}
