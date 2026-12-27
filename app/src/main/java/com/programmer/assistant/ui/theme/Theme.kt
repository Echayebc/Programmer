package com.programmer.assistant.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val NavyPrimary = Color(0xFF0F172A)
val SkyAccent = Color(0xFF0284C7)
val SkyContainer = Color(0xFFE0F2FE)
val EmeraldSuccess = Color(0xFF15803D)
val EmeraldContainer = Color(0xFFDCFCE7)
val AmberWarning = Color(0xFFB45309)
val AmberContainer = Color(0xFFFEF3C7)
val RoseError = Color(0xFFBE123C)
val RoseContainer = Color(0xFFFFE4E6)
val SurfaceLight = Color(0xFFF8FAFC)
val CardWhite = Color(0xFFFFFFFF)
val BorderSlate = Color(0xFFE2E8F0)
val TextPrimary = Color(0xFF0F172A)
val TextSecondary = Color(0xFF475569)

// Code block colors
val CodeBackground = Color(0xFF0D1117)
val CodeHeaderBackground = Color(0xFF161B22)
val CodeTextColor = Color(0xFFE6EDF3)
val CodeLineNumberColor = Color(0xFF6E7681)
val CodeAccent = Color(0xFF58A6FF)

private val AppColorScheme = lightColorScheme(
    primary = SkyAccent,
    onPrimary = Color.White,
    primaryContainer = SkyContainer,
    onPrimaryContainer = NavyPrimary,
    secondary = NavyPrimary,
    onSecondary = Color.White,
    background = SurfaceLight,
    onBackground = TextPrimary,
    surface = CardWhite,
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = TextSecondary,
    error = RoseError,
    errorContainer = RoseContainer,
    onErrorContainer = RoseError,
    outline = BorderSlate
)

private val AppTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 24.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold,
        color = TextPrimary
    ),
    titleLarge = TextStyle(
        fontSize = 21.sp,
        lineHeight = 29.sp,
        fontWeight = FontWeight.Bold,
        color = TextPrimary
    ),
    titleMedium = TextStyle(
        fontSize = 18.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold,
        color = TextPrimary
    ),
    bodyLarge = TextStyle(
        fontSize = 17.sp,
        lineHeight = 27.sp,
        fontWeight = FontWeight.Normal,
        color = TextPrimary
    ),
    bodyMedium = TextStyle(
        fontSize = 15.sp,
        lineHeight = 23.sp,
        fontWeight = FontWeight.Normal,
        color = TextSecondary
    ),
    labelLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold
    ),
    labelMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium
    )
)

val CodeTextStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontSize = 14.sp,
    lineHeight = 21.sp,
    color = CodeTextColor
)

@Composable
fun ProgrammerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AppColorScheme,
        typography = AppTypography,
        content = content
    )
}
