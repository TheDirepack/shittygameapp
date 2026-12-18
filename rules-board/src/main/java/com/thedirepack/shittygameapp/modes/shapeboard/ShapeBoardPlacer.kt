package com.thedirepack.shittygameapp.modes.shapeboard

import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.core.LevelSimulator
import com.thedirepack.shittygameapp.core.LevelSimulationReport
import com.thedirepack.shittygameapp.core.Outcome

/**
 * shape_board play space and a deterministic greedy placer, used by generation-time
 * simulation instead of a solvability witness (the default [ShapeBoardTarget.Endless]
 * mode has no win).
 *
 * The greedy policy tries every legal placement of the current hand and prefers the
 * one that clears the most complete rows+columns, then the lowest rotation/row/column
 * anchor, so the simulated run is deterministic and represents a competent player.
 * Simulation then reports survival depth (placements before the hand jams), the
 * terminal outcome, and the simulated score — which is what difficulty ranking uses.
 */
object ShapeBoardPlacer {

    /** Every legal placement of [state]'s current hand, in stable order. */
    fun legalPlacements(state: ShapeBoardState): List<ShapeBoardAction.Place> {
        val placements = ArrayList<ShapeBoardAction.Place>()
        for (offer in state.offers) {
            for (rotation in 0..ShapeCatalog.MAX_ROTATION) {
                val footprint = ShapeCatalog.transformed(offer.shapeId, rotation)
                for (row in 0 until state.grid.size) {
                    for (column in 0 until state.grid.size) {
                        val cells = ShapeBoardRules.placementCells(footprint, GridPosition(row, column))
                        if (!ShapeBoardRules.allInside(state.grid, cells)) continue
                        if (!ShapeBoardRules.canPlace(state.grid, cells)) continue
                        placements += ShapeBoardAction.Place(offer.id, rotation, row, column)
                    }
                }
            }
        }
        return placements
    }

    /**
     * Greedy placement policy: the legal placement clearing the most complete rows and
     * columns, tie-broken by rotation, row and column order. Returns null when no offer
     * fits, which is exactly the endless mode's loss condition.
     */
    fun greedyStep(state: ShapeBoardState): GameWitnessStep<ShapeBoardAction>? {
        val best = legalPlacements(state).maxWithOrNull(
            compareBy<ShapeBoardAction.Place> { action -> clearsFor(state, action) }
                .thenBy { it.rotation }
                .thenBy { it.row }
                .thenBy { it.column },
        ) ?: return null
        return GameWitnessStep.Action(best)
    }

    /** Complete rows plus complete columns the placement would clear. */
    private fun clearsFor(state: ShapeBoardState, action: ShapeBoardAction.Place): Int {
        val offer = state.offers.first { it.id == action.offerId }
        val footprint = ShapeCatalog.transformed(offer.shapeId, action.rotation)
        val cells = ShapeBoardRules.placementCells(footprint, GridPosition(action.row, action.column))
        val filled = state.grid.occupied + cells
        val size = state.grid.size
        val rows = (0 until size).count { row -> (0 until size).all { column -> GridPosition(row, column) in filled } }
        val columns = (0 until size).count { column -> (0 until size).all { row -> GridPosition(row, column) in filled } }
        return rows + columns
    }

    /**
     * Simulator that actually plays a hand: greedy placements until the endless mode is
     * lost, the policy gives up, or the step budget runs out. [scoreExtractor] is the
     * running score, so difficulty ranking can use simulated survival depth and score.
     */
    fun simulator(
        controllerFactory: (GameLevel<ShapeBoardState, ShapeBoardAction>) ->
            GameController<ShapeBoardState, ShapeBoardAction, *>,
        stepBudget: Int = DEFAULT_SHAPE_SIMULATION_STEPS,
    ): LevelSimulator<ShapeBoardState, ShapeBoardAction> =
        com.thedirepack.shittygameapp.core.GreedyPolicySimulator(
            controllerFactory = controllerFactory,
            policy = { state -> greedyStep(state) },
            stepBudget = stepBudget,
            scoreExtractor = { state -> state.score },
        )

    /** Bounded default: a competent run places far fewer offers than this. */
    const val DEFAULT_SHAPE_SIMULATION_STEPS = 200

    /** True when the start hand has at least one legal placement. */
    fun hasLegalStart(state: ShapeBoardState): Boolean =
        legalPlacements(state).isNotEmpty() && state.outcome == Outcome.RUNNING
}