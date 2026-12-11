package com.thedirepack.shittygameapp.modes.parkingloop

/** A colored car waiting to enter the loop or currently circulating on it. */
data class ParkingLoopCar(
    val id: String,
    val color: Int,
) {
    init {
        require(id.isNotBlank()) { "car id must not be blank" }
        require(color >= 1) { "car color must be a positive palette id" }
    }
}
