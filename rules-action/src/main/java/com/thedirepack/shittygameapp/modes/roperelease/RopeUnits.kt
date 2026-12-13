package com.thedirepack.shittygameapp.modes.roperelease

/**
 * Deterministic numeric foundation for `rope_release`.
 *
 * All positions, sizes and velocities are Long micro-units: one world unit equals
 * [MICROS_PER_UNIT] micros. The simulation uses integer arithmetic only, so every
 * platform and run produces reproducible integration. Tether projection uses
 * StrictMath and rounds back to micro-units after each projection.
 *
 * The fixed logical tick is exactly [TICK_NUMERATOR]/[TICK_DENOMINATOR] seconds.
 * Rates are converted once per tick with a single truncating division, which is
 * the only tolerance inside the integrator. Contact, capture and bounds checks
 * compare exact inclusive integer bounds, so the positional tolerance is zero by
 * construction.
 */
const val MICROS_PER_UNIT: Long = 1_000_000L

/** Fixed logical tick length, as an exact rational fraction of one second (1/60 s). */
const val TICK_NUMERATOR: Long = 1L
const val TICK_DENOMINATOR: Long = 60L

/** Flight budget: a released payload is lost after this many flight ticks. */
const val MAX_FLIGHT_TICKS: Int = 600

/** Rest tolerance: consecutive motionless ticks before a rest loss is declared. */
const val REST_TICK_LIMIT: Int = 20

/** Converts whole world units into micro-units. */
fun units(value: Long): Long = value * MICROS_PER_UNIT

/** Per-tick delta of a per-second rate under the fixed rational tick. */
fun tickDelta(ratePerSecond: Long): Long = ratePerSecond / TICK_DENOMINATOR

/** Clamps one velocity component to the symmetric speed cap. */
fun clampSpeed(velocity: Long, maxSpeed: Long): Long = velocity.coerceIn(-maxSpeed, maxSpeed)
