package com.thedirepack.shittygameapp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Policy-driven simulation is how endless/score modes are ranked and validated: a
 * deterministic policy plays the level and the report carries survival depth and the
 * terminal outcome.
 */
class GreedyPolicySimulatorTest {

    @Test
    fun `a winning policy reports a win and its score`() {
        val simulator = GreedyPolicySimulator<WalkState, WalkAction, WalkController>(
            controllerFactory = { Walk.controller(it) },
            policy = Walk::greedyStep,
            stepBudget = 10,
            scoreExtractor = { it.position.toLong() },
        )
        val report = simulator.simulate(Walk.level(0, 3, 8))
        assertEquals(SimulationOutcome.WON, report.outcome)
        assertEquals(3, report.actionCount)
        assertEquals(3L, report.score)
    }

    @Test
    fun `a hopeless policy reports the terminal loss`() {
        val simulator = GreedyPolicySimulator<WalkState, WalkAction, WalkController>(
            controllerFactory = { Walk.controller(it) },
            policy = { GameWitnessStep.Action(WalkAction.Left) },
            stepBudget = 10,
        )
        val report = simulator.simulate(Walk.level(0, 3, 2))
        assertEquals(SimulationOutcome.LOST, report.outcome)
        assertTrue(report.steps.isNotEmpty())
        assertTrue(report.isProvenDeadEnd)
    }

    @Test
    fun `a policy that gives up reports a running simulation`() {
        val simulator = GreedyPolicySimulator<WalkState, WalkAction, WalkController>(
            controllerFactory = { Walk.controller(it) },
            policy = { null },
            stepBudget = 10,
        )
        val report = simulator.simulate(Walk.level(0, 3, 5))
        assertEquals(SimulationOutcome.RUNNING, report.outcome)
        assertTrue(report.steps.isEmpty())
        assertTrue(report.searchExhausted)
    }

    @Test
    fun `a policy that outlives the budget reports exhaustion`() {
        val simulator = GreedyPolicySimulator<WalkState, WalkAction, WalkController>(
            controllerFactory = { Walk.controller(it) },
            policy = Walk::greedyStep,
            stepBudget = 1,
        )
        val report = simulator.simulate(Walk.level(0, 3, 8))
        assertEquals(SimulationOutcome.BUDGET_EXHAUSTED, report.outcome)
        assertEquals(1, report.steps.size)
    }
}