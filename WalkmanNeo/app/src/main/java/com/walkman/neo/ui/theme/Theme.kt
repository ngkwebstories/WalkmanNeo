package com.walkman.neo.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// ---- Neo-Walkman Industrial palette ---------------------------------------------------------
val PitchBlack = Color(0xFF000000)
val Graphite = Color(0xFF111113)
val GraphiteHigh = Color(0xFF1A1A1E)
val GraphiteBorder = Color(0xFF242429)
val Amber = Color(0xFFFF9E00)
val Tungsten = Color(0xFFFF6D00)
val OffWhite = Color(0xFFF4F4F6)
val Steel = Color(0xFF8E8E93)
val LcdAmber = Color(0xFFFFB300)

val MonoFamily: FontFamily = FontFamily.Monospace
private val SansFamily: FontFamily = FontFamily.SansSerif

private val WalkmanTypography = Typography(
    displaySmall = TextStyle(fontFamily = SansFamily, fontWeight = FontWeight.Black, fontSize = 30.sp, letterSpacing = 2.sp),
    headlineSmall = TextStyle(fontFamily = SansFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp, letterSpacing = 0.5.sp),
    titleLarge = TextStyle(fontFamily = SansFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, letterSpacing = 0.5.sp),
    titleMedium = TextStyle(fontFamily = SansFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    titleSmall = TextStyle(fontFamily = SansFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
    bodyLarge = TextStyle(fontFamily = SansFamily, fontSize = 16.sp),
    bodyMedium = TextStyle(fontFamily = SansFamily, fontSize = 14.sp),
    bodySmall = TextStyle(fontFamily = SansFamily, fontSize = 12.sp),
    labelLarge = TextStyle(fontFamily = MonoFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 1.sp),
    labelMedium = TextStyle(fontFamily = MonoFamily, fontWeight = FontWeight.Medium, fontSize = 11.sp, letterSpacing = 1.sp),
    labelSmall = TextStyle(fontFamily = MonoFamily, fontWeight = FontWeight.Medium, fontSize = 10.sp, letterSpacing = 0.8.sp)
)

private val WalkmanColors = darkColorScheme(
    primary = Amber,
    onPrimary = Color.Black,
    secondary = Tungsten,
    onSecondary = Color.Black,
    tertiary = LcdAmber,
    background = PitchBlack,
    onBackground = OffWhite,
    surface = Graphite,
    onSurface = OffWhite,
    surfaceVariant = GraphiteHigh,
    onSurfaceVariant = Steel,
    surfaceContainerLowest = PitchBlack,
    surfaceContainerLow = Graphite,
    surfaceContainer = Graphite,
    surfaceContainerHigh = GraphiteHigh,
    surfaceContainerHighest = GraphiteHigh,
    outline = GraphiteBorder,
    outlineVariant = GraphiteBorder,
    error = Color(0xFFFF5252)
)

@Composable
fun WalkmanTheme(content: @Composable () -> Unit) {
    // The identity is always dark: true-black AMOLED regardless of the system setting.
    MaterialTheme(colorScheme = WalkmanColors, typography = WalkmanTypography, content = content)
}
