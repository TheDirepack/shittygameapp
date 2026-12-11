package com.thedirepack.shittygameapp.modes.cargosort

/**
 * Domain intents for cargo_sort. Actions name sources by id, never screen coordinates.
 */
sealed interface CargoSortAction {
    /**
     * Release the next bounded batch from the named source onto the loop: the maximal
     * front run of equal colors capped at the level's batch size, placed with the queue
     * front at the source's entrance slot. Rejected without mutation when the source is
     * unknown or drained, when a target slot is a receiver slot, or when the loading zone
     * is occupied.
     */
    data class Release(val sourceId: String) : CargoSortAction
}
