package com.thedirepack.shittygameapp.modes.sandpits

/** Stable machine-readable rejection codes for sand-pits dispatches. */
object SandPitsRejection {
    /** The game already reached a terminal outcome; no further actions are accepted. */
    const val GAME_FINISHED = "GAME_FINISHED"

    /** No receiver with the requested id exists. */
    const val UNKNOWN_RECEIVER = "UNKNOWN_RECEIVER"

    /** The slide would push the receiver outside the rail (field width bounds). */
    const val MOVE_OUT_OF_BOUNDS = "MOVE_OUT_OF_BOUNDS"

    /** The slide would overlap another receiver. */
    const val MOVE_BLOCKED = "MOVE_BLOCKED"
}
