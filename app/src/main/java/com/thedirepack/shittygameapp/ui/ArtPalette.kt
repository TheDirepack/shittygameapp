package com.thedirepack.shittygameapp.ui

import androidx.compose.ui.graphics.Color
import com.thedirepack.shittygameapp.core.ColorId

/** Generic palette shared by every generated level. Index is ColorId.value - 1. */
object ArtPalette {
    private val colors = listOf(
        Color(0xFFE57373), // 1 red
        Color(0xFF64B5F6), // 2 blue
        Color(0xFF81C784), // 3 green
        Color(0xFFFFD54F), // 4 amber
        Color(0xFFBA68C8), // 5 purple
        Color(0xFF4DB6AC), // 6 teal
    )

    fun colorFor(id: ColorId): Color = colors[(id.value - 1) % colors.size]

    fun colorForIndex(index: Int): Color = colors[((index - 1).coerceAtLeast(0)) % colors.size]
}
