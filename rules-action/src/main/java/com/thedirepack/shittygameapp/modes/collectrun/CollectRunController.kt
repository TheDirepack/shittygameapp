package com.thedirepack.shittygameapp.modes.collectrun

import com.thedirepack.shittygameapp.core.GameActionResult
import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameStepResult
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.core.RejectionReason

/**
 * collect_run controller.
 *
 * Rejection order for [dispatch]: GAME_FINISHED (terminal outcome) → anything else is accepted.
 * Dispatching [CollectRunAction.SetIntent] only records intent; no position or pickup changes hands
 * there. Rejections never mutate state.
 *
 * [step] is the only place logical time advances. It increments [CollectRunState.tick], applies the
 * current intent at [CollectRunState.movePerStep] cells per step against wall/boundary collision
 * ([CollectRunRules.PLAYER_BODY_RADIUS]), then absorbs every in-range pickup in stable list order,
 * and finally re-evaluates the outcome. A step with intent [CollectRunDirection.NONE] is a legal
 * no-op that still advances the tick and can absorb pickups. On a terminal outcome the controller
 * returns the unchanged state with no changes.
 *
 * A restored state is used verbatim — its outcome is never recomputed — so restore cannot diverge
 * from the original run.
 */
class CollectRunController(
    override val level: GameLevel<CollectRunState, CollectRunAction>,
    restoredState: CollectRunState? = null,
) : GameController<CollectRunState, CollectRunAction, CollectRunChange> {

    private var currentState: CollectRunState

    init {
        val base = level.initialState
        if (restoredState != null) {
            require(restoredState.width == base.width && restoredState.height == base.height) {
                "restored state dimensions must match the level board"
            }
            require(restoredState.walls == base.walls) { "restored state walls must match the level board" }
            require(restoredState.growthThresholds == base.growthThresholds) { "restored growth thresholds must match the level" }
            require(restoredState.baseAbsorbRadius == base.baseAbsorbRadius &&
                restoredState.radiusPerLevel == base.radiusPerLevel &&
                restoredState.pickupRadius == base.pickupRadius &&
                restoredState.movePerStep == base.movePerStep,
            ) { "restored movement/absorb tuning must match the level" }
            require(restoredState.pickups.map { it.id } == base.pickups.map { it.id }) {
                "restored pickups must match the level pickups"
            }
            currentState = restoredState
        } else {
            currentState = base
        }
    }

    override val state: CollectRunState
        get() = currentState

    override fun dispatch(action: CollectRunAction): GameActionResult<CollectRunState> {
        val s = currentState
        if (s.outcome != Outcome.RUNNING) {
            return GameActionResult(accepted = false, state = s, rejectionCode = RejectionReason.GAME_FINISHED.name)
        }
        val next = when (action) {
            is CollectRunAction.SetIntent -> s.copy(player = s.player.copy(intent = action.direction))
        }
        currentState = next
        return GameActionResult(accepted = true, state = next)
    }

    override fun step(): GameStepResult<CollectRunState, CollectRunChange> {
        val s = currentState
        if (s.outcome != Outcome.RUNNING) {
            return GameStepResult(s, emptyList())
        }
        val changes = ArrayList<CollectRunChange>()
        var moved = s.player
        val intent = s.player.intent
        if (intent != CollectRunDirection.NONE) {
            val targetX = s.player.x + intent.dx * s.movePerStep
            val targetY = s.player.y + intent.dy * s.movePerStep
            if (CollectRunRules.circlePathHitsBlockedCell(
                    s,
                    s.player.x,
                    s.player.y,
                    targetX,
                    targetY,
                    CollectRunRules.PLAYER_BODY_RADIUS,
                )
            ) {
                changes += CollectRunChange.Blocked(intent)
            } else {
                changes += CollectRunChange.Moved(s.player.x, s.player.y, targetX, targetY)
                moved = s.player.copy(x = targetX, y = targetY)
            }
        }
        val movedState = s.copy(player = moved, tick = s.tick + 1)
        val (pickups, absorbed) = CollectRunRules.collectInRange(movedState)
        changes += absorbed
        val withPickups = movedState.copy(pickups = pickups)
        val outcome = CollectRunRules.evaluate(withPickups)
        val next = if (outcome == withPickups.outcome) withPickups else withPickups.copy(outcome = outcome)
        currentState = next
        return GameStepResult(next, changes)
    }
}
