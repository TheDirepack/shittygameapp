package com.thedirepack.shittygameapp.modes.traytriples

/**
 * Exposure and triple-clearing rules. Pure functions over the immutable state; all
 * mutation happens by value in the controller.
 */
internal object TrayTriplesRules {
    /** Maximum number of items the tray holds. A tap that leaves the tray full loses. */
    const val TRAY_CAPACITY: Int = 7

    /** Ids of items with no higher-layer item sharing their cell. */
    fun exposedIds(boardItems: List<TrayTriplesItem>): Set<String> {
        val topByCell = HashMap<Long, TrayTriplesItem>()
        for (item in boardItems) {
            val key = cellKey(item.cellX, item.cellY)
            val current = topByCell[key]
            if (current == null || item.layer > current.layer) {
                topByCell[key] = item
            }
        }
        return topByCell.values.mapTo(HashSet()) { it.id }
    }

    fun isExposed(item: TrayTriplesItem, boardItems: List<TrayTriplesItem>): Boolean =
        boardItems.none {
            it.cellX == item.cellX && it.cellY == item.cellY && it.layer > item.layer
        }

    /**
     * Thaws every still-locked item by one layer. Called once per accepted tap that
     * completed at least one triple; ids and order are preserved so exposure and the
     * remaining lock count stay deterministic.
     */
    fun thawLocked(boardItems: List<TrayTriplesItem>): List<TrayTriplesItem> =
        boardItems.map { item ->
            if (item.lockRemaining > 0) item.copy(lockRemaining = item.lockRemaining - 1) else item
        }

    /**
     * Clears every complete category triple in [tray], repeating until none remain.
     * When several categories are complete at once, the lowest category value clears
     * first; within a category the earliest-tapped triple (lowest tray indices) clears.
     * Deterministic for a given input tray.
     */
    fun resolveTriples(tray: List<TrayTriplesItem>): List<TrayTriplesItem> {
        val remaining = tray.toMutableList()
        while (true) {
            val byCategory = remaining.groupBy { it.category }
            val target = byCategory.keys.sorted().firstOrNull { byCategory.getValue(it).size >= 3 } ?: break
            val triple = byCategory.getValue(target).take(3).toSet()
            remaining.removeAll(triple)
        }
        return remaining.toList()
    }

    private fun cellKey(x: Int, y: Int): Long = (x.toLong() shl 32) or (y.toLong() and 0xffffffffL)
}
