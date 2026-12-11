package com.thedirepack.shittygameapp.modes.gatebattle

/**
 * Player intents. Domain-level only (slot indices and gate ids), never screen
 * coordinates: the UI layer maps input onto these actions.
 */
sealed interface GateBattleAction {
    /**
     * Selects an arithmetic modifier gate for a track slot, replacing whatever
     * the slot held. The new gate applies to every group that leaves the slot
     * from now on, including groups already waiting inside it.
     */
    data class AssignGate(val slot: Int, val gateId: String) : GateBattleAction

    /** Empties a track slot so it becomes a pass-through (identity) gate. */
    data class ClearGate(val slot: Int) : GateBattleAction

    /**
     * Firing intent: spends one shot and enters a fresh group of the level's
     * base strength into the entrance slot (slot 0). Rejected when out of
     * shots or when the entrance slot is still occupied.
     */
    data object Fire : GateBattleAction
}
