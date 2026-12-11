package com.thedirepack.shittygameapp.modes.arrowescape

/**
 * Deterministic difficulty curve shared by the generator and its tests: the board size
 * cycles 5..7 with [levelIndex] and the arrow target grows with the index, bounded by half
 * the board's cells. Placement is bounded by [maxPlacementAttempts] candidate trials.
 */
data class ArrowEscapeLevelConfig(
    val width: Int,
    val height: Int,
    val targetArrows: Int,
    val maxPlacementAttempts: Int,
) {
    init {
        require(width > 0 && height > 0) { "board dimensions must be positive" }
        require(targetArrows in 1..width * height) { "target arrows must fit the board" }
        require(maxPlacementAttempts >= targetArrows) { "placement attempts must allow the target" }
    }

    companion object {
        const val MIN_SIZE = 5
        const val SIZE_CYCLE = 3
        const val BASE_ARROWS = 4

        fun forLevel(levelIndex: Int): ArrowEscapeLevelConfig {
            require(levelIndex >= 0) { "levelIndex must be non-negative, was $levelIndex" }
            val size = MIN_SIZE + (levelIndex % SIZE_CYCLE)
            val target = (BASE_ARROWS.toLong() + levelIndex)
                .coerceAtMost((size * size / 2).toLong())
                .toInt()
            return ArrowEscapeLevelConfig(
                width = size,
                height = size,
                targetArrows = target,
                maxPlacementAttempts = 64 * target,
            )
        }
    }
}
