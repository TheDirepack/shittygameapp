package com.thedirepack.shittygameapp.modes.traytriples

/**
 * A single item on the board (or in the tray once tapped).
 *
 * Items are single cells. [layer] is the stacking height within the [cellX]/[cellY]
 * column: the highest remaining [layer] in a column is exposed. [category] is the
 * match category; exactly three items of a category clear together.
 */
data class TrayTriplesItem(
    val id: String,
    val category: Int,
    val cellX: Int,
    val cellY: Int,
    val layer: Int,
) {
    init {
        require(id.isNotBlank()) { "item id must not be blank" }
        require(layer >= 0) { "layer must be >= 0" }
    }
}
