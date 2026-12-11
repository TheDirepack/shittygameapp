package com.thedirepack.shittygameapp.modes.roperelease

/**
 * Domain intents for `rope_release`. Dispatch takes intent ids, never screen
 * coordinates; the presentation layer maps taps to joint ids.
 */
sealed interface RopeReleaseAction {
    /** Cuts the named joint. Unknown or already-cut joints are rejected atomically. */
    data class CutJoint(val jointId: String) : RopeReleaseAction
}
