package com.thedirepack.shittygameapp.modes.roperelease

/**
 * Optional collectible target placed inside [RopeWorld]. Collected at most once
 * when the payload circle touches or overlaps the collectible circle.
 */
data class RopeCollectible(
    val id: String,
    val x: Long,
    val y: Long,
    val radius: Long = units(5),
) {
    init {
        require(id.isNotBlank()) { "collectible id must not be blank" }
        require(radius > 0L) { "collectible $id radius must be positive" }
    }
}
