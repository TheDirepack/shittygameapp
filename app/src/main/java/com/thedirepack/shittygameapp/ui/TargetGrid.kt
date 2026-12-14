package com.thedirepack.shittygameapp.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.thedirepack.shittygameapp.core.PixelGrid

/**
 * Draws the target pixel art on a single crisp gapless Canvas.
 * Empty cells show the clean dark canvas background with no gridlines.
 */
@Composable
fun TargetGrid(grid: PixelGrid, modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(grid.width.toFloat() / grid.height.toFloat())
            .clip(RoundedCornerShape(14.dp)),
    ) {
        drawRect(Color(0xFF181E2C))

        val pad = size.minDimension * 0.04f
        val drawW = size.width - pad * 2f
        val drawH = size.height - pad * 2f
        val cellW = drawW / grid.width.toFloat()
        val cellH = drawH / grid.height.toFloat()

        for (row in 0 until grid.height) {
            val rowOffset = row * grid.width
            val y = pad + row * cellH
            for (col in 0 until grid.width) {
                val pixel = grid.pixels[rowOffset + col] ?: continue
                val x = pad + col * cellW
                drawRect(
                    color = ArtPalette.colorFor(pixel),
                    topLeft = Offset(x, y),
                    size = Size(cellW + 0.5f, cellH + 0.5f),
                )
                // Subtle top-edge pixel bevel for crisp pixel-art feel without grid gaps.
                drawRect(
                    color = ArtPalette.highlightForIndex(pixel.value).copy(alpha = 0.25f),
                    topLeft = Offset(x, y),
                    size = Size(cellW + 0.5f, (cellH * 0.22f).coerceAtLeast(1f)),
                )
            }
        }
    }
}
