package com.thedirepack.shittygameapp.modes.cargosort

/**
 * Rejection codes returned in [com.thedirepack.shittygameapp.core.GameActionResult.rejectionCode].
 *
 * Release decisions are evaluated in a fixed order: GAME_FINISHED, UNKNOWN_SOURCE,
 * EMPTY_SOURCE, RECEIVER_SLOT_BLOCKED (structural), ENTRANCE_BLOCKED (dynamic occupancy).
 */
object CargoSortRejection {
    const val GAME_FINISHED = "GAME_FINISHED"
    const val UNKNOWN_SOURCE = "UNKNOWN_SOURCE"
    const val EMPTY_SOURCE = "EMPTY_SOURCE"
    const val RECEIVER_SLOT_BLOCKED = "RECEIVER_SLOT_BLOCKED"
    const val ENTRANCE_BLOCKED = "ENTRANCE_BLOCKED"
}
