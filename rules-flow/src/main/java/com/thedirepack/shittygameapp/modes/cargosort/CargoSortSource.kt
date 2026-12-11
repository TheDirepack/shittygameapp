package com.thedirepack.shittygameapp.modes.cargosort

/**
 * A fixed source dock feeding cargo onto the loop.
 *
 * [entranceSlot] is the loop slot where released batches enter: the queue front is placed
 * exactly there and each following box one slot further behind it (against the direction
 * of travel), so the queue keeps its order and the front box reaches every downstream
 * receiver first. [queue] holds the colors still waiting to be released, front first; it
 * shrinks as batches are released and is the only mutable part of a source.
 */
data class CargoSortSource(
    val id: String,
    val entranceSlot: Int,
    val queue: List<Int>,
)
