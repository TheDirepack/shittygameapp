package com.thedirepack.shittygameapp.modes.stacksort

/** Rejection codes returned in [com.thedirepack.shittygameapp.core.GameActionResult.rejectionCode]. */
object StackSortRejection {
    const val GAME_FINISHED = "GAME_FINISHED"
    const val INVALID_STACK_INDEX = "INVALID_STACK_INDEX"
    const val SELF_TRANSFER = "SELF_TRANSFER"
    const val EMPTY_SOURCE = "EMPTY_SOURCE"
    const val FULL_DESTINATION = "FULL_DESTINATION"
    const val MISMATCHED_COLOR = "MISMATCHED_COLOR"
    const val NOTHING_TO_UNDO = "NOTHING_TO_UNDO"
}
