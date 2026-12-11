package com.thedirepack.shittygameapp.media

import kotlin.math.min

/** Deterministic test palette: `testColor(i)` values are pairwise distinct for 0..255. */
internal fun testColor(index: Int): Rgba = Rgba(
    red = (index * 37) % 256,
    green = (index * 91) % 256,
    blue = (index * 157) % 256,
)

/** Small LCG so synthetic images are reproducible without kotlin.random or java.util.Random. */
internal class TestRng(seed: Long) {
    private var state: Long = seed * 6364136223846793005L + 1442695040888963407L

    fun nextInt(bound: Int): Int {
        require(bound > 0)
        state = state * 6364136223846793005L + 1442695040888963407L
        return ((state ushr 33) % bound.toLong()).toInt()
    }
}

/**
 * Builds a deterministic image whose opaque pixels are drawn from `distinctColors`
 * test-palette entries. When `transparentStride` > 0, every stride-th pixel
 * (row-major) is fully transparent.
 */
internal fun syntheticImage(
    width: Int,
    height: Int,
    distinctColors: Int,
    seed: Long,
    transparentStride: Int = 0,
): RasterImage {
    val rng = TestRng(seed)
    val pixels = ArrayList<Rgba>(width * height)
    for (position in 0 until width * height) {
        when {
            transparentStride > 0 && position % transparentStride == 0 ->
                pixels += Rgba(0, 0, 0, alpha = 0)
            else -> pixels += testColor(rng.nextInt(min(distinctColors, 256)))
        }
    }
    return RasterImage(width, height, pixels)
}

internal fun solidImage(width: Int, height: Int, color: Rgba): RasterImage =
    RasterImage(width, height, List(width * height) { color })

internal fun opaqueDistinctCount(image: RasterImage): Int =
    image.pixels.filter { !it.isTransparent }.distinct().size
