package com.thedirepack.shittygameapp.modes.shapeboard

/**
 * Spawn policy: the deterministic offer bag.
 *
 * A level's bag seed is derived from its (seed, level index) and each draw index maps
 * to one catalog shape through pure mixing arithmetic — no platform random anywhere.
 * Hands are consumed strictly in draw order, so a state's
 * [ShapeBoardState.nextBagIndex] fully determines every future offer; restore
 * preserves it and the offer stream continues identically.
 */
object ShapeBag {

    /** Offers held simultaneously; a refill replaces a fully consumed hand. */
    const val HAND_SIZE = 3

    /** Stable, distinct bag seed per level: injective in [levelIndex] for a fixed base. */
    fun bagSeedFor(levelSeed: Long, levelIndex: Int): Long {
        require(levelIndex >= 0) { "levelIndex must be non-negative, was $levelIndex" }
        return mix64(levelSeed.toULong() xor (levelIndex.toULong() + 1UL) * GOLDEN_RATIO).toLong()
    }

    /** Catalog shape of draw [index] — pure and stable for every (bagSeed, index) pair. */
    fun shapeAt(bagSeed: Long, index: Int): ShapeId {
        require(index >= 0) { "draw index must be non-negative, was $index" }
        val draw = mix64(bagSeed.toULong() xor (index.toULong() + 1UL) * DRAW_STEP)
        val ordinal = (draw % ShapeCatalog.all.size.toULong()).toInt()
        return ShapeCatalog.all[ordinal]
    }

    /**
     * The refill hand starting at draw [firstIndex]: [HAND_SIZE] offers with stable
     * "r<drawIndex>" ids, plus the advanced bag cursor.
     */
    fun refill(bagSeed: Long, firstIndex: Int): Refill {
        require(firstIndex >= 0) { "refill index must be non-negative, was $firstIndex" }
        val offers = (0 until HAND_SIZE).map { slot ->
            val drawIndex = firstIndex + slot
            ShapeOffer(id = "r$drawIndex", shapeId = shapeAt(bagSeed, drawIndex))
        }
        return Refill(offers, nextBagIndex = firstIndex + HAND_SIZE)
    }

    /** A computed refill hand and the bag cursor to store in the next state. */
    data class Refill(val offers: List<ShapeOffer>, val nextBagIndex: Int)

    internal fun mix64(value: ULong): ULong {
        var z = value
        z = (z xor (z shr 30)) * 0xBF58476D1CE4E5B9UL
        z = (z xor (z shr 27)) * 0x94D049BB133111EBUL
        return z xor (z shr 31)
    }

    private val GOLDEN_RATIO: ULong = 0x9E3779B97F4A7C15UL
    private val DRAW_STEP: ULong = 0xD1B54A32D192ED03UL
}
