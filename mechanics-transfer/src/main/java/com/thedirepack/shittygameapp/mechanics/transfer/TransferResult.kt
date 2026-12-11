package com.thedirepack.shittygameapp.mechanics.transfer

data class TransferResult<T>(
    val accepted: Boolean,
    val source: Container<T>,
    val destination: Container<T>,
    val moved: List<T>,
    val rejectionCode: String? = null,
) {
    init {
        require(accepted == (rejectionCode == null))
    }
}
