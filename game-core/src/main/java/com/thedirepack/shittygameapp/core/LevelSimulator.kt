package com.thedirepack.shittygameapp.core

/**
 * Simulates one [GameLevel] and reports what play is actually possible: the found
 * script, its terminal outcome, and how much of the space the simulator covered.
 *
 * Simulators are the generation-time proof that a level is playable. A finite mode's
 * generator should only emit a level whose simulator either finds a win or proves a
 * dead end before the level ships; an endless mode's simulator reports survival depth
 * instead.
 */
fun interface LevelSimulator<S : ModeState, A> {
    fun simulate(level: GameLevel<S, A>): LevelSimulationReport
}

/**
 * The cheapest simulator, and the canonical witness-replay implementation: it runs the
 * level's own witness through the same script interpreter every other consumer uses.
 * Finite modes whose generators emit verified witnesses get solvability proof for free.
 *
 * [controllerFactory] is the mode's `GameMode.create(level, null)`, so replay goes
 * through the authoritative controller rather than a re-implementation.
 */
class WitnessSimulator<S : ModeState, A, C : GameController<S, A, *>>(
    private val controllerFactory: (GameLevel<S, A>) -> C,
) : LevelSimulator<S, A> {

    override fun simulate(level: GameLevel<S, A>): LevelSimulationReport {
        val controller = controllerFactory(level)
        val steps = ArrayList<GameWitnessStep<Any?>>(level.witness.size)
        for (step in level.witness) {
            when (step) {
                is GameWitnessStep.Action -> {
                    val result = controller.dispatch(step.action)
                    if (!result.accepted) {
                        // A rejected witness step is a generator defect, not a level
                        // property: report it as a running, unproven simulation.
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
            Outcome.RUNNING -> SimulationOutcome.RUNNING
        }
        return LevelSimulationReport(
            outcome = outcome,
            steps = steps,
            nodesVisited = steps.size,
            searchExhausted = true,
        )
    }
}