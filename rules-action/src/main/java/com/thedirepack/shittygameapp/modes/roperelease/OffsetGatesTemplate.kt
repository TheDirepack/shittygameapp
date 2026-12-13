package com.thedirepack.shittygameapp.modes.roperelease

/**
 * Authored template: three full-width shelves with center gaps. The payload must
 * thread every gate on the way down; gap centers and widths vary within bounds
 * that always keep the drop line inside the passable window (gap center moves at
 * most 2 units, gap half-width stays at least 7 units against a 3-unit radius).
 */
class OffsetGatesTemplate : RopeTemplate {

    override val name: String = "offset_gates"

    override fun layout(rng: RopeDeterministicRandom, jitterScale: Double): RopeReleaseState {
        val dropX = RopeLayout.DROP_X
        val thickness = units(4)
        val barriers = mutableListOf<RopeBarrier>()

        listOf(45L, 80L, 115L).forEachIndexed { index, base ->
            val y = jitter(rng, units(base), units(4), jitterScale)
            val gapHalf = jitter(rng, units(9), units(2), jitterScale)
            val gapCenter = jitter(rng, dropX, units(2), jitterScale)
            barriers += RopeBarrier("gate_left_$index", units(2), y, gapCenter - gapHalf, y + thickness)
            barriers += RopeBarrier("gate_right_$index", gapCenter + gapHalf, y, units(98), y + thickness)
        }

        val receiverCenter = jitter(rng, dropX, units(3), jitterScale)
        val receiver = RopeReceiver(
            id = "receiver",
            minX = receiverCenter - units(10),
            minY = units(138),
            maxX = receiverCenter + units(10),
            maxY = units(152),
        )

        val (anchors, joints) = buildSuspension(rng, jitterScale, dropX, units(8))
        val collectibles = listOf(
            RopeCollectible("star_1", dropX, units(32)),
            RopeCollectible("star_2", dropX, units(64)),
            RopeCollectible("star_3", dropX, units(98)),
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
            payload = RopePayload(dropX, units(15)),
        )
    }
}
