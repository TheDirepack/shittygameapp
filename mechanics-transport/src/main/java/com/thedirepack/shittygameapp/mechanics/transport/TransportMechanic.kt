package com.thedirepack.shittygameapp.mechanics.transport

interface TransportMechanic {
    fun <T> advance(state: TransportState<T>): TransportResult<T>
}
