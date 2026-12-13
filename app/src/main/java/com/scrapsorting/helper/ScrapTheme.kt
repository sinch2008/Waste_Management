package com.scrapsorting.helper

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * High-contrast, outdoor/workshop-readable Material 3 theme for
 * AI-based Scrap Sorting Helper (Local Scrap Sorting Centre).
 */
object ScrapColors {
    val ForestPrimary = Color(0xFF1B6B43)
    val ForestDark = Color(0xFF124D30)
    val ForestContainer = Color(0xFFDFF2E7)
    val MintSurface = Color(0xFFF3F8F5)
    val CardWhite = Color(0xFFFFFFFF)
    val InkDark = Color(0xFF13221A)
    val InkMuted = Color(0xFF4F6358)
    val BorderSoft = Color(0xFFD5E3DB)

    val DangerRed = Color(0xFFD32F2F)
    val DangerRedDark = Color(0xFF9A1B1B)
    val DangerBg = Color(0xFFFDECEC)
    val DangerBorder = Color(0xFFEF9A9A)

    val CautionAmber = Color(0xFFE65100)
    val CautionBg = Color(0xFFFFF4E5)
    val CautionBorder = Color(0xFFFFCC80)

    val CameraBackdrop = Color(0xFF121815)
}

private val ScrapLightColorScheme = lightColorScheme(
    primary = ScrapColors.ForestPrimary,
    onPrimary = Color.White,
    primaryContainer = ScrapColors.ForestContainer,
    onPrimaryContainer = ScrapColors.ForestDark,
    secondary = Color(0xFF2E7D32),
    onSecondary = Color.White,
    background = ScrapColors.MintSurface,
    onBackground = ScrapColors.InkDark,
    surface = ScrapColors.CardWhite,
    onSurface = ScrapColors.InkDark,
    surfaceVariant = Color(0xFFE8F0EB),
    onSurfaceVariant = ScrapColors.InkMuted,
    error = ScrapColors.DangerRed,
    onError = Color.White,
    outline = ScrapColors.BorderSoft
)

private val ScrapTypography = Typography(
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.3).sp
    ),
    headlineSmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 27.sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    )
)

@Composable
fun ScrapSortingTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ScrapLightColorScheme,
        typography = ScrapTypography,
        content = content
    )
}
