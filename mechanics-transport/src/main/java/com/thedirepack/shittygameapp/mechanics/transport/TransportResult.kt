package com.thedirepack.shittygameapp.mechanics.transport

data class TransportResult<T>(
    val state: TransportState<T>,
    val changes: List<TransportChange>,
)
