package com.thedirepack.shittygameapp.modes.roperelease

/** Lifecycle of the point payload. */
enum class RopePayloadPhase {
    /** Held by at least one uncut joint. Partial cuts allow constrained movement. */
    SUSPENDED,

    /** Every joint cut; integrating under gravity with barrier collision each tick. */
    FALLING,

    /** Center entered the receiver; the run is won. */
    CAPTURED,

    /** Left the bounded play area; the run is lost out of bounds. */
    GONE,
}

/**
 * Point payload in micro-units. Velocity is micro-units per second and is clamped
 * to the world speed cap each tick.
 */
data class RopePayload(
    val x: Long,
    val y: Long,
    val vx: Long = 0L,
    val vy: Long = 0L,
    val phase: RopePayloadPhase = RopePayloadPhase.SUSPENDED,
)
