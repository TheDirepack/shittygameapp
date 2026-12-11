package com.thedirepack.shittygameapp.levelgen

import com.thedirepack.shittygameapp.core.ColorId
import com.thedirepack.shittygameapp.core.GridPhysics
import com.thedirepack.shittygameapp.core.PixelGrid

/**
 * Deterministic vertical gravity: pixels fall straight down until they rest on the
 * floor or on another pixel, keeping the vertical order within each column. Every
 * color is conserved exactly and pixels never overlap. Lateral and diagonal settling
 * are deliberately out of scope for this basic strategy.
 */
class FallingPixelPhysics : GridPhysics {
    override val id: String = "falling-pixels"

    override fun settle(grid: PixelGrid): PixelGrid {
        val settled = MutableList<ColorId?>(grid.pixels.size) { null }
        for (column in 0 until grid.width) {
            var writeRow = grid.height - 1
            for (row in grid.height - 1 downTo 0) {
                val pixel = grid.pixels[row * grid.width + column]
                if (pixel != null) {
                    settled[writeRow * grid.width + column] = pixel
                    writeRow--
                }
            }
        }
        return PixelGrid(grid.width, grid.height, settled.toList())
    }
}
