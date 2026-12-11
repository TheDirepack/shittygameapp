package com.thedirepack.shittygameapp.modes.parkingloop

/**
 * Stable change records for parking_loop ticks. Every tick reports all moves first, in
 * ascending from-slot order, followed by the deliveries in stable port list order.
 * Dispatches emit no change records (they only relocate one waiting car).
 */
sealed interface ParkingLoopChange {
    /** One car's synchronous advance from [fromSlot] to [toSlot]; wrap-around included. */
    data class CarMoved(
        val carId: String,
        val fromSlot: Int,
        val toSlot: Int,
    ) : ParkingLoopChange

    /** A port consumed a matching car: the car is removed and port demand decremented. */
    data class CarDelivered(
        val carId: String,
        val carColor: Int,
        val portId: String,
        val portColor: Int,
        val slot: Int,
    ) : ParkingLoopChange
}
