package com.thedirepack.shittygameapp.mechanics.transport

data class TransportState<T>(
    val path: TransportPath,
    val items: List<TransportItem<T>>,
) {
    init {
        require(path.slotCount > 0)
        require(items.map { it.id }.distinct().size == items.size)
        require(items.map { it.position }.distinct().size == items.size)
        require(items.all { it.position in 0 until path.slotCount })
    }
}
