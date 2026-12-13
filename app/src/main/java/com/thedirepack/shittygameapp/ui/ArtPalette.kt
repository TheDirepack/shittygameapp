package com.thedirepack.shittygameapp.ui

import androidx.compose.ui.graphics.Color
import com.thedirepack.shittygameapp.core.ColorId

/**
 * Generic high-contrast palette shared by every generated level. Index is
 * ColorId.value - 1. The twelve sRGB colors are vivid and maximally distinct so that
 * generated boards stay readable at a glance.
 */
object ArtPalette {
    private val colors = listOf(
        Color(0xFFE53935), // 1 crimson red
        Color(0xFF1E88E5), // 2 royal blue
        Color(0xFF2E7D32), // 3 emerald green
        Color(0xFFFDD835), // 4 golden yellow
        Color(0xFF8E24AA), // 5 vivid purple
        Color(0xFFFB8C00), // 6 bright orange
        Color(0xFFEC407A), // 7 hot pink
        Color(0xFF00ACC1), // 8 bright cyan
        Color(0xFF9CCC65), // 9 lime green
        Color(0xFF795548), // 10 warm brown
        Color(0xFF3949AB), // 11 deep indigo
        Color(0xFFFF7043), // 12 coral peach
    )

    fun colorFor(id: ColorId): Color = colorForIndex(id.value)

    fun colorForIndex(index: Int): Color = colors[paletteIndex(index)]

    /** Subtle lighter specular tint of [index]'s base color, for liquid/block gloss. */
    fun highlightForIndex(index: Int): Color {
        val base = colorForIndex(index)
        return Color(
            red = base.red + (1f - base.red) * HIGHLIGHT_MIX,
            green = base.green + (1f - base.green) * HIGHLIGHT_MIX,
            blue = base.blue + (1f - base.blue) * HIGHLIGHT_MIX,
        )
    }

    private fun paletteIndex(index: Int): Int = ((index - 1).coerceAtLeast(0)) % colors.size

    private const val HIGHLIGHT_MIX = 0.22f
}
