package com.thedirepack.shittygameapp.core

/** Pure programmatic evaluator that ranks a generated [GameLevel] by difficulty. */
fun interface LevelDifficultyEvaluator<S : ModeState, A> {
    fun evaluate(level: GameLevel<S, A>): DifficultyMetrics
}

/**
 * Universal witness-plus-complexity evaluator usable with any [GameLevel].
 *
 * Combines:
 * - normalized witness action count (`witnessActions / actionScale`),
 * - normalized witness work steps (`witnessWorkSteps / workScale`),
 * - an optional mode-specific [stateComplexity] extractor returning `0.0..1.0`, and
 * - an optional [simulator]: the level is actually played, and the simulated survival
 *   depth (`simulatedSteps / simulationScale`, with a proven win or a run that outlived
 *   the budget counting as 1.0) contributes with [simulationWeight].
 *
 * The simulation term is what makes endless modes rankable and finite modes' scores
 * reflect real play instead of witness shape alone. Provide no simulator and the
 * evaluator behaves exactly as before.
 */
class WitnessDifficultyEvaluator<S : ModeState, A>(
    private val actionScale: Double = 24.0,
    private val workScale: Double = 60.0,
    private val actionWeight: Double = 0.45,
    private val workWeight: Double = 0.10,
    private val complexityWeight: Double = 0.45,
    private val stateComplexity: (S) -> Double = { 0.5 },
    private val simulator: LevelSimulator<S, A>? = null,
    private val simulationWeight: Double = 0.0,
    private val simulationMetric: (LevelSimulationReport?) -> Double = { survivalMetric(it) },
    private val tagExtractor: (S, LevelSimulationReport?) -> Set<String> = { _, _ -> emptySet() },
) : LevelDifficultyEvaluator<S, A> {
    init {
        require(actionScale > 0.0) { "actionScale must be > 0" }
        require(workScale > 0.0) { "workScale must be > 0" }
        require(simulationWeight >= 0.0) { "simulationWeight must be >= 0" }
        val totalWeight = actionWeight + workWeight + complexityWeight + simulationWeight
        require(totalWeight > 0.0) { "weights must sum to > 0" }
        if (simulationWeight > 0.0) {
            require(simulator != null) { "a positive simulationWeight needs a simulator" }
        }
    }

    override fun evaluate(level: GameLevel<S, A>): DifficultyMetrics {
        var actions = 0
        var work = 0
        for (step in level.witness) {
            when (step) {
                is GameWitnessStep.Action -> actions++
                GameWitnessStep.Work -> work++
            }
        }
        val report = simulator?.simulate(level)
        val normActions = (actions.toDouble() / actionScale).coerceIn(0.0, 1.0)
        val normWork = (work.toDouble() / workScale).coerceIn(0.0, 1.0)
        val complexity = stateComplexity(level.initialState).coerceIn(0.0, 1.0)
        val normSimulation = simulationMetric(report).coerceIn(0.0, 1.0)

        val totalWeight = actionWeight + workWeight + complexityWeight + simulationWeight
        val score = (
            (normActions * actionWeight) +
                (normWork * workWeight) +
                (complexity * complexityWeight) +
                (normSimulation * simulationWeight)
            ) / totalWeight
        val clampedScore = score.coerceIn(0.0, 1.0)
        return DifficultyMetrics(
            score = clampedScore,
            tier = DifficultyTier.fromScore(clampedScore),
            witnessActions = actions,
            witnessWorkSteps = work,
            stateComplexity = complexity,
            tags = tagExtractor(level.initialState, report),
        )
    }

    companion object {
        /**
         * Default simulation metric: simulated survival normalized to `0.0..1.0`, where a
         * proven win or a run that outlived the simulator's budget is 1.0 and an immediate
         * loss is 0.0. Finite modes use it directly; endless modes usually invert it,
         * because a board that gives a competent player little slack is the hard one.
         */
        fun survivalMetric(
            report: LevelSimulationReport?,
            scale: Double = DEFAULT_SIMULATION_SCALE,
        ): Double {
            if (report == null) return 0.0
            return when (report.outcome) {
                SimulationOutcome.WON, SimulationOutcome.BUDGET_EXHAUSTED -> 1.0
                else -> (report.steps.size.toDouble() / scale).coerceIn(0.0, 1.0)
            }
        }

        /**
         * Inverted survival: how little slack the level gives. A proven win or a run that
         * outlived the budget is 0.0 (easy); a loss at depth `d` is `1 - d/scale`, so a
         * board that kills a competent player immediately is 1.0 (hard).
         */
        fun slackMetric(
            report: LevelSimulationReport?,
            scale: Double = DEFAULT_SIMULATION_SCALE,
        ): Double {
            if (report == null) return 0.0
            return when (report.outcome) {
                SimulationOutcome.WON, SimulationOutcome.BUDGET_EXHAUSTED -> 0.0
                SimulationOutcome.RUNNING -> 0.5
                SimulationOutcome.LOST ->
                    1.0 - (report.steps.size.toDouble() / scale).coerceIn(0.0, 1.0)
            }
        }

        /** Steps of simulated play that count as a fully difficult level. */
        const val DEFAULT_SIMULATION_SCALE = 40.0
    }
}
