package com.thedirepack.shittygameapp.core

/**
 * Simulator driven by a mode-owned deterministic policy: the policy picks the next
 * [GameWitnessStep] for the current state, the simulator applies it through the mode's
 * controller and repeats until the game is terminal or [stepBudget] runs out.
 *
 * This is the shape endless/score modes need: there is no winning state to search for,
 * so the simulator measures how long a competent player survives and what the terminal
 * outcome is. The policy is the only game-specific part, so the same simulator serves
 * every endless mode.
 */
class GreedyPolicySimulator<S : ModeState, A, C : GameController<S, A, *>>(
    private val controllerFactory: (GameLevel<S, A>) -> C,
    private val policy: (S) -> GameWitnessStep<A>?,
    private val stepBudget: Int = DEFAULT_STEP_BUDGET,
    private val scoreExtractor: (S) -> Long = { 0L },
) : LevelSimulator<S, A> {
    init {
        require(stepBudget >= 1) { "stepBudget must be >= 1" }
    }

    override fun simulate(level: GameLevel<S, A>): LevelSimulationReport {
        val controller = controllerFactory(level)
        val steps = ArrayList<GameWitnessStep<Any?>>()
        while (controller.state.outcome == Outcome.RUNNING && steps.size < stepBudget) {
            val step = policy(controller.state) ?: break
            when (step) {
                is GameWitnessStep.Action -> {
                    if (!controller.dispatch(step.action).accepted) {
                        return LevelSimulationReport(
                            outcome = SimulationOutcome.RUNNING,
                            steps = steps,
                            nodesVisited = steps.size,
                            searchExhausted = true,
                        )
                    }
                    steps += step
                }
                GameWitnessStep.Work -> {
                    controller.step()
                    steps += step
                }
            }
        }
        val outcome = when (controller.state.outcome) {
            Outcome.WON -> SimulationOutcome.WON
            Outcome.LOST -> SimulationOutcome.LOST
            Outcome.RUNNING ->
                if (steps.size >= stepBudget) SimulationOutcome.BUDGET_EXHAUSTED else SimulationOutcome.RUNNING
        }
        return LevelSimulationReport(
            outcome = outcome,
            steps = steps,
            nodesVisited = steps.size,
            searchExhausted = steps.size < stepBudget,
            score = controller.state.let(scoreExtractor),
        )
    }

    companion object {
        const val DEFAULT_STEP_BUDGET = 400
    }
}