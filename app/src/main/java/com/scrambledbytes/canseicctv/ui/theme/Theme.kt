package com.scrambledbytes.canseicctv.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val CanseiColorScheme = darkColorScheme(
    primary = Lime,
    onPrimary = OnLime,
    primaryContainer = LimeWash,
    onPrimaryContainer = LimeBright,
    inversePrimary = LimeDeep,
    secondary = Paper,
    onSecondary = Ink,
    secondaryContainer = SurfaceHigher,
    onSecondaryContainer = Paper,
    tertiary = Live,
    onTertiary = Color.White,
    tertiaryContainer = LiveWash,
    onTertiaryContainer = LiveBright,
    background = Ink,
    onBackground = Paper,
    surface = InkRaised,
    onSurface = Paper,
    surfaceVariant = Surface,
    onSurfaceVariant = Muted,
    surfaceTint = Lime,
    inverseSurface = Paper,
    inverseOnSurface = Ink,
    error = Live,
    onError = Color.White,
    errorContainer = LiveWash,
    onErrorContainer = LiveBright,
    outline = Outline,
    outlineVariant = OutlineSoft,
    scrim = Color.Black,
    surfaceBright = SurfaceHigher,
    surfaceDim = Ink,
    surfaceContainerLowest = InkDeep,
    surfaceContainerLow = InkRaised,
    surfaceContainer = InkRaised,
    surfaceContainerHigh = Surface,
    surfaceContainerHighest = SurfaceHigh,
)

private val CanseiShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun CanseiTheme(
    @Suppress("UNUSED_PARAMETER") darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
            }
        }
    }
    MaterialTheme(
        colorScheme = CanseiColorScheme,
        typography = CanseiTypography,
        shapes = CanseiShapes,
        content = content,
    )
}
