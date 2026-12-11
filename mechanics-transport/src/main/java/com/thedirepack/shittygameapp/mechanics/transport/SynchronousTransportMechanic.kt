package com.thedirepack.shittygameapp.mechanics.transport

/** Canonical old-state synchronous movement, including full-ring rotation. */
class SynchronousTransportMechanic : TransportMechanic {
    override fun <T> advance(state: TransportState<T>): TransportResult<T> {
        val changes = state.items.mapNotNull { item ->
            val next = nextPosition(state, item.position) ?: return@mapNotNull null
            TransportChange(item.id, item.position, next)
        }
        val nextById = changes.associate { it.itemId to it.toPosition }
        val nextItems = state.items.map { item ->
            val next = nextById[item.id]
            if (next == null) item else item.copy(position = next)
        }
        if (nextItems.map { it.position }.distinct().size != nextItems.size) {
            return TransportResult(state, emptyList())
        }
        return TransportResult(state.copy(items = nextItems), changes)
    }

    private fun nextPosition(state: TransportState<*>, position: Int): Int? =
        when {
            position + 1 < state.path.slotCount -> position + 1
            state.path.loop -> 0
            else -> null
        }
}
