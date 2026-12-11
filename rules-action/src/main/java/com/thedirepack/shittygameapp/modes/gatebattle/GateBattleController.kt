package com.thedirepack.shittygameapp.modes.gatebattle

import com.thedirepack.shittygameapp.core.GameActionResult
import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameStepResult
import com.thedirepack.shittygameapp.core.Outcome

/**
 * Rules for gate battle.
 *
 * Dispatch accepts domain intents (gate selection, firing) atomically: a
 * rejected action returns the exact previous state instance and never mutates.
 *
 * One [step] is one fixed tick, resolved in this stable order:
 * 1. Slots resolve from the exit (last slot) backwards, so every group
 *    advances exactly one position per tick and never collides with the
 *    group ahead of it.
 * 2. When a group leaves its slot, that slot's assigned gate applies exactly
 *    once (empty slot = identity). A processed strength of zero dissolves the
 *    group immediately: it is removed without damage and its slot frees up
 *    within the same tick.
 * 3. A group leaving the last slot damages the current wave exactly once:
 *    `amount = min(strength, defense)`, and excess strength is never carried
 *    to later waves. Destroying the last wave wins immediately; the rest of
 *    the pipeline is abandoned without further effects.
 * 4. End conditions are evaluated after resolution. Win takes precedence:
 *    a last shot that destroys the last wave is a win even though the player
 *    is simultaneously out of resources. Otherwise the game is lost when the
 *    shot budget is empty, the pipeline is empty, and waves still stand.
 *
 * Gate order is slot order; reassigning a slot while a group waits inside it
 * is legal and changes what that group receives when it advances.
 *
 * Terminal states reject every gameplay action (`GAME_FINISHED`) without
 * mutation, and [step] is a documented no-op returning the same instance.
 */
