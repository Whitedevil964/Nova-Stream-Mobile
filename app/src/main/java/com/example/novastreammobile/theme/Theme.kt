package com.example.novastreammobile.theme

import android.app.Activity
import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.example.novastreammobile.data.local.UserPreferences

val LocalNovaColors = staticCompositionLocalOf { NovaThemeTokens.VividPrismDark }

object NovaTheme {
    val colors: NovaColorTokens
        @Composable get() = LocalNovaColors.current
}

/**
 * Live observable theme controller so Settings changes take effect immediately across all screens.
 */
object NovaThemeState {
    var preset by mutableStateOf(NovaThemePreset.VIVID_PRISM_DARK)
        private set
    var oledBlack by mutableStateOf(false)
        private set
    var customSpec by mutableStateOf(UserPreferences.CustomThemeSpec())
        private set
    private var initialized = false

    fun ensureInitialized(context: Context) {
        if (!initialized) {
            preset = NovaThemePreset.fromId(UserPreferences.getThemePreset(context))
            oledBlack = UserPreferences.getPureBlackOledMode(context)
            customSpec = UserPreferences.getCustomThemeSpec(context)
            initialized = true
        }
    }

    fun selectPreset(context: Context, newPreset: NovaThemePreset) {
        UserPreferences.setThemePreset(context, newPreset.id)
        preset = newPreset
        initialized = true
    }

    fun updateCustomTheme(context: Context, spec: UserPreferences.CustomThemeSpec) {
        UserPreferences.setCustomThemeSpec(context, spec)
        UserPreferences.setThemePreset(context, NovaThemePreset.CUSTOM.id)
        customSpec = spec
        preset = NovaThemePreset.CUSTOM
        initialized = true
    }

    fun setOled(context: Context, enabled: Boolean) {
        UserPreferences.setPureBlackOledMode(context, enabled)
        oledBlack = enabled
        initialized = true
    }
}

private fun NovaColorTokens.toMaterialColorScheme() = if (isLight) {
    lightColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = onTertiary,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onTertiaryContainer,
        background = surface,
        onBackground = onSurface,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceContainerHigh,
        onSurfaceVariant = onSurfaceVariant,
        outline = outlineVariant,
        outlineVariant = outlineVariant
    )
} else {
    darkColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = onTertiary,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onTertiaryContainer,
        background = surface,
        onBackground = onSurface,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceContainerHigh,
        onSurfaceVariant = onSurfaceVariant,
        outline = outlineVariant,
        outlineVariant = outlineVariant
    )
}

@Composable
fun NovaStreamMobileTheme(
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    NovaThemeState.ensureInitialized(context)

    val tokens = NovaThemeTokens.forPreset(
        preset = NovaThemeState.preset,
        oledBlack = NovaThemeState.oledBlack,
        customSpec = NovaThemeState.customSpec
    )
    val colorScheme = tokens.toMaterialColorScheme()
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            @Suppress("DEPRECATION")
            window.statusBarColor = tokens.surface.toArgb()
            @Suppress("DEPRECATION")
            window.navigationBarColor = tokens.surfaceContainerLow.toArgb()
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = tokens.isLight
            controller.isAppearanceLightNavigationBars = tokens.isLight
        }
    }

    CompositionLocalProvider(LocalNovaColors provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
