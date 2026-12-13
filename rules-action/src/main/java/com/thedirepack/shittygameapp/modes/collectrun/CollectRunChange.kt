package com.thedirepack.shittygameapp.modes.collectrun

/**
 * Stable change records emitted by a fixed-step [com.thedirepack.shittygameapp.core.GameController.step].
 * Dispatch rejections are reported through GameActionResult and never appear here.
 */
sealed interface CollectRunChange {
    /** The collector moved from one position to another (positions are cell-center based, may be fractional). */
    data class Moved(val fromX: Double, val fromY: Double, val toX: Double, val toY: Double) : CollectRunChange

    /** The intended move was blocked by a wall or the board boundary; the collector did not move. */
    data class Blocked(val direction: CollectRunDirection) : CollectRunChange

    /** A vector movement was blocked on at least one axis. */
    data class VectorBlocked(val x: Double, val y: Double) : CollectRunChange

    /** A pickup was absorbed. [collected] is the total number of pickups absorbed so far, [growthLevel] the resulting growth level. */
    data class PickupCollected(val pickupId: String, val x: Double, val y: Double, val collected: Int, val growthLevel: Int) : CollectRunChange
}