class GateBattleController(
    override val level: GameLevel<GateBattleState, GateBattleAction>,
    initialState: GateBattleState,
) : GameController<GateBattleState, GateBattleAction, GateBattleChange> {

    private var currentState: GateBattleState = initialState

    override val state: GateBattleState
        get() = currentState

    override fun dispatch(action: GateBattleAction): GameActionResult<GateBattleState> {
        val current = currentState
        if (current.outcome != Outcome.RUNNING) {
            return rejected(current, REJECTION_FINISHED)
        }
        return when (action) {
            is GateBattleAction.AssignGate -> dispatchAssignGate(current, action)
            is GateBattleAction.ClearGate -> dispatchClearGate(current, action)
            GateBattleAction.Fire -> dispatchFire(current)
        }
    }

    override fun step(): GameStepResult<GateBattleState, GateBattleChange> {
        val current = currentState
        if (current.outcome != Outcome.RUNNING) {
            return GameStepResult(current, emptyList())
        }

        val changes = mutableListOf<GateBattleChange>()
        var groups = current.groups
        var defenses = current.waveDefenses
        var wavesDestroyed = current.wavesDestroyed
        var damageDealt = current.damageDealt
        var dissolvedCount = current.dissolvedCount
        var outcome = current.outcome

        for (slot in current.trackSlots - 1 downTo GateBattleState.ENTRANCE_SLOT) {
            val group = groups.firstOrNull { it.slot == slot } ?: continue
            val gate = current.assignedGates[slot]
                ?.let { gateId -> current.availableGates.first { it.id == gateId } }
            val processed = GateMath.process(group.strength, gate, current.strengthCap)
            groups = groups.filterNot { it.id == group.id }
            when {
                processed <= 0 -> {
                    dissolvedCount += 1
                    changes += GateBattleChange.GroupDissolved(group.id, slot)
                }
                slot == current.trackSlots - 1 -> {
                    val defense = defenses.first()
                    val amount = minOf(processed, defense)
                    val remaining = defense - amount
                    defenses = if (remaining > 0) listOf(remaining) + defenses.drop(1) else defenses.drop(1)
                    damageDealt += amount
                    changes += GateBattleChange.DamageDealt(group.id, wavesDestroyed, amount, remaining)
                    if (remaining == 0) {
                        wavesDestroyed += 1
                        changes += GateBattleChange.WaveDestroyed(wavesDestroyed - 1)
                        if (defenses.isEmpty()) {
                            groups = emptyList()
                            outcome = Outcome.WON
                            changes += GateBattleChange.GameWon
                            break
                        }
                    }
                }
                else -> {
                    groups = groups + group.copy(slot = slot + 1, strength = processed)
                    changes += GateBattleChange.GroupAdvanced(group.id, slot, slot + 1, processed)
                }
            }
        }

        if (outcome == Outcome.RUNNING && current.shotsRemaining == 0 && groups.isEmpty()) {
            outcome = Outcome.LOST
            changes += GateBattleChange.GameLost
        }

        currentState = current.copy(
            groups = groups,
            waveDefenses = defenses,
            wavesDestroyed = wavesDestroyed,
            damageDealt = damageDealt,
            dissolvedCount = dissolvedCount,
            tick = current.tick + 1,
            outcome = outcome,
        )
        return GameStepResult(currentState, changes)
    }

    private fun dispatchAssignGate(
        current: GateBattleState,
        action: GateBattleAction.AssignGate,
    ): GameActionResult<GateBattleState> {
        if (action.slot !in 0 until current.trackSlots) {
            return rejected(current, REJECTION_SLOT_OUT_OF_BOUNDS)
        }
        val gate = current.availableGates.firstOrNull { it.id == action.gateId }
            ?: return rejected(current, REJECTION_UNKNOWN_GATE)
        val assigned = current.assignedGates.toMutableList()
        assigned[action.slot] = gate.id
        val next = current.copy(assignedGates = assigned.toList())
        currentState = next
        return accepted(next)
    }

    private fun dispatchClearGate(
        current: GateBattleState,
        action: GateBattleAction.ClearGate,
    ): GameActionResult<GateBattleState> {
        if (action.slot !in 0 until current.trackSlots) {
            return rejected(current, REJECTION_SLOT_OUT_OF_BOUNDS)
        }
        val assigned = current.assignedGates.toMutableList()
        assigned[action.slot] = null
        val next = current.copy(assignedGates = assigned.toList())
        currentState = next
        return accepted(next)
    }

    private fun dispatchFire(current: GateBattleState): GameActionResult<GateBattleState> {
        if (current.shotsRemaining <= 0) {
            return rejected(current, REJECTION_NO_SHOTS)
        }
        if (current.groups.any { it.slot == GateBattleState.ENTRANCE_SLOT }) {
            return rejected(current, REJECTION_ENTRANCE_OCCUPIED)
        }
        val group = InFlightGroup(
            id = groupId(current.firedCount),
            slot = GateBattleState.ENTRANCE_SLOT,
            strength = current.baseStrength,
        )
        val next = current.copy(
            shotsRemaining = current.shotsRemaining - 1,
            groups = current.groups + group,
            firedCount = current.firedCount + 1,
        )
        currentState = next
        return accepted(next)
    }

    private fun groupId(firedIndex: Int): String = "g$firedIndex"

    private fun accepted(state: GateBattleState): GameActionResult<GateBattleState> =
        GameActionResult(accepted = true, state = state, rejectionCode = null)

    private fun rejected(state: GateBattleState, code: String): GameActionResult<GateBattleState> =
        GameActionResult(accepted = false, state = state, rejectionCode = code)

    companion object {
        const val REJECTION_FINISHED = "GAME_FINISHED"
        const val REJECTION_SLOT_OUT_OF_BOUNDS = "SLOT_OUT_OF_BOUNDS"
        const val REJECTION_UNKNOWN_GATE = "UNKNOWN_GATE"
        const val REJECTION_NO_SHOTS = "NO_SHOTS"
        const val REJECTION_ENTRANCE_OCCUPIED = "ENTRANCE_OCCUPIED"
    }
}
