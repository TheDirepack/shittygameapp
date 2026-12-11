package com.thedirepack.shittygameapp.modes.parkingloop

/**
 * Why a [ParkingLoopAction] was rejected; the name surfaces as
 * [com.thedirepack.shittygameapp.core.GameActionResult.rejectionCode]. Checked in the
 * declared order: GAME_FINISHED, CAR_NOT_FOUND, CAR_NOT_ACCESSIBLE, ENTRANCE_UNKNOWN,
 * ENTRANCE_OCCUPIED.
 */
enum class ParkingLoopRejection {
    /** The game is already won; terminal states reject gameplay actions. */
    GAME_FINISHED,

    /** No source car with the requested id is waiting in the queue. */
    CAR_NOT_FOUND,

    /** The car waits in the queue but is not its head, so the access predicate fails. */
    CAR_NOT_ACCESSIBLE,

    /** The target slot is not a declared entrance. */
    ENTRANCE_UNKNOWN,

    /** The entrance slot already holds a car; only a free entrance accepts a dispatch. */
    ENTRANCE_OCCUPIED,
}
