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
    }
}
