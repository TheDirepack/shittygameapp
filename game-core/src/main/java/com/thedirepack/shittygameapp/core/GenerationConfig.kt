package com.thedirepack.shittygameapp.core

data class GenerationConfig(
    val levelIndex: Int = 0,
    val width: Int = 9,
    val height: Int = 9,
    val colorCount: Int = 3,
    val maxQuota: Int = 4,
    val activeSlots: Int = 5,
    val sourceLanes: Int = 1,
) {
    init {
        require(levelIndex >= 0)
        require(width in 3..16 && height in 3..16)
        require(colorCount in 2..6)
        require(maxQuota in 1..8)
        require(activeSlots in 1..8)
        require(sourceLanes in 1..6)
    }
}
