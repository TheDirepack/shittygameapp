package com.thedirepack.shittygameapp.mechanics.dispatch

data class DispatchResult<T>(
    val accepted: Boolean,
    val state: DispatchSlots<T>,
    val slotIndex: Int? = null,
    val rejectionCode: String? = null,
) {
    init {
        require(accepted == (rejectionCode == null))
    }
}
