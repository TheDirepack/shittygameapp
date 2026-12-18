package com.thedirepack.shittygameapp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Simulation-informed difficulty: survival depth feeds the score, and an evaluator
 * without a simulator behaves exactly as the witness-plus-complexity form.
 */
class SimulationInformedEvaluatorTest {

    private val solver = GreedyPolicySimulator<WalkState, WalkAction, WalkController>(
        controllerFactory = { Walk.controller(it) },
        policy = Walk::greedyStep,
        stepBudget = 20,
    )

    @Test
    fun `a level the solver cannot survive scores below one it plays deep`() {
        val evaluator = WitnessDifficultyEvaluator<WalkState, WalkAction>(
            actionScale = 4.0,
            actionWeight = 0.0,
            workWeight = 0.0,
            complexityWeight = 0.0,
            simulator = solver,
            simulationWeight = 1.0,
            simulationMetric = { WitnessDifficultyEvaluator.survivalMetric(it, 10.0) },
        )
        // Both runs lose, but one survives far longer under the same greedy policy.
        val short = evaluator.evaluate(Walk.level(0, 40, 3))
        val long = evaluator.evaluate(Walk.level(0, 40, 20))
        assertTrue(
            "a deeper simulated run scores higher (${long.score} > ${short.score})",
            long.score > short.score,
        )
        assertTrue(short.score in 0.0..1.0)
        assertTrue(long.score in 0.0..1.0)
    }

    @Test
    fun `a proven win is the deepest possible run`() {
        val evaluator = WitnessDifficultyEvaluator<WalkState, WalkAction>(
            actionWeight = 0.0,
            workWeight = 0.0,
            complexityWeight = 0.0,
            simulator = solver,
            simulationWeight = 1.0,
        )
        val won = evaluator.evaluate(Walk.level(0, 3, 9))
        assertEquals(1.0, won.score, 1e-9)
    }

    @Test
    fun `the slack metric inverts survival for endless modes`() {
        val metric = { report: LevelSimulationReport? ->
            WitnessDifficultyEvaluator.slackMetric(report, 10.0)
        }
        // A win is full slack (easy); a loss after two of ten budgeted steps is hard.
        val winning = GreedyPolicySimulator<WalkState, WalkAction, WalkController>(
            controllerFactory = { Walk.controller(it) },
            policy = Walk::greedyStep,
            stepBudget = 20,
        ).simulate(Walk.level(0, 3, 9))
        val dying = GreedyPolicySimulator<WalkState, WalkAction, WalkController>(
            controllerFactory = { Walk.controller(it) },
            policy = Walk::greedyStep,
            stepBudget = 20,
        ).simulate(Walk.level(0, 40, 2))
        assertEquals("a proven win is full slack", 0.0, metric(winning), 1e-9)
        assertEquals("depth 2 of scale 10 leaves 0.8 slack", 0.8, metric(dying), 1e-9)
        assertTrue("a hard level outranks an easy one", metric(dying) > metric(winning))
    }

    @Test
    fun `an evaluator without a simulator ignores simulation terms`() {
        val evaluator = WitnessDifficultyEvaluator<WalkState, WalkAction>(
            actionScale = 4.0,
            actionWeight = 1.0,
            workWeight = 0.0,
            complexityWeight = 0.0,
        )
        val metrics = evaluator.evaluate(
            Walk.level(0, 2, 5).copy(
                witness = List(3) { GameWitnessStep.Action(WalkAction.Right) },
            ),
        )
        assertEquals(0.75, metrics.score, 1e-9)
        assertTrue(metrics.tags.isEmpty())
    }

    @Test
    fun `tags can read the simulation report`() {
        val evaluator = WitnessDifficultyEvaluator<WalkState, WalkAction>(
            simulator = solver,
            simulationWeight = 1.0,
            tagExtractor = { _, report -> if (report?.outcome == SimulationOutcome.WON) setOf("won") else setOf("stuck") },
        )
        val won = evaluator.evaluate(Walk.level(0, 2, 6))
        val stuck = evaluator.evaluate(Walk.level(0, 9, 1))
        assertEquals(setOf("won"), won.tags)
        assertEquals(setOf("stuck"), stuck.tags)
    }
}