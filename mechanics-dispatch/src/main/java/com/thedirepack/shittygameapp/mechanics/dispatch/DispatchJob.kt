package com.thedirepack.shittygameapp.mechanics.dispatch

data class DispatchJob<T>(
    val id: String,
    val payload: T,
) {
    init {
        require(id.isNotBlank())
    }
}
