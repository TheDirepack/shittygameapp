package com.thedirepack.shittygameapp.modes.roperelease

/**
 * Authored template: a vertical chute between two walls. The payload hangs above
 * the chute and, once every joint is cut, falls straight down the clear drop line
 * into the receiver at the bottom. Optional ledges protrude from the walls but
 * always leave a margin of at least 8 units to the drop line, so they are
 * near-miss obstacles on winning runs and never deflect the payload.
 *
 * Hazards are buoyancy bubbles on the drop line: lift never exceeds gravity, so a
 * payload always keeps descending, only more slowly, and the authored win is intact.
 */
class ChuteDropTemplate : RopeTemplate {

    override val name: String = "chute_drop"

    override fun layout(
        rng: RopeDeterministicRandom,
        jitterScale: Double,
        hazardTier: Int,
    ): RopeReleaseState {
        val dropX = RopeLayout.DROP_X
        val halfGap = jitter(rng, units(12), units(3), jitterScale)
        val wallTop = jitter(rng, units(30), units(6), jitterScale)
        val wallBottom = units(132)
        val thickness = units(4)

        val barriers = mutableListOf(
            RopeBarrier("wall_left", dropX - halfGap - thickness, wallTop, dropX - halfGap, wallBottom),
            RopeBarrier("wall_right", dropX + halfGap, wallTop, dropX + halfGap + thickness, wallBottom),
        )

        if (chance(rng, jitterScale, 0.6)) {
            val ledgeCount = 1 + rng.nextInt(2)
            repeat(ledgeCount) { index ->
                val length = units(3) + rng.nextLong(units(3))
                if (halfGap - length >= units(8)) {
                    val centerY = jitter(rng, units(70), units(25), jitterScale)
                    val top = centerY - units(1)
                    val fromLeft = rng.nextBoolean()
                    val left = if (fromLeft) dropX - halfGap else dropX + halfGap - length
                    barriers += RopeBarrier("ledge_$index", left, top, left + length, top + units(3))
                }
            }
        }

        val receiverHalfWidth = jitter(rng, units(12), units(4), jitterScale)
        val receiverCenter = jitter(rng, dropX, units(4), jitterScale)
        val receiver = RopeReceiver(
            id = "receiver",
            minX = receiverCenter - receiverHalfWidth,
            minY = units(140),
            maxX = receiverCenter + receiverHalfWidth,
            maxY = units(152),
        )

        val (anchors, joints) = buildSuspension(rng, jitterScale, dropX, units(10))
        val collectibles = listOf(
            RopeCollectible("star_1", dropX, units(52)),
            RopeCollectible("star_2", dropX, units(82)),
            RopeCollectible("star_3", dropX, units(112)),
        )
        // Bubbles sit high in the chute, inside the acceleration phase of the drop (the
        // payload reaches the world speed cap after roughly 60 units of fall), so a
        // partial lift still costs flight ticks. A full lift holds the entry speed
        // steady, which matters even after the cap.
        val bubbles = when (hazardTier) {
            HAZARD_NONE -> emptyList()
            HAZARD_LIGHT -> listOf(
                RopeBubble("bubble_1", dropX, units(48), units(7), RopeLayout.GRAVITY * 75L / 100L),
            )
            else -> listOf(
                RopeBubble("bubble_1", dropX, units(40), units(8), RopeLayout.GRAVITY),
                RopeBubble("bubble_2", dropX, units(88), units(8), RopeLayout.GRAVITY),
            )
        }
        return RopeReleaseState(
            world = RopeWorld(
                bounds = RopeLayout.BOUNDS,
                barriers = barriers,
                receiver = receiver,
                anchors = anchors,
                collectibles = collectibles,
                bubbles = bubbles,
            ),
            joints = joints,
            payload = RopePayload(dropX, units(20)),
        )
    }
}
