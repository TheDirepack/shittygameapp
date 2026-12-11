package com.thedirepack.shittygameapp.media

import com.thedirepack.shittygameapp.core.ColorId
import com.thedirepack.shittygameapp.core.PixelGrid

data class QuantizedImage(
    val width: Int,
    val height: Int,
    val palette: List<Rgba>,
    val pixels: List<ColorId?>,
) {
    init {
        require(width > 0 && height > 0)
        require(pixels.size == width * height)
        require(palette.isNotEmpty())
        require(pixels.all { it == null || it.value in 1..palette.size })
    }

    fun toPixelGrid(): PixelGrid = PixelGrid(width, height, pixels)
}
