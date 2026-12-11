package com.thedirepack.shittygameapp.mechanics.dispatch

data class DispatchSlots<T>(
    val jobs: List<DispatchJob<T>?>,
    val capacity: Int,
) {
    init {
        require(capacity > 0)
        require(jobs.size == capacity)
        require(jobs.filterNotNull().map { it.id }.distinct().size == jobs.filterNotNull().size)
    }
}
