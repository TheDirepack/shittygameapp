package com.thedirepack.shittygameapp.modes.sandpits

/** Horizontal slide direction for a receiver, one column per action. */
enum class SlideDirection(val delta: Int) {
    LEFT(-1),
    RIGHT(1),
}

/**
 * Player intents for sand-pits. Dispatching an action never moves grains; grains move only in
 * [com.thedirepack.shittygameapp.core.GameController.step].
 */
sealed interface SandPitsAction {
    /** Slide a receiver one column left or right along the rail. */
    data class MoveReceiver(val receiverId: String, val direction: SlideDirection) : SandPitsAction
}
