package com.lianleme.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object Palette {
    val Background = Color(0xFFF7F7F5)
    val Card = Color(0xFFFFFFFF)
    val Ink = Color(0xFF111827)
    val InkSoft = Color(0xFF1F2937)
    val Green = Color(0xFF1F6F54)
    val GreenDeep = Color(0xFF164F3C)
    val GreenTint = Color(0xFFE3EFE9)
    val GreenLine = Color(0xFFC3DDD0)
    val Blue = Color(0xFF1D6FA5)
    val BlueDeep = Color(0xFF154F77)
    val BlueTint = Color(0xFFE0EDF6)
    val BlueLine = Color(0xFFBBD6E9)
    val Amber = Color(0xFFB45309)
    val AmberDeep = Color(0xFF7C3A06)
    val AmberTint = Color(0xFFFCEBCB)
    val AmberLine = Color(0xFFF2D6A0)
    val Track = Color(0xFFE2E8E3)
    val Neutral = Color(0xFFEEF0F3)
    val Line = Color(0xFFE7E5DF)
}

private val Colors = lightColorScheme(
    primary = Palette.Green,
    onPrimary = Color.White,
    primaryContainer = Palette.GreenTint,
    onPrimaryContainer = Palette.GreenDeep,
    secondary = Palette.Blue,
    onSecondary = Color.White,
    tertiary = Palette.Amber,
    background = Palette.Background,
    onBackground = Palette.Ink,
    surface = Palette.Card,
    onSurface = Palette.Ink,
    surfaceVariant = Palette.Neutral,
    onSurfaceVariant = Palette.InkSoft,
    outline = Palette.Line,
)

/** Nothing below Medium: thin text is not allowed anywhere in this app. */
private val Type = Typography(
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 36.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 30.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 24.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 18.sp),
)

@Composable
fun LianlemeTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, typography = Type, content = content)
}
