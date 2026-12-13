package com.thedirepack.shittygameapp.modes.gatebattle

import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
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

    @Test
    fun `generator scales lanes stages and gates and penalizes wrong lane choice`() {
        val generator = CrowdLaneGenerator()
        val level0 = generator.generate(7L, 0)
        val level1 = generator.generate(7L, 1)
        val level2 = generator.generate(7L, 2)

        assertEquals(2, level0.initialState.config.lanes)
        assertEquals(3, level0.initialState.config.stages)
        assertEquals(3, level1.initialState.config.lanes)
        assertEquals(3, level1.initialState.config.stages)
        assertEquals(3, level2.initialState.config.lanes)
        assertEquals(4, level2.initialState.config.stages)
        assertTrue(level2.initialState.config.gates.size >= 4)

        val winningLane = (level2.witness.first() as GameWitnessStep.Action<CrowdLaneAction>)
            .action.let { (it as CrowdLaneAction.Aim).lane }
        val wrongLane = (0 until level2.initialState.config.lanes).first { it != winningLane }
        val controller = CrowdLaneMode().create(level2)
        assertTrue(controller.dispatch(CrowdLaneAction.Aim(wrongLane)).accepted)
        assertTrue(controller.dispatch(CrowdLaneAction.SetFiring(true)).accepted)
        var guard = 0
        while (controller.state.outcome == Outcome.RUNNING && guard < 100) {
            controller.step()
            guard++
        }
        assertNotEquals(Outcome.WON, controller.state.outcome)
        assertEquals(Outcome.LOST, controller.state.outcome)
    }
}
