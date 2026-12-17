package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class LiaExtendedColors(
    val isDark: Boolean,
    val background: Color,
    val surfaceCard: Color,
    val surfaceElevated: Color,
    val cardBorder: Color,
    val cardBorderActive: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accentPurple: Color,
    val accentViolet: Color,
    val accentMagenta: Color,
    val accentGold: Color,
    val orbCyan: Color,
    val navCapsuleBg: Color,
    val badgeAmberBg: Color,
    val badgeAmberText: Color,
    val readyTeal: Color,
    val dangerRed: Color
)

private val DarkExtendedColors = LiaExtendedColors(
    isDark = true,
    background = LiaBackgroundDark,
    surfaceCard = LiaCardDark,
    surfaceElevated = LiaCardElevatedDark,
    cardBorder = LiaBorderPurple,
    cardBorderActive = LiaPrimaryPurple,
    textPrimary = LiaTextPrimaryDark,
    textSecondary = LiaTextSecondaryDark,
    accentPurple = LiaPrimaryPurple,
    accentViolet = LiaBrightViolet,
    accentMagenta = LiaMagentaGlow,
    accentGold = LiaGoldActive,
    orbCyan = LiaOrbCyan,
    navCapsuleBg = Color(0xFF1A1438),
    badgeAmberBg = LiaAmberBadgeBg,
    badgeAmberText = LiaAmberText,
    readyTeal = LiaReadyTeal,
    dangerRed = LiaDangerRed
)

private val LightExtendedColors = LiaExtendedColors(
    isDark = false,
    background = LiaBackgroundLight,
    surfaceCard = LiaSurfaceLight,
    surfaceElevated = LiaCardLight,
    cardBorder = LiaBorderLight,
    cardBorderActive = LiaPrimaryPurple,
    textPrimary = LiaTextPrimaryLight,
    textSecondary = LiaTextSecondaryLight,
    accentPurple = LiaPrimaryPurple,
    accentViolet = LiaBrightViolet,
    accentMagenta = LiaMagentaGlow,
    accentGold = Color(0xFFD97706),
    orbCyan = Color(0xFF0284C7),
    navCapsuleBg = Color(0xFFF0EBFF),
    badgeAmberBg = Color(0xFFFEF3C7),
    badgeAmberText = Color(0xFFB45309),
    readyTeal = Color(0xFF0D9488),
    dangerRed = Color(0xFFDC2626)
)

val LocalLiaColors = staticCompositionLocalOf { DarkExtendedColors }

private val LiaDarkScheme = darkColorScheme(
    primary = LiaPrimaryPurple,
    onPrimary = Color.White,
    secondary = LiaBrightViolet,
    onSecondary = Color.White,
    tertiary = LiaGoldActive,
    background = LiaBackgroundDark,
    onBackground = LiaTextPrimaryDark,
    surface = LiaSurfaceDark,
    onSurface = LiaTextPrimaryDark,
    surfaceVariant = LiaCardDark,
    onSurfaceVariant = LiaTextSecondaryDark,
    outline = LiaBorderPurple,
    error = LiaDangerRed
)

private val LiaLightScheme = lightColorScheme(
    primary = LiaPrimaryPurple,
    onPrimary = Color.White,
    secondary = LiaBrightViolet,
    onSecondary = Color.White,
    tertiary = Color(0xFFD97706),
    background = LiaBackgroundLight,
    onBackground = LiaTextPrimaryLight,
    surface = LiaSurfaceLight,
    onSurface = LiaTextPrimaryLight,
    surfaceVariant = LiaCardLight,
    onSurfaceVariant = LiaTextSecondaryLight,
    outline = LiaBorderLight,
    error = Color(0xFFDC2626)
)

@Composable
fun LiaTheme(
    themeMode: String = "Dark",
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        "Light" -> false
        "System" -> isSystemInDarkTheme()
        else -> true
    }
    val extendedColors = if (useDark) DarkExtendedColors else LightExtendedColors
    val materialScheme = if (useDark) LiaDarkScheme else LiaLightScheme

    CompositionLocalProvider(LocalLiaColors provides extendedColors) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = LiaTypography,
            content = content
        )
    }
}
