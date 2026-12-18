package com.thedirepack.shittygameapp.modes.roperelease

/** Explicit reasons a `rope_release` run can be lost. */
enum class RopeLossReason {
    /** The payload left the bounded play area. */
    OUT_OF_BOUNDS,

    /** The payload came to rest on a barrier outside the receiver. */
    RESTING,

    /** The payload neither landed in the receiver nor left bounds within the flight budget. */
    FLIGHT_LIMIT,

    /** The payload center entered a spike hazard. */
    SPIKED,
}
