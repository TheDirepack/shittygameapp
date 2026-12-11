package com.thedirepack.shittygameapp.modes.arrowescape

/** Stable machine-readable rejection codes carried by [com.thedirepack.shittygameapp.core.GameActionResult.rejectionCode]. */
enum class ArrowEscapeRejection {
    /** The game is already terminal; no further actions are accepted. */
    GAME_FINISHED,

    /** No arrow with the requested id exists (unknown or already removed). */
    ARROW_NOT_FOUND,

    /** At least one cell of the swept path to the boundary is occupied; nothing changed. */
    SWEEP_BLOCKED,
    ;

    val code: String get() = name
}
