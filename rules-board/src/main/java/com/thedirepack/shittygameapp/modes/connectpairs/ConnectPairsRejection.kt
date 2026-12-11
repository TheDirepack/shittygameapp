package com.thedirepack.shittygameapp.modes.connectpairs

/** Rejection codes returned in [com.thedirepack.shittygameapp.core.GameActionResult.rejectionCode]. */
object ConnectPairsRejection {
    const val GAME_FINISHED = "GAME_FINISHED"
    const val INVALID_PAIR = "INVALID_PAIR"
    const val OUT_OF_BOUNDS = "OUT_OF_BOUNDS"
    const val ALREADY_CONNECTED = "ALREADY_CONNECTED"
    const val NOT_AN_ENDPOINT = "NOT_AN_ENDPOINT"
    const val NOT_ADJACENT = "NOT_ADJACENT"
    const val BLOCKED_CELL = "BLOCKED_CELL"
    const val CELL_OCCUPIED = "CELL_OCCUPIED"
    const val NOTHING_TO_RETRACE = "NOTHING_TO_RETRACE"
    const val NOTHING_TO_ERASE = "NOTHING_TO_ERASE"
}
