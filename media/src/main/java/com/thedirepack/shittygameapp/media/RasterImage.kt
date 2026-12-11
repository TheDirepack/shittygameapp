package com.thedirepack.shittygameapp.media

/** Platform-independent row-major source image. */
data class RasterImage(
    val width: Int,
    val height: Int,
    val pixels: List<Rgba>,
) {
    init {
        require(width > 0 && height > 0)
        require(pixels.size == width * height)
    }
}
