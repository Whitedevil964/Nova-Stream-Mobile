package com.example.novastreammobile.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val CinemaColorScheme = darkColorScheme(
    primary = CinemaAccent,
    secondary = CinemaAccent,
    background = CinemaDeepBlack,
    surface = CinemaBaseBlack,
    surfaceVariant = CinemaElevated,
    onPrimary = CinemaForeground,
    onSecondary = CinemaForeground,
    onBackground = CinemaForeground,
    onSurface = CinemaForeground,
    onSurfaceVariant = CinemaForegroundMuted,
    outline = CinemaBorder
)

@Composable
fun NovaStreamMobileTheme(
    content: @Composable () -> Unit
) {
    val colorScheme = CinemaColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.background.toArgb()
            window.navigationBarColor = colorScheme.background.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
