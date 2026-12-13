package com.thedirepack.shittygameapp.modes.collectrun

/** Collector position and declared movement intent. The pickup count is derived from the state, never stored here, so it cannot diverge. */
data class CollectRunPlayer(
    val x: Double,
    val y: Double,
    val intent: CollectRunDirection = CollectRunDirection.NONE,
    val vectorIntent: CollectRunAction.SetVectorIntent? = null,
) {
    init {
        require(x.isFinite() && y.isFinite()) { "player position must be finite" }
    }
}
