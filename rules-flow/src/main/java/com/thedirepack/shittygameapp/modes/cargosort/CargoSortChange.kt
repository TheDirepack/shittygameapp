package com.thedirepack.shittygameapp.modes.cargosort

/**
 * Stable change records for cargo_sort.
 *
 * [CargoSortController.step] emits the automatic work in a stable order: one [Moved] per
 * travelling box in ascending from-slot order, then one [Delivered] per consumption in
 * stable receiver order. Releases happen inside
 * [com.thedirepack.shittygameapp.core.GameController.dispatch], whose result carries no
 * change list; [Released] is the vocabulary for that work and is observable through the
 * returned state diff.
 */
sealed interface CargoSortChange {
    /** A batch of [count] boxes of [color] left [sourceId] (recorded for dispatched work). */
    data class Released(
        val sourceId: String,
        val color: Int,
        val count: Int,
    ) : CargoSortChange

    /** One box moved one slot forward, from [fromSlot] to [toSlot]. */
    data class Moved(
        val fromSlot: Int,
        val toSlot: Int,
        val color: Int,
    ) : CargoSortChange

    /** A box of [color] was consumed by the named receiver; demand and delivered advanced. */
    data class Delivered(
        val receiverId: String,
        val color: Int,
    ) : CargoSortChange
}
