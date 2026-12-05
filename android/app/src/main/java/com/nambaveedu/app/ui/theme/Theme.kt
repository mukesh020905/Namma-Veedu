package com.nambaveedu.app.ui.theme

import android.provider.Settings
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

val LocalReducedMotion = staticCompositionLocalOf { false }

private val DarkColorScheme = darkColorScheme(
    primary = DarkAccentPrimary,
    onPrimary = DarkBackgroundPrimary,
    secondary = DarkAccentSecondary,
    onSecondary = DarkBackgroundPrimary,
    background = DarkBackgroundPrimary,
    onBackground = DarkTextPrimary,
    surface = DarkCardSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkBackgroundSecondary,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkBorder,
    error = SemanticError
)

private val LightColorScheme = lightColorScheme(
    primary = LightAccentPrimary,
    onPrimary = LightCardSurface,
    secondary = LightAccentSecondary,
    onSecondary = LightCardSurface,
    background = LightBackgroundPrimary,
    onBackground = LightTextPrimary,
    surface = LightCardSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightBackgroundSecondary,
    onSurfaceVariant = LightTextSecondary,
    outline = LightBorder,
    error = SemanticError
)

val NambaShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun NambaVeeduTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val animatorScale = try {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
    } catch (_: Exception) {
        1f
    }
    val reducedMotion = animatorScale == 0f
    val nambaColors = if (darkTheme) DarkNambaColors else LightNambaColors
    val materialScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(
        LocalNambaColors provides nambaColors,
        LocalReducedMotion provides reducedMotion
    ) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = NambaTypography,
            shapes = NambaShapes,
            content = content
        )
    }
}

object NambaTheme {
    val colors: NambaColors
        @Composable get() = LocalNambaColors.current
    val reducedMotion: Boolean
        @Composable get() = LocalReducedMotion.current
}
