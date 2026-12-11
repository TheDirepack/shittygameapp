package com.thedirepack.shittygameapp.modes.roperelease

import com.thedirepack.shittygameapp.core.GameActionResult
import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameStepResult
import com.thedirepack.shittygameapp.core.Outcome

/**
 * Authoritative `rope_release` controller.
 *
 * Rejection precedence for [dispatch]: `GAME_FINISHED` (terminal outcome), then
 * `JOINT_NOT_FOUND`, then `JOINT_ALREADY_CUT`. Rejections never change state.
 * An accepted cut atomically marks the joint cut and, when it was the last uncut
 * joint, releases the payload into free fall at its current position with zero
 * velocity.
 *
 * [step] advances the physics by exactly one fixed tick. While the payload is
 * suspended the step is a documented no-op returning no changes; once released,
 * each tick integrates gravity, resolves barrier collision, and evaluates
 * capture/loss. Terminal states make both dispatch and step inert no-ops.
 */
class RopeReleaseController(
    override val level: GameLevel<RopeReleaseState, RopeReleaseAction>,
    restoredState: RopeReleaseState? = null,
) : GameController<RopeReleaseState, RopeReleaseAction, RopeReleaseChange> {

    private var currentState: RopeReleaseState = restoredState ?: level.initialState

    override val state: RopeReleaseState
        get() = currentState

    override fun dispatch(action: RopeReleaseAction): GameActionResult<RopeReleaseState> {
        if (state.outcome != Outcome.RUNNING) {
            return GameActionResult(false, state, REJECTED_GAME_FINISHED)
        }
        return when (action) {
            is RopeReleaseAction.CutJoint -> dispatchCut(action.jointId)
        }
    }

    override fun step(): GameStepResult<RopeReleaseState, RopeReleaseChange> {
        if (state.outcome != Outcome.RUNNING || state.payload.phase != RopePayloadPhase.FALLING) {
            return GameStepResult(state, emptyList())
        }
        val advance = RopePhysics.advance(state)
        currentState = advance.state
        return GameStepResult(advance.state, advance.changes)
    }

    private fun dispatchCut(jointId: String): GameActionResult<RopeReleaseState> {
        val joint = state.joints.firstOrNull { it.id == jointId }
            ?: return GameActionResult(false, state, REJECTED_JOINT_NOT_FOUND)
        if (joint.cut) {
            return GameActionResult(false, state, REJECTED_JOINT_ALREADY_CUT)
        }
        val joints = state.joints.map { if (it.id == jointId) it.copy(cut = true) else it }
        val released = joints.all { it.cut }
        val payload = if (released) state.payload.copy(phase = RopePayloadPhase.FALLING) else state.payload
        currentState = state.copy(joints = joints, payload = payload)
        return GameActionResult(true, currentState)
    }

    companion object {
        const val REJECTED_GAME_FINISHED = "GAME_FINISHED"
        const val REJECTED_JOINT_NOT_FOUND = "JOINT_NOT_FOUND"
        const val REJECTED_JOINT_ALREADY_CUT = "JOINT_ALREADY_CUT"
    }
}
