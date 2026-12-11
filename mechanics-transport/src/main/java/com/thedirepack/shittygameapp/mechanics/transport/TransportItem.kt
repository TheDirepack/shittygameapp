package com.thedirepack.shittygameapp.mechanics.transport

data class TransportItem<T>(
    val id: String,
    val payload: T,
    val position: Int,
) {
    init {
        require(id.isNotBlank())
        require(position >= 0)
    }
}
