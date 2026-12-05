package com.nambaveedu.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Dark Theme Palette (Default)
val DarkBackgroundPrimary = Color(0xFF121212)
val DarkBackgroundSecondary = Color(0xFF18181B)
val DarkCardSurface = Color(0xFF1E1E24)
val DarkAccentPrimary = Color(0xFFC6F135)
val DarkAccentSecondary = Color(0xFFFF9F43)
val DarkTextPrimary = Color(0xFFF5F5F5)
val DarkTextSecondary = Color(0xFFA1A1AA)
val DarkBorder = Color(0xFF35353B)

// Light Theme Palette
val LightBackgroundPrimary = Color(0xFFF7F8F2)
val LightBackgroundSecondary = Color(0xFFEDF0E4)
val LightCardSurface = Color(0xFFFFFFFF)
val LightAccentPrimary = Color(0xFF557A00)
val LightAccentSecondary = Color(0xFFE67E22)
val LightTextPrimary = Color(0xFF171717)
val LightTextSecondary = Color(0xFF71717A)
val LightBorder = Color(0xFFE4E4E7)

// Semantic Colors
val SemanticSuccess = Color(0xFF22C55E)
val SemanticWarning = Color(0xFFF59E0B)
val SemanticError = Color(0xFFEF4444)

@Immutable
data class NambaColors(
    val backgroundPrimary: Color,
    val backgroundSecondary: Color,
    val cardSurface: Color,
    val accentPrimary: Color,
    val accentSecondary: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    val border: Color,
    val onAccentPrimary: Color,
    val isDark: Boolean
)

val DarkNambaColors = NambaColors(
    backgroundPrimary = DarkBackgroundPrimary,
    backgroundSecondary = DarkBackgroundSecondary,
    cardSurface = DarkCardSurface,
    accentPrimary = DarkAccentPrimary,
    accentSecondary = DarkAccentSecondary,
    textPrimary = DarkTextPrimary,
    textSecondary = DarkTextSecondary,
    success = SemanticSuccess,
    warning = SemanticWarning,
    error = SemanticError,
    border = DarkBorder,
    onAccentPrimary = Color(0xFF121212),
    isDark = true
)

val LightNambaColors = NambaColors(
    backgroundPrimary = LightBackgroundPrimary,
    backgroundSecondary = LightBackgroundSecondary,
    cardSurface = LightCardSurface,
    accentPrimary = LightAccentPrimary,
    accentSecondary = LightAccentSecondary,
    textPrimary = LightTextPrimary,
    textSecondary = LightTextSecondary,
    success = SemanticSuccess,
    warning = SemanticWarning,
    error = SemanticError,
    border = LightBorder,
    onAccentPrimary = Color(0xFFFFFFFF),
    isDark = false
)

val LocalNambaColors = staticCompositionLocalOf { DarkNambaColors }
