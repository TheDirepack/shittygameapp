package com.thedirepack.shittygameapp.modes.roperelease

/**
 * Authored template: two floor-standing pillars with a central gap. The payload
 * falls between the pillar tops into a receiver seated in the gap. Optional
 * floating decoy blocks sit well to the side of the drop line, above the pillars.
 */
class TwinPillarTemplate : RopeTemplate {

    override val name: String = "twin_pillar"

    override fun layout(rng: RopeDeterministicRandom, jitterScale: Double): RopeReleaseState {
        val dropX = RopeLayout.DROP_X
        val gapCenter = jitter(rng, dropX, units(2), jitterScale)
        val gapHalf = jitter(rng, units(10), units(2), jitterScale)
        val pillarTop = jitter(rng, units(95), units(5), jitterScale)

        val barriers = mutableListOf(
            RopeBarrier("pillar_left", units(4), pillarTop, gapCenter - gapHalf, units(160)),
            RopeBarrier("pillar_right", gapCenter + gapHalf, pillarTop, units(96), units(160)),
        )

        if (chance(rng, jitterScale, 0.5)) {
            val side = if (rng.nextBoolean()) 1L else -1L
            val top = jitter(rng, units(50), units(10), jitterScale)
            val left = dropX + side * units(20)
            barriers += RopeBarrier("decoy", left, top, left + units(5), top + units(4))
        }

        val receiver = RopeReceiver(
            id = "receiver",
            minX = gapCenter - units(6),
            minY = units(138),
            maxX = gapCenter + units(6),
            maxY = units(152),
        )

        val (anchors, joints) = buildSuspension(rng, jitterScale, dropX, units(8))
        val collectibles = listOf(
            RopeCollectible("star_1", dropX, units(44)),
            RopeCollectible("star_2", dropX, units(76)),
            RopeCollectible("star_3", dropX, units(112)),
        )
        return RopeReleaseState(
            world = RopeWorld(
                bounds = RopeLayout.BOUNDS,
                barriers = barriers,
                receiver = receiver,
                anchors = anchors,
                collectibles = collectibles,
            ),
            joints = joints,
            payload = RopePayload(dropX, units(18)),
        )
    }
}
