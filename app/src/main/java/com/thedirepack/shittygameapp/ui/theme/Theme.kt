package com.thedirepack.shittygameapp.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF006874),
    secondary = Color(0xFF4A6367),
    background = Color(0xFFF5FAFB),
    surface = Color(0xFFF5FAFB),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF4FD8EB),
    secondary = Color(0xFFB1CCCB),
    background = Color(0xFF0E1416),
    surface = Color(0xFF0E1416),
)

@Composable
fun ShittyGameAppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
