package com.thedirepack.shittygameapp.mechanics.dispatch

/** Canonical first-free-slot dispatch and exactly-once slot release. */
class SlotDispatchMechanic : DispatchMechanic {
    override fun <T> dispatch(state: DispatchSlots<T>, job: DispatchJob<T>): DispatchResult<T> {
        if (state.jobs.filterNotNull().any { it.id == job.id }) {
            return DispatchResult(false, state, rejectionCode = "DUPLICATE_JOB")
        }
        val slot = state.jobs.indexOfFirst { it == null }
        if (slot < 0) return DispatchResult(false, state, rejectionCode = "SLOTS_FULL")
        return DispatchResult(true, state.copy(jobs = state.jobs.toMutableList().also { it[slot] = job }), slot)
    }

    override fun <T> release(state: DispatchSlots<T>, slotIndex: Int): DispatchResult<T> {
        if (slotIndex !in 0 until state.capacity) {
            return DispatchResult(false, state, rejectionCode = "INVALID_SLOT")
        }
        if (state.jobs[slotIndex] == null) {
            return DispatchResult(false, state, rejectionCode = "EMPTY_SLOT")
        }
        return DispatchResult(
            accepted = true,
            state = state.copy(jobs = state.jobs.toMutableList().also { it[slotIndex] = null }),
            slotIndex = slotIndex,
        )
    }
}
