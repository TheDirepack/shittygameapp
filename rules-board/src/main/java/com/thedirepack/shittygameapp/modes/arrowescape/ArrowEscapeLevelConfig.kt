package com.thedirepack.shittygameapp.modes.arrowescape

/**
 * Deterministic difficulty curve shared by the generator and its tests: the board size
 * cycles 5..7 with [levelIndex] and the arrow target grows with the index, bounded by half
 * the board's cells. Placement is bounded by [maxPlacementAttempts] candidate trials.
 *
 * [icePerArrow] freezes arrows from level [ICE_START] onward: the first [maxIcedArrows]
 * placed arrows carry that many ice layers each, so a frozen arrow costs one extra tap per
 * layer before it can be removed. Witness solvability is unaffected because the witness
 * taps a frozen arrow once per ice layer and then once more to remove it.
 */
data class ArrowEscapeLevelConfig(
    val width: Int,
    val height: Int,
    val targetArrows: Int,
    val maxPlacementAttempts: Int,
    val icePerArrow: Int = 0,
    val maxIcedArrows: Int = 0,
) {
    init {
        require(width > 0 && height > 0) { "board dimensions must be positive" }
        require(targetArrows in 1..width * height) { "target arrows must fit the board" }
        require(maxPlacementAttempts >= targetArrows) { "placement attempts must allow the target" }
        require(icePerArrow >= 0) { "ice per arrow must be non-negative" }
        require(maxIcedArrows >= 0) { "max iced arrows must be non-negative" }
    }

    companion object {
        const val MIN_SIZE = 5
        const val SIZE_CYCLE = 3
        const val BASE_ARROWS = 4

        /** First level that freezes any arrow. */
        const val ICE_START = 4

        fun forLevel(levelIndex: Int): ArrowEscapeLevelConfig {
            require(levelIndex >= 0) { "levelIndex must be non-negative, was $levelIndex" }
            val size = MIN_SIZE + (levelIndex % SIZE_CYCLE)
            val target = (BASE_ARROWS.toLong() + levelIndex)
                .coerceAtMost((size * size / 2).toLong())
                .toInt()
            val icePerArrow = if (levelIndex < ICE_START) {
                0
            } else {
                1 + ((levelIndex - ICE_START) / ICE_START) % 2
            }
            val maxIcedArrows = if (icePerArrow == 0) {
                0
            } else {
                (1 + (levelIndex - ICE_START) / ICE_START).coerceAtMost(target / 2)
            }
            return ArrowEscapeLevelConfig(
                width = size,
                height = size,
                targetArrows = target,
                maxPlacementAttempts = 64 * target,
                icePerArrow = icePerArrow,
                maxIcedArrows = maxIcedArrows,
            )
        }
    }
}
