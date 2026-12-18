package com.thedirepack.shittygameapp.modes.roperelease

/** Shared authored-geometry constants for `rope_release` templates. */
internal object RopeLayout {
    val BOUNDS = RopeBounds(0L, 0L, units(100), units(160))
    val DROP_X = units(50)

    /** Default world gravity, mirrored by [RopeWorld.gravityPerSecond]'s default. */
    val GRAVITY = units(30)
}

/**
 * An authored topology template: one fixed layout family with seeded, bounded
 * variation. [jitterScale] shrinks every positional variation; at 0.0 the layout
 * reduces to the authored default, which is solvable by construction. Templates
 * never place geometry outside [RopeLayout.BOUNDS] and keep the drop line clear.
 *
 * [hazardTier] adds optional difficulty geometry (buoyancy bubbles and spike hazards)
 * on later level cycles. Hazards are always placed off the authored winning line, so
 * the zero-jitter default stays solvable by construction at every tier.
 */
interface RopeTemplate {
    val name: String

    /** Builds a suspended initial state for one candidate layout. */
    fun layout(rng: RopeDeterministicRandom, jitterScale: Double, hazardTier: Int): RopeReleaseState
}

/** No hazards: the authored default geometry of every template. */
internal const val HAZARD_NONE = 0

/** First hazard tier: bubbles slow the drop (or a single hazard strip appears). */
internal const val HAZARD_LIGHT = 1

/** Second hazard tier: more or stronger hazards, still off the winning line. */
internal const val HAZARD_HEAVY = 2

/**
 * Signed jitter of [base] by up to [amplitude] micros, scaled by [scale].
 * With scale 0.0 (or zero amplitude) the base value is returned unchanged.
 */
internal fun jitter(
    rng: RopeDeterministicRandom,
    base: Long,
    amplitude: Long,
    scale: Double,
): Long {
    if (scale <= 0.0 || amplitude <= 0L) return base
    val raw = rng.nextLong(amplitude * 2L + 1L) - amplitude
    return base + (raw * scale).toLong()
}

/**
 * Gated coin flip: optional template features (ledges, decoys) only exist while
 * variation is allowed, so the zero-jitter fallback is always the plain layout.
 */
internal fun chance(rng: RopeDeterministicRandom, scale: Double, probability: Double): Boolean =
    scale > 0.0 && rng.nextDouble() < probability

/**
 * Draws the anchor/joint suspension above the payload: 1..3 joints with stable
 * ids (`j1`, `j2`, ...) referencing anchors (`a0`, `a1`, ...). Anchor offsets are
 * define the tether geometry once the first joint is cut.
 */
internal fun buildSuspension(
    rng: RopeDeterministicRandom,
    scale: Double,
    dropX: Long,
    topY: Long,
): Pair<List<RopeAnchor>, List<RopeJoint>> {
    val count = 1 + rng.nextInt(3)
    val anchors = (0 until count).map { index ->
        RopeAnchor("a$index", dropX + jitter(rng, 0L, units(5), scale), topY + index * units(2))
    }
    val joints = (0 until count).map { index -> RopeJoint("j${index + 1}", "a$index") }
    return anchors to joints
}
