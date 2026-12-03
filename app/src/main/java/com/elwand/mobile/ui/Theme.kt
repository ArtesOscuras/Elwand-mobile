package com.elwand.mobile.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Monochrome dark palette inspired by OpenCode's default theme.
val ElwandBg = Color(0xFF0A0A0A)
val ElwandSurface = Color(0xFF141414)
val ElwandSurface2 = Color(0xFF1E1E1E)
val ElwandSurface3 = Color(0xFF282828)
val ElwandText = Color(0xFFEEEEEE)
val ElwandGray = Color(0xFF808080)
val ElwandFaint = Color(0xFF606060)
val ElwandBorder = Color(0xFF2B2B2B)
val ElwandBorderSoft = Color(0xFF232323)

// Small accents only (labels, status dots, links, send arrow).
val ElwandPeach = Color(0xFFFAB283)
val ElwandBlue = Color(0xFF5C9CF5)
val ElwandPurple = Color(0xFF9D7CD8)
val ElwandGreen = Color(0xFF7FD88F)
val ElwandYellow = Color(0xFFF5A742)
val ElwandRed = Color(0xFFE06C75)
val ElwandCyan = Color(0xFF56B6C2)

val ElwandUserBubble = Color(0xFF1E1E1E)

private val DarkColors = darkColorScheme(
    primary = ElwandText,
    onPrimary = ElwandBg,
    primaryContainer = ElwandSurface2,
    onPrimaryContainer = ElwandText,
    secondary = ElwandGray,
    onSecondary = ElwandBg,
    tertiary = ElwandPeach,
    onTertiary = ElwandBg,
    background = ElwandBg,
    onBackground = ElwandText,
    surface = ElwandSurface,
    onSurface = ElwandText,
    surfaceVariant = ElwandSurface2,
    onSurfaceVariant = ElwandGray,
    outline = ElwandBorder,
    outlineVariant = ElwandBorderSoft,
    error = ElwandRed,
    onError = ElwandBg,
    errorContainer = Color(0xFF2A1518),
    onErrorContainer = ElwandRed,
)

@Composable
fun ElwandTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DarkColors, content = content)
}
