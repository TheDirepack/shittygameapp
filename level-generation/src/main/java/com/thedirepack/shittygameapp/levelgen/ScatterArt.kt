package com.thedirepack.shittygameapp.levelgen

import com.thedirepack.shittygameapp.core.ColorId
import com.thedirepack.shittygameapp.core.GenerationConfig
import com.thedirepack.shittygameapp.core.PixelGrid
import java.util.Random

/**
 * Seeded random scatter shared by both art strategies: every generated cell is empty
 * or holds a uniformly random palette color, mirrored across the vertical axis when
 * [horizontallySymmetric] is set. Sparse results are topped up row by row so every
 * generated level keeps a nontrivial number of pixels. Uses java.util.Random, whose
 * per-seed sequence is specified by the Javadoc, so output never depends on the
 * runtime or Kotlin version.
 */
internal object ScatterArt {
    private const val FILL_PROBABILITY = 0.8

    fun scatter(seed: Long, config: GenerationConfig, horizontallySymmetric: Boolean): PixelGrid {
        val rng = Random(seed)
        val width = config.width
        val height = config.height
        val pixels = MutableList<ColorId?>(width * height) { null }
        val generatedColumns = if (horizontallySymmetric) (width + 1) / 2 else width
        var filled = 0
        for (row in 0 until height) {
            for (column in 0 until generatedColumns) {
                if (rng.nextDouble() >= FILL_PROBABILITY) continue
                filled += place(pixels, width, row, column, randomColor(rng, config.colorCount), horizontallySymmetric)
            }
        }
        val minimum = minimumPixels(width, height)
        var cursor = 0
        while (filled < minimum && cursor < height * generatedColumns) {
            val row = cursor / generatedColumns
            val column = cursor % generatedColumns
            cursor++
            filled += place(pixels, width, row, column, randomColor(rng, config.colorCount), horizontallySymmetric)
        }
        check(filled >= minimum) { "art top-up could not reach the minimum of $minimum pixels" }
        return PixelGrid(width, height, pixels.toList())
    }

    /** Generators must keep at least this many target pixels on every level. */
    internal fun minimumPixels(width: Int, height: Int): Int = maxOf(6, width * height / 4)

    private fun randomColor(rng: Random, colorCount: Int): ColorId = ColorId(1 + rng.nextInt(colorCount))

    /** Places one color and, when symmetric, its mirror; returns the number of filled cells. */
    private fun place(
        pixels: MutableList<ColorId?>,
        width: Int,
        row: Int,
        column: Int,
        value: ColorId,
        horizontallySymmetric: Boolean,
    ): Int {
        val index = row * width + column
        if (pixels[index] != null) return 0
        pixels[index] = value
        var placed = 1
        if (horizontallySymmetric) {
            val mirrored = row * width + (width - 1 - column)
            if (mirrored != index && pixels[mirrored] == null) {
                pixels[mirrored] = value
                placed++
            }
        }
        return placed
    }
}
