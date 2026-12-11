package com.thedirepack.shittygameapp.mechanics.transfer

interface TransferMechanic {
    fun <T> transfer(
        source: Container<T>,
        destination: Container<T>,
        count: Int,
        policy: TransferPolicy<T>,
    ): TransferResult<T>
}
