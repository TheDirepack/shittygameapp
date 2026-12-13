package com.thedirepack.shittygameapp.modes.roperelease

/** Axis a barrier contact was resolved on. */
enum class RopeContactAxis { HORIZONTAL, VERTICAL }

/**
 * Stable change records emitted by `rope_release` steps, ordered by resolution
 * order within a tick: horizontal sweep, vertical sweep, then outcome records.
 */
sealed interface RopeReleaseChange {
    /** Payload movement was clamped on the named barrier face during the sweep. */
    data class BarrierContact(
        val barrierId: String,
        val axis: RopeContactAxis,
        val tick: Int,
    ) : RopeReleaseChange

    /** Payload touched an uncollected collectible; recorded at most once per id. */
    data class CollectibleCollected(
        val collectibleId: String,
        val tick: Int,
        val collectedCount: Int,
    ) : RopeReleaseChange

    /** Payload center entered the receiver; the run is won. */
    data class PayloadCaptured(
        val receiverId: String,
        val tick: Int,
        val flightTicks: Int,
    ) : RopeReleaseChange

    /** Payload was lost for the stated reason. */
    data class PayloadLost(
        val reason: RopeLossReason,
        val tick: Int,
        val flightTicks: Int,
    ) : RopeReleaseChange
}
