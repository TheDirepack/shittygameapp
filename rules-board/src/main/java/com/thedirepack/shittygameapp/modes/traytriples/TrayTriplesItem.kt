package com.thedirepack.shittygameapp.modes.traytriples

/**
 * A single item on the board (or in the tray once tapped).
 *
 * Items are single cells. [layer] is the stacking height within the [cellX]/[cellY]
 * column: the highest remaining [layer] in a column is exposed. [category] is the
 * match category; exactly three items of a category clear together.
 *
 * [lockRemaining] locks the item against tapping while it is positive. Every completed
 * triple thaws every still-locked board item by one, so a locked item becomes tappable
 * after that many triple clears. Locked items still occupy their cell and still cover
 * lower layers.
 */
data class TrayTriplesItem(
    val id: String,
    val category: Int,
    val cellX: Int,
    val cellY: Int,
    val layer: Int,
    val lockRemaining: Int = 0,
) {
    init {
        require(id.isNotBlank()) { "item id must not be blank" }
        require(layer >= 0) { "layer must be >= 0" }
        require(lockRemaining >= 0) { "lock remaining must be non-negative" }
    }

    /** True while the item cannot be tapped. */
    val isLocked: Boolean get() = lockRemaining > 0

    /**
     * True when both items describe the same board slot with the same category and
     * stacking layer. The lock count is mutable gameplay state and is not compared,
     * so a restored item may be thawed relative to the level definition.
     */
    fun sameDefinitionAs(other: TrayTriplesItem): Boolean =
        id == other.id &&
            category == other.category &&
            cellX == other.cellX &&
            cellY == other.cellY &&
            layer == other.layer
}
