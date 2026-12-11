package com.thedirepack.shittygameapp.modes.collectrun

/** Small hand-crafted boards for rule tests. Coordinates are cell-center based. */
object CollectRunFixtures {

    const val W = 5
    const val H = 5

    fun playerAt(x: Double, y: Double, intent: CollectRunDirection = CollectRunDirection.NONE) =
        CollectRunPlayer(x = x, y = y, intent = intent)

    fun pickup(id: String, x: Double, y: Double, collected: Boolean = false) =
        CollectRunPickup(id = id, x = x, y = y, collected = collected)

    fun state(
        walls: Set<Cell> = emptySet(),
        pickups: List<CollectRunPickup>,
        player: CollectRunPlayer = playerAt(2.5, 2.5),
        tick: Long = 0L,
        growthThresholds: List<Int> = listOf(3, 6),
        baseAbsorbRadius: Double = 0.35,
        radiusPerLevel: Double = 0.35,
        pickupRadius: Double = 0.3,
        movePerStep: Double = 1.0,
        outcome: com.thedirepack.shittygameapp.core.Outcome = com.thedirepack.shittygameapp.core.Outcome.RUNNING,
    ) = CollectRunState(
        width = W,
        height = H,
        walls = walls,
        pickups = pickups,
        player = player,
        tick = tick,
        growthThresholds = growthThresholds,
        baseAbsorbRadius = baseAbsorbRadius,
        radiusPerLevel = radiusPerLevel,
        pickupRadius = pickupRadius,
        movePerStep = movePerStep,
        outcome = outcome,
    )

    /** Standard state: player center-ish, one uncollected pickup 2 cells to the right. */
    fun simpleState() = state(
        pickups = listOf(pickup("p1", 4.5, 2.5)),
        player = playerAt(2.5, 2.5),
    )
}
