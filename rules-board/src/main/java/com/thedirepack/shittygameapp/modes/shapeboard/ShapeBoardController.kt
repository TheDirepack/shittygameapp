package com.thedirepack.shittygameapp.modes.shapeboard

import com.thedirepack.shittygameapp.core.GameActionResult
import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameStepResult
import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.core.Outcome

/**
 * Shape_board runtime over the generic GameController contract. Immutable snapshots:
 * every accepted dispatch returns a new [ShapeBoardState]; rejected actions return the
 * current state unchanged (same instance, no mutation).
 *
 * Dispatch rejection order: GAME_FINISHED → UNKNOWN_OFFER → INVALID_ROTATION →
 * OUT_OF_BOUNDS → CELL_OCCUPIED. An accepted placement is atomic: it adds the complete
 * transformed footprint, clears every complete row and column simultaneously (shared
 * intersection cells removed once via [ShapeBoardRules.clearedCells]), scores through
 * [ShapeBoardScoring], refills an emptied hand through [ShapeBag], and re-evaluates
 * the outcome through [ShapeBoardOutcome] with the win taking precedence.
 *
 * The game is fully discrete: [step] is a documented no-op that never mutates state
 * and never emits changes.
 *
 * Restore: a supplied state is taken exactly as given — outcome included, nothing
 * recomputed — and must match the level's grid size and target. Future offers depend
 * only on the level's (seed, levelIndex) and the preserved [ShapeBoardState.nextBagIndex],
 * so a restored game reproduces the original offer stream exactly. Terminal states
 * reject every gameplay action without mutation.
 */
class ShapeBoardController(
    override val level: GameLevel<ShapeBoardState, ShapeBoardAction>,
    restoredState: ShapeBoardState? = null,
) : GameController<ShapeBoardState, ShapeBoardAction, ShapeBoardChange> {

    private val bagSeed: Long = ShapeBag.bagSeedFor(level.seed, level.levelIndex)

    private var currentState: ShapeBoardState = restoredState ?: level.initialState

    override val state: ShapeBoardState
        get() = currentState

    init {
        require(currentState.grid.size == level.initialState.grid.size) {
            "restored grid size ${currentState.grid.size} must match the level's ${level.initialState.grid.size}"
        }
        require(currentState.target == level.initialState.target) {
            "restored target ${currentState.target} must match the level's ${level.initialState.target}"
        }
    }

    override fun dispatch(action: ShapeBoardAction): GameActionResult<ShapeBoardState> {
        val before = currentState
        if (before.outcome != Outcome.RUNNING) {
            return GameActionResult(false, before, ShapeBoardRejections.GAME_FINISHED)
        }
        action as? ShapeBoardAction.Place ?: return GameActionResult(false, before, ShapeBoardRejections.UNKNOWN_OFFER)

        val offer = before.offers.firstOrNull { it.id == action.offerId }
            ?: return GameActionResult(false, before, ShapeBoardRejections.UNKNOWN_OFFER)
        if (action.rotation !in 0..ShapeCatalog.MAX_ROTATION) {
            return GameActionResult(false, before, ShapeBoardRejections.INVALID_ROTATION)
        }
        val footprint = ShapeCatalog.transformed(offer.shapeId, action.rotation)
        val cells = ShapeBoardRules.placementCells(footprint, GridPosition(action.row, action.column))
        if (!ShapeBoardRules.allInside(before.grid, cells)) {
            return GameActionResult(false, before, ShapeBoardRejections.OUT_OF_BOUNDS)
        }
        if (!ShapeBoardRules.canPlace(before.grid, cells)) {
            return GameActionResult(false, before, ShapeBoardRejections.CELL_OCCUPIED)
        }

        currentState = accepted(before, offer, cells)
        return GameActionResult(true, currentState, null)
    }

    override fun step(): GameStepResult<ShapeBoardState, ShapeBoardChange> =
        GameStepResult(currentState, emptyList())

    /** Atomic accepted transition: place, clear, score, refill, evaluate. */
    private fun accepted(
        before: ShapeBoardState,
        offer: ShapeOffer,
        cells: Set<GridPosition>,
    ): ShapeBoardState {
        val placed = ShapeBoardGrid(before.grid.size, before.grid.occupied + cells)
        val rows = ShapeBoardRules.fullRows(placed)
        val columns = ShapeBoardRules.fullColumns(placed)
        val cleared = ShapeBoardRules.clearedCells(before.grid, rows, columns)
        val remaining = ShapeBoardGrid(before.grid.size, placed.occupied - cleared)

        val lines = rows.size + columns.size
        val linesCleared = before.linesCleared + lines
        val score = before.score + ShapeBoardScoring.placementScore(cells.size) + ShapeBoardScoring.clearScore(lines)

        var offers = before.offers.filterNot { it.id == offer.id }
        var nextBagIndex = before.nextBagIndex
        if (offers.isEmpty()) {
            val refill = ShapeBag.refill(bagSeed, nextBagIndex)
            offers = refill.offers
            nextBagIndex = refill.nextBagIndex
        }

        val outcome = ShapeBoardOutcome.evaluate(before.target, linesCleared, remaining, offers)
        return ShapeBoardState(
            grid = remaining,
            offers = offers,
            nextBagIndex = nextBagIndex,
            target = before.target,
            score = score,
            linesCleared = linesCleared,
            placements = before.placements + 1,
            outcome = outcome,
        )
    }
}
