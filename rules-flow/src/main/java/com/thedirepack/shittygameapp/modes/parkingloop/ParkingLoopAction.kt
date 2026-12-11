package com.thedirepack.shittygameapp.modes.parkingloop

/** Player intents. Actions carry domain ids and ring slots, not screen coordinates. */
sealed interface ParkingLoopAction {
    /**
     * Dispatches the accessible source car [carId] into the entrance at ring slot
     * [entranceSlot]. The car leaves the source queue and occupies that slot; the
     * synchronous advance and port consumption happen in the following tick
     * ([com.thedirepack.shittygameapp.core.GameController.step]), not in this action.
     */
    data class Dispatch(
        val carId: String,
        val entranceSlot: Int,
    ) : ParkingLoopAction {
        init {
            require(carId.isNotBlank()) { "car id must not be blank" }
        }
    }
}
