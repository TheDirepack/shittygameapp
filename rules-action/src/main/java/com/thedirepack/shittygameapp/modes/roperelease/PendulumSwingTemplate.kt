package com.thedirepack.shittygameapp.modes.roperelease

/**
 * Authored template: a two-rope pendulum above a left-side shelf. Cutting all
 * ropes immediately drops the payload onto the shelf (loss); cutting `j1` first
 * swings the payload on `j2` toward the right-side receiver, where cutting `j2`
 * releases it into capture.
 *
 * Hazards are spikes that only punish early or wrong releases: a strip directly
 * below the start point (an immediate full cut dies on the way to the shelf) and,
 * at the heavy tier, a strip hugging the left wall. The winning swing stays above
 * both, so the search for a release tick still finds the authored win.
 */
class PendulumSwingTemplate : RopeTemplate {

    override val name: String = "pendulum_swing"

    override fun layout(
        rng: RopeDeterministicRandom,
        jitterScale: Double,
        hazardTier: Int,
    ): RopeReleaseState {
        val startX = jitter(rng, units(34), units(2), jitterScale)
        val startY = jitter(rng, units(30), units(2), jitterScale)

        val anchorLeft = RopeAnchor("a0", jitter(rng, units(26), units(2), jitterScale), units(10))
        val anchorRight = RopeAnchor("a1", jitter(rng, units(54), units(2), jitterScale), units(10))
        val anchors = listOf(anchorLeft, anchorRight)
        val joints = listOf(RopeJoint("j1", "a0"), RopeJoint("j2", "a1"))

        val barriers = listOf(
            RopeBarrier("left_shelf", units(6), units(110), units(48), units(114)),
        )

        val receiverCenter = jitter(rng, units(74), units(2), jitterScale)
        val receiver = RopeReceiver(
            id = "receiver",
            minX = receiverCenter - units(13),
            minY = units(134),
            maxX = receiverCenter + units(13),
            maxY = units(152),
        )

        val collectibles = listOf(
            RopeCollectible("star_1", units(48), units(38)),
            RopeCollectible("star_2", units(64), units(35)),
            RopeCollectible("star_3", receiverCenter, units(95)),
        )

        val spikes = when (hazardTier) {
            HAZARD_NONE -> emptyList()
            HAZARD_LIGHT -> listOf(
                RopeSpike("spike_drop", units(28), units(58), units(40), units(64)),
            )
            else -> listOf(
                RopeSpike("spike_drop", units(28), units(58), units(40), units(64)),
                RopeSpike("spike_wall", units(0), units(24), units(8), units(100)),
            )
        }

        return RopeReleaseState(
            world = RopeWorld(
                bounds = RopeLayout.BOUNDS,
                barriers = barriers,
                receiver = receiver,
                anchors = anchors,
                collectibles = collectibles,
                spikes = spikes,
            ),
            joints = joints,
            payload = RopePayload(startX, startY),
        )
    }
}
