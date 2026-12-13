package com.thedirepack.shittygameapp.modes.collectrun

/**
 * A collectible placed at a cell center (x = cellX + 0.5, y = cellY + 0.5).
 * Absorption is decided by squared distance against the collector's current absorb radius.
 */
data class CollectRunPickup(
    val id: String,
    val x: Double,
    val y: Double,
    val collected: Boolean = false,
    val points: Int = 1,
    val requiredLevel: Int = 1,
) {
    init {
        require(id.isNotBlank()) { "pickup id must not be blank" }
        require(x.isFinite() && y.isFinite()) { "pickup position must be finite" }
        require(points > 0) { "pickup points must be positive" }
        require(requiredLevel >= 1) { "pickup requiredLevel must be >= 1" }
    }
}
