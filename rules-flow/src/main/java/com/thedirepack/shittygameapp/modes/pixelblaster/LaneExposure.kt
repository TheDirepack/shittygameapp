package com.thedirepack.shittygameapp.modes.pixelblaster

import com.thedirepack.shittygameapp.core.ColorId
import com.thedirepack.shittygameapp.core.GridPosition

/**
 * Exposure rule for target pixels, identical in spirit to the core ant-art exposure:
 * a pixel is exposed when any of its four cardinal neighbours is empty space (a
 * removed pixel) or lies outside the grid. Diagonal adjacency does not expose.
 *
 * Blasters fire along a lane (a column). The first hittable pixel in a lane is the
 * exposed pixel of the matching color with the smallest row index (top to bottom).
 * Exposure is always evaluated against the current pixels, so a hit that uncovers a
 * neighbour affects subsequent fires in the same step.
 */
internal object LaneExposure {
    private val dx = intArrayOf(-1, 1, 0, 0)
    private val dy = intArrayOf(0, 0, -1, 1)

    fun isExposed(pixels: List<ColorId?>, width: Int, height: Int, row: Int, column: Int): Boolean {
        for (i in 0 until 4) {
            val r = row + dy[i]
            val c = column + dx[i]
            if (r !in 0 until height || c !in 0 until width) return true
            if (pixels[r * width + c] == null) return true
        }
        return false
    }

    /** First exposed pixel of [color] in [lane] (column), top to bottom, or null when none exists. */
    fun firstExposedInLane(
        pixels: List<ColorId?>,
        width: Int,
        height: Int,
        lane: Int,
        color: ColorId,
    ): GridPosition? {
        for (row in 0 until height) {
            if (pixels[row * width + lane] != color) continue
            if (isExposed(pixels, width, height, row, lane)) return GridPosition(row, lane)
        }
        return null
    }

    /**
     * True when any exposed pixel of [color] exists anywhere on the board. Because the belt
     * loops through every lane, a blaster with such a pixel can always eventually fire.
     */
    fun hasExposedColor(pixels: List<ColorId?>, width: Int, height: Int, color: ColorId): Boolean {
        for (lane in 0 until width) {
            if (firstExposedInLane(pixels, width, height, lane, color) != null) return true
        }
        return false
    }
}
