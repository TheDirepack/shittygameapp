package com.thedirepack.shittygameapp.modes.sandpits

/**
 * Accounting report for the grain-conservation invariant:
 *
 *   initial = field + inFlight + received + declaredLoss
 *
 * In this engine a grain moves atomically from the field into a receiver (or to the
 * declared-loss counter) within a single step, so [inFlight] is always zero at state
 * boundaries. It is reported explicitly so the conservation equation holds verbatim.
 */
data class GrainConservation(
    val initial: Int,
    val field: Int,
    val inFlight: Int,
    val received: Int,
    val declaredLoss: Int,
) {
    val balanced: Boolean
        get() = initial == (this.field + inFlight + received + declaredLoss)
}
