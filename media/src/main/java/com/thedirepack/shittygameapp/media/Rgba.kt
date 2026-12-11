package com.thedirepack.shittygameapp.media

data class Rgba(
    val red: Int,
    val green: Int,
    val blue: Int,
    val alpha: Int = 255,
) {
    init {
        require(red in 0..255 && green in 0..255 && blue in 0..255)
        require(alpha in 0..255)
    }

    val isTransparent: Boolean get() = alpha == 0
}
