package com.thedirepack.shittygameapp.mechanics.drop

import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.mechanics.grid.GridItem

/**
 * Transient cell-to-owner index used while resolving a single drop step.
 *
 * It is scratch state for atomic body relocation inside [GridDropMechanic];
 * durable placement, removal, and movement of items on a board stay with the
 * mechanics-grid occupancy engine. It knows no game.
 */
internal class DropOccupancyIndex(items: List<GridItem<*>>) {

    private val ownerByCell = HashMap<GridPosition, String>()

    init {
        for (item in items) {
            for (cell in item.cells) {
                ownerByCell[cell] = item.id
            }
        }
    }

    /** True when [cell] is empty or belongs to the moving body [selfId] itself. */
    fun isFree(cell: GridPosition, selfId: String): Boolean {
        val owner = ownerByCell[cell] ?: return true
        return owner == selfId
    }

    /** Atomically hands a body's [from] cells over to its [to] cells. */
    fun relocate(itemId: String, from: Set<GridPosition>, to: Set<GridPosition>) {
        for (cell in from) {
            check(ownerByCell.remove(cell) == itemId) { "Cell $cell was not owned by $itemId" }
        }
        for (cell in to) {
            ownerByCell[cell] = itemId
        }
    }
}
