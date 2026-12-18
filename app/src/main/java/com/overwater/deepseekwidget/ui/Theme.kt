package com.overwater.deepseekwidget.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Cool, DeepSeek-blue UI palette. Warm cream is kept only as a preset background. */
object AppColors {
    val Paper = Color(0xFFF5F7FC)
    val Ink = Color(0xFF121A2E)
    val Muted = Color(0xFF5C6882)
    val Blue = Color(0xFF4D6BFE)
    val DeepBlue = Color(0xFF1E2F8F)
    val Indigo = Color(0xFF3448D8)
    val Periwinkle = Color(0xFFB7C3FF)
    val Amber = Color(0xFFFFC46B)
    val Coral = Color(0xFFFF9B8A)
    val Card = Color(0xFFFFFFFF)
    val SoftBlue = Color(0xFFE9EDFF)
    val Outline = Color(0xFFD9DEEC)
    val Ice = Color(0xFFF5F8FF)
    val Error = Color(0xFFB34234)
}

private val LightColors = lightColorScheme(
    primary = AppColors.Blue,
    onPrimary = Color.White,
    primaryContainer = AppColors.SoftBlue,
    onPrimaryContainer = AppColors.Ink,
    secondary = AppColors.DeepBlue,
    onSecondary = Color.White,
    secondaryContainer = AppColors.SoftBlue,
    onSecondaryContainer = AppColors.Ink,
    tertiary = AppColors.Indigo,
    onTertiary = Color.White,
    background = AppColors.Paper,
    onBackground = AppColors.Ink,
    surface = AppColors.Paper,
    onSurface = AppColors.Ink,
    surfaceVariant = Color(0xFFEEF1FA),
    onSurfaceVariant = AppColors.Muted,
    surfaceContainer = AppColors.Card,
    surfaceContainerLow = AppColors.Card,
    outline = AppColors.Outline,
    outlineVariant = Color(0xFFE4E8F3),
    error = AppColors.Error,
    onError = Color.White,
)

private val AppTypography = Typography(
    headlineMedium = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.sp),
    headlineSmall = TextStyle(fontSize = 23.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.sp),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
    titleSmall = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, letterSpacing = 0.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, letterSpacing = 0.sp),
    bodySmall = TextStyle(fontSize = 12.sp, letterSpacing = 0.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.sp),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.sp),
)

@Composable
fun DeepSeekTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        typography = AppTypography,
        content = content,
    )
}
