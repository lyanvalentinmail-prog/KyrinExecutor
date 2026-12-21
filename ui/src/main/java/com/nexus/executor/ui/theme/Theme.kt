package com.nexus.executor.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val NexusColorScheme = darkColorScheme(
    primary = VioletPrimary,
    onPrimary = NexusBlack,
    primaryContainer = VioletDim,
    onPrimaryContainer = VioletSoft,
    secondary = VioletBright,
    onSecondary = NexusBlack,
    secondaryContainer = NexusSurfaceHigh,
    onSecondaryContainer = VioletSoft,
    tertiary = VioletSoft,
    onTertiary = NexusBlack,
    background = NexusBlack,
    onBackground = TextPrimary,
    surface = NexusBlack,
    onSurface = TextPrimary,
    surfaceVariant = NexusSurfaceHigh,
    onSurfaceVariant = TextSecondary,
    surfaceContainer = NexusSurface,
    surfaceContainerHigh = NexusSurfaceHigh,
    outline = NexusBorder,
    outlineVariant = NexusBorder,
    error = LevelError,
    onError = NexusBlack,
)

private val NexusTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        letterSpacing = (-0.5).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 21.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        letterSpacing = 0.4.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 0.3.sp,
    ),
)

/**
 * Nexus Executor theme: always dark, AMOLED black with violet accents.
 * The system dark-mode setting is ignored on purpose – the brand is black.
 */
@Composable
fun NexusTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NexusColorScheme,
        typography = NexusTypography,
        content = content,
    )
}
