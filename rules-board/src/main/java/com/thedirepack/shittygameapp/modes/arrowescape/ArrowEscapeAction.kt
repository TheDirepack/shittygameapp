package com.thedirepack.shittygameapp.modes.arrowescape

/**
 * Domain intents for arrow-escape. [Tap] carries the arrow id, never screen coordinates;
 * a UI resolves a tap position to the arrow under it (or dispatches nothing for empty cells).
 */
sealed interface ArrowEscapeAction {
    val arrowId: String

    /** Remove the tapped arrow, allowed only while its swept path to the boundary is empty. */
    data class Tap(override val arrowId: String) : ArrowEscapeAction
}
