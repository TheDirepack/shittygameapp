package com.thedirepack.shittygameapp.modes.nodecapture

import com.thedirepack.shittygameapp.core.GameActionResult
import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameStepResult
import com.thedirepack.shittygameapp.core.Outcome

/**
 * Controller for the node-capture mode.
 *
 * Rejection order: GAME_FINISHED, then the per-action checks of
 * [NodeCaptureRules.launchRejection] / [NodeCaptureRules.cancelRejection]. Rejected actions never
 * mutate state. Accepted actions are atomic: the new state (sorted links, incremented move count)
 * is produced in one step.
 *
 * [step] runs the fixed pipeline documented on [NodeCaptureRules.advance]; the local rival is
 * consulted on the post-launch state of every NODE_CAPTURE_RIVAL_DECISION_TICKS-th tick and its
 * action is validated like a player dispatch before being applied. Terminal states reject new
 * gameplay actions and step is a no-op on them.
 *
 * Restore semantics: a supplied [restoredState] is taken verbatim — nodes, links, in-flight
 * packets with their launch/arrival ticks, tick, next launch sequence, move count and outcome.
 * Terminal outcomes are never recomputed during restore. The rival policy is a pure function of
 * the state, so a restored run continues identically.
 */
class NodeCaptureController(
    override val level: GameLevel<NodeCaptureState, NodeCaptureAction>,
    restoredState: NodeCaptureState? = null,
) : GameController<NodeCaptureState, NodeCaptureAction, NodeCaptureChange> {

    private var currentState: NodeCaptureState = restoredState ?: level.initialState

    override val state: NodeCaptureState
        get() = currentState

    override fun dispatch(action: NodeCaptureAction): GameActionResult<NodeCaptureState> {
        val s = currentState
        if (s.outcome != Outcome.RUNNING) {
            return rejected(s, NODE_CAPTURE_REJECTION_GAME_FINISHED)
        }
        return when (action) {
            is NodeCaptureAction.Launch -> {
                val rejection = NodeCaptureRules.launchRejection(s, action.from, action.to, NodeCaptureOwner.PLAYER)
                    ?: return accepted(
                        s.copy(
                            links = NodeCaptureRules.withLink(
                                s.links,
                                NodeCaptureLink(action.from, action.to, NodeCaptureOwner.PLAYER),
                            ),
                            movesMade = s.movesMade + 1,
                        ),
                    )
                rejected(s, rejection)
            }
            is NodeCaptureAction.CancelLink -> {
                val rejection = NodeCaptureRules.cancelRejection(s, action.from, action.to, NodeCaptureOwner.PLAYER)
                    ?: return accepted(
                        s.copy(
                            links = NodeCaptureRules.withoutLink(s.links, action.from, action.to),
                            movesMade = s.movesMade + 1,
                        ),
                    )
                rejected(s, rejection)
            }
        }
    }

    override fun step(): GameStepResult<NodeCaptureState, NodeCaptureChange> {
        val s = currentState
        if (s.outcome != Outcome.RUNNING) {
            return GameStepResult(s, emptyList())
        }
        val tick = NodeCaptureRules.advance(s) { midState ->
            if (midState.tick % NODE_CAPTURE_RIVAL_DECISION_TICKS == 0) {
                NodeCaptureRival.decide(midState)
            } else {
                null
            }
        }
        currentState = tick.state
        return GameStepResult(tick.state, tick.changes)
    }

    private fun accepted(newState: NodeCaptureState): GameActionResult<NodeCaptureState> {
        currentState = newState
        return GameActionResult(accepted = true, state = newState, rejectionCode = null)
    }

    private fun rejected(s: NodeCaptureState, code: String): GameActionResult<NodeCaptureState> =
        GameActionResult(accepted = false, state = s, rejectionCode = code)
}
