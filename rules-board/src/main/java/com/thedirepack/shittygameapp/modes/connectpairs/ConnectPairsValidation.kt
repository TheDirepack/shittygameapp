package com.thedirepack.shittygameapp.modes.connectpairs

/**
 * Structural validation for a connect_pairs board snapshot. The state runs this on
 * construction, so any hand-built or restored snapshot is either a coherent board or
 * rejected outright.
 */
object ConnectPairsValidation {

    /**
     * Throws [IllegalArgumentException] unless the components form a coherent board:
     * all cells in bounds, endpoints never blocked, exactly two distinct endpoints per
     * contiguous pair id, self-avoiding orthogonal paths that start on their pair's
     * endpoint, touch no blocked or reserved cell, and end only on the matching
     * endpoint, no cell shared between paths, and an active pair that references an
     * in-progress path.
     */
    fun validate(
        width: Int,
        height: Int,
        blockedCells: Set<Int>,
        endpoints: Map<Int, Int>,
        requiredCells: Set<Int>,
        paths: Map<Int, List<Int>>,
        activePair: Int?,
    ) {
        require(width >= 1 && height >= 1) { "board must be at least 1x1" }
        val cellCount = width * height
        require(blockedCells.all { it in 0 until cellCount }) { "blocked cell out of bounds" }
        require(endpoints.keys.all { it in 0 until cellCount }) { "endpoint cell out of bounds" }
        require(endpoints.keys.none { it in blockedCells }) { "an endpoint cannot sit on a blocked cell" }
        require(requiredCells.all { it in 0 until cellCount }) { "required cell out of bounds" }
        require(requiredCells.none { it in blockedCells }) { "a required cell cannot be blocked" }

        val byPair = groupByPair(endpoints)
        val pairCount = byPair.size
        require(pairCount >= 1) { "at least one pair is required" }
        require(byPair.keys.all { it in 0 until pairCount }) { "pair ids must be contiguous from 0" }
        for ((pairId, cells) in byPair) {
            require(cells.size == 2) { "pair $pairId must have exactly two endpoints" }
        }

        val usedCells = mutableSetOf<Int>()
        for ((pairId, path) in paths) {
            require(pairId in 0 until pairCount) { "path references unknown pair $pairId" }
            require(path.isNotEmpty()) { "path for pair $pairId is empty" }
            val pairCells = byPair.getValue(pairId)
            require(path.first() in pairCells) {
                "path for pair $pairId must start on one of its endpoints"
            }
            require(path.toSet().size == path.size) { "path for pair $pairId revisits a cell" }
            val matching = ConnectPairsRules.otherEndpoint(pairCells, path.first())
            for (index in path.indices) {
                val cell = path[index]
                require(cell in 0 until cellCount) { "path cell $cell out of bounds" }
                require(cell !in blockedCells) { "path for pair $pairId covers blocked cell $cell" }
                if (index > 0) {
                    require(
                        ConnectPairsRules.areOrthogonallyAdjacent(width, height, path[index - 1], cell),
                    ) { "path for pair $pairId is broken between ${path[index - 1]} and $cell" }
                    if (cell in endpoints.keys) {
                        require(index == path.lastIndex && cell == matching) {
                            "path for pair $pairId may only end on its matching endpoint"
                        }
                    }
                }
                require(usedCells.add(cell)) { "cell $cell is shared by multiple paths" }
            }
        }

        if (activePair != null) {
            require(activePair in 0 until pairCount) { "active pair $activePair is unknown" }
            val path = paths[activePair]
            require(path != null) { "active pair $activePair has no path" }
            require(!ConnectPairsRules.isPathComplete(byPair.getValue(activePair), path)) {
                "active pair $activePair is already complete"
            }
        }
    }

    /** Endpoint cells per pair id, sorted for stable iteration. */
    fun groupByPair(endpoints: Map<Int, Int>): Map<Int, List<Int>> =
        endpoints.entries
            .groupBy({ it.value }) { it.key }
            .mapValues { (_, cells) -> cells.sorted() }
}
