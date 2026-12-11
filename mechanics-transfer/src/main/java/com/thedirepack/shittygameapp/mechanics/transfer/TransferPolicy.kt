package com.thedirepack.shittygameapp.mechanics.transfer

interface TransferPolicy<T> {
    fun canTransfer(item: T, source: Container<T>, destination: Container<T>): Boolean

    fun allowPartialTransfer(): Boolean = true
}
