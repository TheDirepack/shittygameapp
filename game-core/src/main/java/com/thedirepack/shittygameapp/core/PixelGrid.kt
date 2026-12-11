package com.thedirepack.shittygameapp.core

/** Row-major grid. Null pixels are empty; a level's target pixels are removed during play. */
data class PixelGrid(
    val width: Int,
    val height: Int,
    val pixels: List<ColorId?>,
) {
    init {
        require(width > 0 && height > 0)
        require(pixels.size == width * height)
    }

    fun get(position: GridPosition): ColorId? {
        require(position.row in 0 until height)
        require(position.column in 0 until width)
        return pixels[position.row * width + position.column]
    }

    fun count(color: ColorId): Int = pixels.count { it == color }

    fun isEmpty(): Boolean = pixels.all { it == null }

    companion object {
        fun empty(width: Int, height: Int): PixelGrid =
            PixelGrid(width, height, List(width * height) { null })
    }
}
