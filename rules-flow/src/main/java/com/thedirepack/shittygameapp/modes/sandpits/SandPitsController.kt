package com.thedirepack.shittygameapp.modes.sandpits

import com.thedirepack.shittygameapp.core.GameActionResult
import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameStepResult
import com.thedirepack.shittygameapp.core.Outcome

/**
 * Sand-pits runtime. Immutable snapshots: every accessor returns a [SandPitsState] value.
 *
 * Rejection order for [dispatch]: GAME_FINISHED (terminal outcome) → UNKNOWN_RECEIVER →
 * MOVE_OUT_OF_BOUNDS → MOVE_BLOCKED. Rejections never change state. An accepted dispatch
 * slides the receiver one column; grains never move during dispatch. Dispatching an action on a
 * terminal outcome is rejected and never mutates state.
 *
 * [step] advances every grain by at most one cell, bottom-up, with the documented lateral
 * tie-break (down, then down-left, then down-right). Outcome is re-evaluated after every
 * accepted dispatch and every step. A restored state is taken exactly as given — its outcome
 * is preserved, not recomputed, so restore cannot diverge from the original run.
 *
 * The [motion] and [collection] policies are the integration call sites for shared mechanics
 * (see docs/MECHANICS_API.md): the default motion is direct-down with a down-left/down-right
 * tie-break that the shared cardinal drop mechanic does not express, and the collection policy
 * owns only sand-pit matching/fullness semantics.
 */
class SandPitsController(
    override val level: GameLevel<SandPitsState, SandPitsAction>,
    restoredState: SandPitsState? = null,
    private val motion: GrainMotionPolicy = GrainMotionPolicy.DOWNWARD,
    private val collection: ReceiverCollectionPolicy = ReceiverCollectionPolicy.COLOR_MATCH,
) : GameController<SandPitsState, SandPitsAction, SandPitsChange> {
    private var currentState: SandPitsState = restoredState ?: level.initialState

    override val state: SandPitsState
        get() = currentState

    init {
        restoredState?.let { restored ->
            require(
                restored.width == level.initialState.width && restored.height == level.initialState.height,
            ) { "restored field dimensions must match the level field" }
        }
    }

    override fun dispatch(action: SandPitsAction): GameActionResult<SandPitsState> {
        val s = currentState
        if (s.outcome != Outcome.RUNNING) {
            return reject(s, SandPitsRejection.GAME_FINISHED)
        }
        return when (action) {
            is SandPitsAction.MoveReceiver -> {
                val receiver = s.receivers.firstOrNull { it.id == action.receiverId }
                    ?: return reject(s, SandPitsRejection.UNKNOWN_RECEIVER)
                val newColumn = receiver.column + action.direction.delta
                if (newColumn < 0 || newColumn + receiver.mouthWidth > s.width) {
                    return reject(s, SandPitsRejection.MOVE_OUT_OF_BOUNDS)
                }
                val blocked = s.receivers.any { other ->
                    other.id != receiver.id &&
                        other.column < newColumn + receiver.mouthWidth &&
                        newColumn < other.column + other.mouthWidth
                }
                if (blocked) {
                    return reject(s, SandPitsRejection.MOVE_BLOCKED)
                }
                val moved = receiver.copy(column = newColumn)
                val reordered = s.receivers.map { if (it.id == receiver.id) moved else it }
                    .sortedBy { it.column }
                val next = s.copy(receivers = reordered, outcome = Outcome.RUNNING)
                    .let { it.copy(outcome = SandPitsOutcome.evaluate(it)) }
                currentState = next
                GameActionResult(accepted = true, state = next)
            }
        }
    }

    override fun step(): GameStepResult<SandPitsState, SandPitsChange> {
        val s = currentState
        if (s.outcome != Outcome.RUNNING) {
            return GameStepResult(s, emptyList())
        }
        val (next, changes) = SandPitsStepResolver.resolve(s, motion, collection)
        currentState = next
        return GameStepResult(next, changes)
    }

    private fun reject(state: SandPitsState, code: String): GameActionResult<SandPitsState> =
        GameActionResult(accepted = false, state = state, rejectionCode = code)
}
