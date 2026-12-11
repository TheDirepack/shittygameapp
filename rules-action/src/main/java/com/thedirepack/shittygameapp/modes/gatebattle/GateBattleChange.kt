package com.thedirepack.shittygameapp.modes.gatebattle

/**
 * Explicit, stable change records emitted by [GateBattleController.step].
 *
 * Records appear in resolution order: slots resolve from the exit backwards,
 * so a group leaving the track is always reported before groups behind it
 * advance. Terminal records are last.
 */
sealed interface GateBattleChange {
    /** A group advanced one slot after gate [GateBattleChange.GroupAdvanced.strength] was applied. */
    data class GroupAdvanced(
        val groupId: String,
        val fromSlot: Int,
        val toSlot: Int,
        val strength: Int,
    ) : GateBattleChange

    /** A zero-strength group dissolved at [slot] without damaging anything. */
    data class GroupDissolved(
        val groupId: String,
        val slot: Int,
    ) : GateBattleChange

    /**
     * A group leaving the track damaged wave [waveIndex] exactly once.
     * Excess strength is never carried to later waves.
     */
    data class DamageDealt(
        val groupId: String,
        val waveIndex: Int,
        val amount: Int,
        val defenseRemaining: Int,
    ) : GateBattleChange

    /** Wave [waveIndex] reached zero defense. */
    data class WaveDestroyed(val waveIndex: Int) : GateBattleChange

    /** All waves are destroyed; declared before any loss condition. */
    data object GameWon : GateBattleChange

    /** Out of shots with nothing in flight while waves still stand. */
    data object GameLost : GateBattleChange
}
