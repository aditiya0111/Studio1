package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val HookLensDarkColorScheme = darkColorScheme(
    primary = ElectricLime,
    onPrimary = OnElectricLime,
    primaryContainer = ElectricLimeContainer,
    onPrimaryContainer = ElectricLime,
    secondary = CyanPulse,
    onSecondary = OnElectricLime,
    secondaryContainer = CyanContainer,
    onSecondaryContainer = CyanPulse,
    tertiary = MintVerified,
    onTertiary = OnElectricLime,
    tertiaryContainer = MintContainer,
    onTertiaryContainer = MintVerified,
    error = CoralSignal,
    onError = OnElectricLime,
    errorContainer = CoralContainer,
    onErrorContainer = CoralSignal,
    background = ObsidianBase,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBase,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianElevated,
    surfaceContainerHigh = ObsidianHighest,
    surfaceContainerHighest = ObsidianHighest,
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorder,
)

val HookLensShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun HookLensTheme(
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = false
                    isAppearanceLightNavigationBars = false
                }
            }
        }
    }

    MaterialTheme(
        colorScheme = HookLensDarkColorScheme,
        typography = HookLensTypography,
        shapes = HookLensShapes,
        content = content
    )
}
