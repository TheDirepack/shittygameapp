package com.thedirepack.shittygameapp.mechanics.dispatch

interface DispatchMechanic {
    fun <T> dispatch(state: DispatchSlots<T>, job: DispatchJob<T>): DispatchResult<T>

    fun <T> release(state: DispatchSlots<T>, slotIndex: Int): DispatchResult<T>
}
