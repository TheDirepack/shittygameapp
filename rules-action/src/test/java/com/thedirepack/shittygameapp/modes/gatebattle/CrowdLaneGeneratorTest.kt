package com.thedirepack.shittygameapp.modes.gatebattle

import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CrowdLaneGeneratorTest {
    @Test
    fun `generated witnesses win and restore identically for one hundred seeds`() {
        val generator = CrowdLaneGenerator()
        repeat(100) { index ->
            val level = generator.generate(index.toLong(), index)
            assertEquals(level, generator.generate(index.toLong(), index))
            var controller = CrowdLaneMode().create(level)
            level.witness.forEachIndexed { stepIndex, step ->
                if (stepIndex == 3) controller = CrowdLaneMode().create(level, controller.state)
                when (step) {
                    is GameWitnessStep.Action -> assertTrue(controller.dispatch(step.action).accepted)
                    GameWitnessStep.Work -> controller.step()
                }
            }
            assertEquals(Outcome.WON, controller.state.outcome)
        }
    }
}
