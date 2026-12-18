package com.thedirepack.shittygameapp.modes.mergedrop

import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.LevelSearchSpace
import com.thedirepack.shittygameapp.core.LevelSimulator
import com.thedirepack.shittygameapp.core.LevelSimulationReport
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.mechanics.drop.DropDirection

/**
 * merge_drop play space and a deterministic greedy solver, used by generation-time
 * simulation instead of a solvability witness (merge_drop is endless and has no win).
 *
 * The greedy policy picks, in stable direction order, the slide that merges the most
 * tiles, then the slide scoring the most, then the first slide that moves anything.
 * It is deliberately simple: the point is not to play well, it is to prove a board is
 * playable and to measure how deep a competent player survives, which is what the
 * difficulty score uses.
 */
object MergeDropSolver {

    /** Search space over the four slides; successors are the accepted ones. */
    fun searchSpace(
        controller: (MergeDropState) -> GameController<MergeDropState, MergeDropAction, *>,
    ): LevelSearchSpace<MergeDropState, MergeDropAction> = LevelSearchSpace { state ->
        val game = controller(state)
        DropDirection.entries.mapNotNull { direction ->
            val action = MergeDropAction.Slide(direction)
            val result = game.dispatch(action)
            if (result.accepted) {
                @Suppress("UNCHECKED_CAST")
                GameWitnessStep.Action(action) as GameWitnessStep<MergeDropAction> to result.state
            } else {
                null
            }
        }
    }

    /** Greedy slide policy: most merges, then most score, then stable direction order. */
    fun greedyStep(state: MergeDropState): GameWitnessStep<MergeDropAction>? {
        val policy = MergeDropSlidePolicy()
        val ranked = DropDirection.entries.map { direction ->
            val slide = policy.apply(state.board, direction, state.nextItemId)
            Triple(direction, slide, slide.mergeOutputs.size)
        }
        val best = ranked
            .filter { (_, slide, _) -> slide.changed }
            .maxWithOrNull(
                compareBy<Triple<DropDirection, MergeDropSlideOutcome, Int>> { it.third }
                    .thenBy { MergeDropScoring.scoreGained(it.second.mergeOutputs) }
                    .thenBy { it.first.ordinal },
            ) ?: return null
        return GameWitnessStep.Action(MergeDropAction.Slide(best.first))
    }

    /**
     * Simulator that actually plays a board: greedy slides until the endless mode is
     * lost, the policy gives up, or the step budget runs out. [scoreExtractor] is the
     * running score, so difficulty ranking can use simulated survival depth and score.
     */
    fun simulator(
        controllerFactory: (GameLevel<MergeDropState, MergeDropAction>) ->
            GameController<MergeDropState, MergeDropAction, *>,
        stepBudget: Int = DEFAULT_MERGE_SIMULATION_STEPS,
    ): LevelSimulator<MergeDropState, MergeDropAction> =
        com.thedirepack.shittygameapp.core.GreedyPolicySimulator(
            controllerFactory = controllerFactory,
            policy = { state -> greedyStep(state) },
            stepBudget = stepBudget,
            scoreExtractor = { state -> state.score },
        )

    /** Bounded default: a real 2048-style board survives far longer than this. */
    const val DEFAULT_MERGE_SIMULATION_STEPS = 120

    /** True when the start position still has a legal slide. */
    fun hasLegalStart(state: MergeDropState): Boolean =
        MergeDropSlidePolicy().hasLegalMove(state.board, state.nextItemId) &&
            state.outcome == Outcome.RUNNING
}