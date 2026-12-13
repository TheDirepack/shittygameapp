package com.thedirepack.shittygameapp.modes.sandblocks

import com.thedirepack.shittygameapp.core.ColorId
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.core.PixelGrid

/**
 * Immutable snapshot of a Sand Blocks run. All units are fine-grained sand cells:
 * [width] x [height] grains with each tetromino cell rendered as [grainScale]^2 grains.
 */
data class SandBlocksState(
    val width: Int = 40,
    val height: Int = 64,
    val grainScale: Int = 4,
    val grid: PixelGrid,
    val activePiece: ActiveSandPiece?,
    val nextShapeIndex: Int,
    val nextColor: ColorId,
    val score: Int = 0,
    val linesCleared: Int = 0,
    val stepCount: Int = 0,
    val rngState: Long,
    val flashingIndices: Set<Int> = emptySet(),
    val flashTicksRemaining: Int = 0,
    val outcome: Outcome = Outcome.RUNNING,
) {
    init {
        require(grid.width == width && grid.height == height) {
            "grid dimensions must match width/height"
        }
    }
}
