package com.thedirepack.shittygameapp.modes.roperelease

/** Inclusive rectangular play area in micro-units; y grows downward. */
data class RopeBounds(
    val minX: Long,
    val minY: Long,
    val maxX: Long,
    val maxY: Long,
) {
    init {
        require(minX < maxX && minY < maxY) { "bounds must have positive extent" }
    }
}

/** Axis-aligned static obstacle. */
data class RopeBarrier(
    val id: String,
    val minX: Long,
    val minY: Long,
    val maxX: Long,
    val maxY: Long,
) {
    init {
        require(id.isNotBlank()) { "barrier id must not be blank" }
        require(minX < maxX && minY < maxY) { "barrier $id must have positive extent" }
    }
}

/**
 * Inclusive rectangular capture zone. The run is won as soon as the payload
 * center enters the rectangle; win is evaluated before any loss in the same tick.
 */
data class RopeReceiver(
    val id: String,
    val minX: Long,
    val minY: Long,
    val maxX: Long,
    val maxY: Long,
) {
    init {
        require(id.isNotBlank()) { "receiver id must not be blank" }
        require(minX < maxX && minY < maxY) { "receiver $id must have positive extent" }
    }
}

/** Fixed suspension point referenced by joints. Anchors never move. */
data class RopeAnchor(
    val id: String,
    val x: Long,
    val y: Long,
) {
    init {
        require(id.isNotBlank()) { "anchor id must not be blank" }
    }
}

/**
 * Circular buoyancy field. While the payload center is inside the circle, the bubble
 * lifts the payload: [liftPerSecond] is subtracted from the gravity applied to the
 * vertical velocity each tick. Lift never exceeds gravity, so a payload inside a
 * bubble still descends, only more slowly.
 */
data class RopeBubble(
    val id: String,
    val x: Long,
    val y: Long,
    val radius: Long,
    val liftPerSecond: Long,
) {
    init {
        require(id.isNotBlank()) { "bubble id must not be blank" }
        require(radius > 0L) { "bubble $id radius must be positive" }
        require(liftPerSecond >= 0L) { "bubble $id lift must be non-negative" }
    }

    /** True when the point lies inside the bubble circle (inclusive edge). */
    fun contains(x: Long, y: Long): Boolean {
        val dx = x.toDouble() - this.x.toDouble()
        val dy = y.toDouble() - this.y.toDouble()
        val reach = radius.toDouble() + BUBBLE_CENTER_TOLERANCE_MICROS
        return dx * dx + dy * dy <= reach * reach
    }

    private companion object {
        /** A hair of slack so a payload exactly on the rim still counts as inside. */
        const val BUBBLE_CENTER_TOLERANCE_MICROS = 1.0
    }
}

/**
 * Rectangular hazard zone. The payload is lost the moment its center enters the
 * rectangle; a receiver hit in the same tick still wins, so win takes precedence.
 */
data class RopeSpike(
    val id: String,
    val minX: Long,
    val minY: Long,
    val maxX: Long,
    val maxY: Long,
) {
    init {
        require(id.isNotBlank()) { "spike id must not be blank" }
        require(minX < maxX && minY < maxY) { "spike $id must have positive extent" }
    }

    /** True when the point lies inside the hazard rectangle (inclusive edges). */
    fun contains(x: Long, y: Long): Boolean = x in minX..maxX && y in minY..maxY
}

/**
 * Static world description for one `rope_release` level. Positions are micro-units;
 * [gravityPerSecond] and [maxSpeed] are micro-units per second, gravity positive downward.
 * Obstacle and receiver ids share one namespace and must be unique so change records
 * resolve unambiguously.
 */
data class RopeWorld(
    val bounds: RopeBounds,
    val gravityPerSecond: Long = units(30),
    val maxSpeed: Long = units(60),
    val payloadRadius: Long = units(3),
    val barriers: List<RopeBarrier> = emptyList(),
    val receiver: RopeReceiver,
    val anchors: List<RopeAnchor> = emptyList(),
    val maxFlightTicks: Int = MAX_FLIGHT_TICKS,
    val restTickLimit: Int = REST_TICK_LIMIT,
    val collectibles: List<RopeCollectible> = emptyList(),
    val bubbles: List<RopeBubble> = emptyList(),
    val spikes: List<RopeSpike> = emptyList(),
) {
    init {
        require(gravityPerSecond > 0) { "gravity must be positive" }
        require(maxSpeed > 0) { "speed cap must be positive" }
        require(payloadRadius > 0) { "payload radius must be positive" }
        require(maxFlightTicks > 0) { "flight budget must be positive" }
        require(restTickLimit > 0) { "rest limit must be positive" }
        val ids = HashSet<String>()
        for (barrier in barriers) {
            require(barrier.minX >= bounds.minX && barrier.maxX <= bounds.maxX) {
                "barrier ${barrier.id} outside horizontal bounds"
            }
            require(barrier.minY >= bounds.minY && barrier.maxY <= bounds.maxY) {
                "barrier ${barrier.id} outside vertical bounds"
            }
            require(ids.add(barrier.id)) { "duplicate obstacle id ${barrier.id}" }
        }
        require(receiver.minX >= bounds.minX && receiver.maxX <= bounds.maxX) {
            "receiver outside horizontal bounds"
        }
        require(receiver.minY >= bounds.minY && receiver.maxY <= bounds.maxY) {
            "receiver outside vertical bounds"
        }
        require(ids.add(receiver.id)) { "duplicate obstacle id ${receiver.id}" }
        require(anchors.size == anchors.map { it.id }.toSet().size) { "duplicate anchor id" }
        val collectibleIds = HashSet<String>()
        for (collectible in collectibles) {
            require(collectible.x in bounds.minX..bounds.maxX && collectible.y in bounds.minY..bounds.maxY) {
                "collectible ${collectible.id} outside bounds"
            }
            require(collectibleIds.add(collectible.id)) { "duplicate collectible id ${collectible.id}" }
        }
        for (bubble in bubbles) {
            require(bubble.x - bubble.radius >= bounds.minX && bubble.x + bubble.radius <= bounds.maxX) {
                "bubble ${bubble.id} outside horizontal bounds"
            }
            require(bubble.y - bubble.radius >= bounds.minY && bubble.y + bubble.radius <= bounds.maxY) {
                "bubble ${bubble.id} outside vertical bounds"
            }
            require(bubble.liftPerSecond <= gravityPerSecond) {
                "bubble ${bubble.id} lift must not exceed gravity"
            }
            require(ids.add(bubble.id)) { "duplicate obstacle id ${bubble.id}" }
        }
        for (spike in spikes) {
            require(spike.minX >= bounds.minX && spike.maxX <= bounds.maxX) {
                "spike ${spike.id} outside horizontal bounds"
            }
            require(spike.minY >= bounds.minY && spike.maxY <= bounds.maxY) {
                "spike ${spike.id} outside vertical bounds"
            }
            require(ids.add(spike.id)) { "duplicate obstacle id ${spike.id}" }
        }
    }
}
