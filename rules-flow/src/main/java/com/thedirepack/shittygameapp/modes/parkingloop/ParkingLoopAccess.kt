package com.thedirepack.shittygameapp.modes.parkingloop

/**
 * Access predicate over the finite source cars: only the head of the source queue is
 * accessible for dispatch. Cars behind it wait until every car ahead has entered the
 * loop. Kept as a separate pure policy point so the queue discipline can be inspected
 * and tested independently of the controller.
 */
internal object ParkingLoopAccess {
    fun isAccessible(state: ParkingLoopState, carId: String): Boolean =
        state.sourceQueue.firstOrNull()?.id == carId
}
