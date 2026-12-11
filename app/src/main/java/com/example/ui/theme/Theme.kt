package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = NytWhite,
    onPrimary = NytBlack,
    surface = NytDarkSurface,
    onSurface = NytWhite,
    background = NytDarkBg,
    onBackground = NytWhite,
    outline = NytBorderDark
)

private val LightColorScheme = lightColorScheme(
    primary = NytBlack,
    onPrimary = NytWhite,
    surface = NytLightSurface,
    onSurface = NytBlack,
    background = NytLightBg,
    onBackground = NytBlack,
    outline = NytBorderLight
)

@Composable
fun TNYNYTTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
