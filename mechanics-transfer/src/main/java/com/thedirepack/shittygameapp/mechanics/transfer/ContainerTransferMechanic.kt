package com.thedirepack.shittygameapp.mechanics.transfer

/** Canonical atomic container transfer with compatibility and capacity checks. */
class ContainerTransferMechanic : TransferMechanic {
    override fun <T> transfer(
        source: Container<T>,
        destination: Container<T>,
        count: Int,
        policy: TransferPolicy<T>,
    ): TransferResult<T> {
        if (source.id == destination.id) return rejected(source, destination, "SAME_ENDPOINT")
        if (count <= 0) return rejected(source, destination, "INVALID_AMOUNT")
        if (count > source.contents.size) return rejected(source, destination, "INSUFFICIENT_CONTENT")
        val requested = source.contents.take(count)
        if (requested.any { !policy.canTransfer(it, source, destination) }) {
            return rejected(source, destination, "INCOMPATIBLE")
        }
        val freeCapacity = destination.capacity - destination.contents.size
        if (freeCapacity <= 0) return rejected(source, destination, "DESTINATION_FULL")
        val acceptedCount = minOf(count, freeCapacity)
        if (!policy.allowPartialTransfer() && acceptedCount < count) {
            return rejected(source, destination, "PARTIAL_NOT_ALLOWED")
        }
        val moved = requested.take(acceptedCount)
        return TransferResult(
            accepted = true,
            source = source.copy(contents = source.contents.drop(acceptedCount)),
            destination = destination.copy(contents = destination.contents + moved),
            moved = moved,
        )
    }

    private fun <T> rejected(
        source: Container<T>,
        destination: Container<T>,
        code: String,
    ): TransferResult<T> = TransferResult(false, source, destination, emptyList(), code)
}
