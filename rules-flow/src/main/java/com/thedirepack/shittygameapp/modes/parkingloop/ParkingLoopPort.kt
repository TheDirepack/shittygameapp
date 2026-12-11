package com.thedirepack.shittygameapp.modes.parkingloop

/**
 * A colored destination port standing on one ring slot with finite demand.
 * [remainingDemand] is the dynamic part; it decreases by one per delivered car and
 * never goes negative. Slot bounds are checked by [ParkingLoopState], which knows the
 * ring size.
 */
data class ParkingLoopPort(
    val id: String,
    val color: Int,
    val slot: Int,
    val remainingDemand: Int,
) {
    init {
        require(id.isNotBlank()) { "port id must not be blank" }
        require(color >= 1) { "port color must be a positive palette id" }
        require(remainingDemand >= 0) { "port demand must not be negative" }
    }
}
