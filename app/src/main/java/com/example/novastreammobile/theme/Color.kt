package com.example.novastreammobile.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Legacy aliases retained during gradual screen migration & dark video surfaces
val CinemaDeepBlack = Color(0xFF0A0810)
val CinemaBaseBlack = Color(0xFF15121B)
val CinemaElevated = Color(0xFF221E28)

val CinemaAccent = Color(0xFF6D28D9)
val CinemaAccentGlow = Color(0x33D3BBFF)

val CinemaForeground = Color(0xFFE8E0EE)
val CinemaForegroundMuted = Color(0xFFCCC3D7)

val CinemaBorder = Color(0xFF4A4455)
val CinemaSurface = Color(0xFF1D1A24)

/**
 * Stitch UI/UX v2 Theme Presets (derived directly from Stitch NovaStream Vivid Prism & palette specs).
 */
enum class NovaThemePreset(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val isLight: Boolean,
    val swatchPrimary: Color,
    val swatchSecondary: Color,
    val swatchTertiary: Color,
    val swatchSurface: Color
) {
    VIVID_PRISM_DARK(
        id = "VIVID_PRISM_DARK",
        displayName = "Vivid Prism Dark",
        subtitle = "Electric violet & midnight plum",
        isLight = false,
        swatchPrimary = Color(0xFFD3BBFF),
        swatchSecondary = Color(0xFFFFB599),
        swatchTertiary = Color(0xFF6BD8CB),
        swatchSurface = Color(0xFF15121B)
    ),
    VIVID_PRISM_LIGHT(
        id = "VIVID_PRISM_LIGHT",
        displayName = "Vivid Prism Light",
        subtitle = "Clean daylight lavender & prism violet",
        isLight = true,
        swatchPrimary = Color(0xFF5300B7),
        swatchSecondary = Color(0xFFA73A00),
        swatchTertiary = Color(0xFF004A43),
        swatchSurface = Color(0xFFFEF7FF)
    ),
    MIDNIGHT_CYAN(
        id = "MIDNIGHT_CYAN",
        displayName = "Midnight Cyan",
        subtitle = "Deep slate & neon sky cyan",
        isLight = false,
        swatchPrimary = Color(0xFF6CD3F7),
        swatchSecondary = Color(0xFFFFB3B6),
        swatchTertiary = Color(0xFFFFB77D),
        swatchSurface = Color(0xFF0F1416)
    ),
    SUNSET_DARK(
        id = "SUNSET_DARK",
        displayName = "Sunset Ember",
        subtitle = "Warm espresso & fiery tangerine",
        isLight = false,
        swatchPrimary = Color(0xFFFFB599),
        swatchSecondary = Color(0xFFFFB1C7),
        swatchTertiary = Color(0xFF6BD8CB),
        swatchSurface = Color(0xFF1D100B)
    ),
    CRIMSON_SKY(
        id = "CRIMSON_SKY",
        displayName = "Crimson & Sky",
        subtitle = "Daylight rose paper & cobalt sky",
        isLight = true,
        swatchPrimary = Color(0xFF95002A),
        swatchSecondary = Color(0xFF006398),
        swatchTertiary = Color(0xFF00533B),
        swatchSurface = Color(0xFFFFF8F7)
    ),
    FOREST_AMBER(
        id = "FOREST_AMBER",
        displayName = "Forest & Amber",
        subtitle = "Crisp sage paper & warm amber",
        isLight = true,
        swatchPrimary = Color(0xFF005D42),
        swatchSecondary = Color(0xFF904D00),
        swatchTertiary = Color(0xFF0047BF),
        swatchSurface = Color(0xFFF6FBF5)
    );

    companion object {
        fun fromId(id: String?): NovaThemePreset {
            return entries.firstOrNull { it.id == id } ?: VIVID_PRISM_DARK
        }
    }
}

@Immutable
data class NovaColorTokens(
    val preset: NovaThemePreset,
    val isLight: Boolean,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val onSecondary: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val tertiary: Color,
    val onTertiary: Color,
    val tertiaryContainer: Color,
    val onTertiaryContainer: Color,
    val surface: Color,
    val surfaceContainerLowest: Color,
    val surfaceContainerLow: Color,
    val surfaceContainer: Color,
    val surfaceContainerHigh: Color,
    val surfaceContainerHighest: Color,
    val onSurface: Color,
    val surfaceVariant: Color,
    val onSurfaceVariant: Color,
    val outlineVariant: Color,
    val error: Color = Color(0xFFFF5A5F),
    val heroScrim: Color = Color(0xFF0D0A14)
) {
    fun withOledBlack(enabled: Boolean): NovaColorTokens {
        if (!enabled || isLight) return this
        return copy(
            surface = Color(0xFF000000),
            surfaceContainerLowest = Color(0xFF000000),
            surfaceContainerLow = Color(0xFF09090D),
            surfaceContainer = Color(0xFF111117),
            surfaceContainerHigh = Color(0xFF191921),
            surfaceContainerHighest = Color(0xFF23232D)
        )
    }
}

object NovaThemeTokens {
    val VividPrismDark = NovaColorTokens(
        preset = NovaThemePreset.VIVID_PRISM_DARK,
        isLight = false,
        primary = Color(0xFFD3BBFF),
        onPrimary = Color(0xFF3F008D),
        primaryContainer = Color(0xFF6D28D9),
        onPrimaryContainer = Color(0xFFDAC5FF),
        secondary = Color(0xFFFFB599),
        onSecondary = Color(0xFF5A1C00),
        secondaryContainer = Color(0xFFF66018),
        onSecondaryContainer = Color(0xFF320C00),
        tertiary = Color(0xFF6BD8CB),
        onTertiary = Color(0xFF003732),
        tertiaryContainer = Color(0xFF00645B),
        onTertiaryContainer = Color(0xFF75E2D4),
        surface = Color(0xFF15121B),
        surfaceContainerLowest = Color(0xFF100D16),
        surfaceContainerLow = Color(0xFF1D1A24),
        surfaceContainer = Color(0xFF221E28),
        surfaceContainerHigh = Color(0xFF2C2833),
        surfaceContainerHighest = Color(0xFF37333E),
        onSurface = Color(0xFFE8E0EE),
        surfaceVariant = Color(0xFF2C2833),
        onSurfaceVariant = Color(0xFFCCC3D7),
        outlineVariant = Color(0xFF4A4455)
    )

    val VividPrismLight = NovaColorTokens(
        preset = NovaThemePreset.VIVID_PRISM_LIGHT,
        isLight = true,
        primary = Color(0xFF5300B7),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFF6D28D9),
        onPrimaryContainer = Color(0xFFDAC5FF),
        secondary = Color(0xFFA73A00),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFFD651E),
        onSecondaryContainer = Color(0xFF571A00),
        tertiary = Color(0xFF004A43),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFF00645B),
        onTertiaryContainer = Color(0xFF75E2D4),
        surface = Color(0xFFFEF7FF),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF9F1FF),
        surfaceContainer = Color(0xFFF3EBF9),
        surfaceContainerHigh = Color(0xFFEDE5F3),
        surfaceContainerHighest = Color(0xFFE8E0EE),
        onSurface = Color(0xFF1D1A24),
        surfaceVariant = Color(0xFFE8E0EE),
        onSurfaceVariant = Color(0xFF4A4455),
        outlineVariant = Color(0xFFCCC3D7)
    )

    val MidnightCyan = NovaColorTokens(
        preset = NovaThemePreset.MIDNIGHT_CYAN,
        isLight = false,
        primary = Color(0xFF6CD3F7),
        onPrimary = Color(0xFF003543),
        primaryContainer = Color(0xFF269DBE),
        onPrimaryContainer = Color(0xFF00212B),
        secondary = Color(0xFFFFB3B6),
        onSecondary = Color(0xFF68001A),
        secondaryContainer = Color(0xFFCC003C),
        onSecondaryContainer = Color(0xFFFFDCDC),
        tertiary = Color(0xFFFFB77D),
        onTertiary = Color(0xFF4D2600),
        tertiaryContainer = Color(0xFF7A3E00),
        onTertiaryContainer = Color(0xFFFFDCC2),
        surface = Color(0xFF0F1416),
        surfaceContainerLowest = Color(0xFF0A0F11),
        surfaceContainerLow = Color(0xFF171C1E),
        surfaceContainer = Color(0xFF1B2022),
        surfaceContainerHigh = Color(0xFF262B2D),
        surfaceContainerHighest = Color(0xFF313538),
        onSurface = Color(0xFFDFE3E6),
        surfaceVariant = Color(0xFF3E484D),
        onSurfaceVariant = Color(0xFFBDC8CE),
        outlineVariant = Color(0xFF3E484D)
    )

    val SunsetDark = NovaColorTokens(
        preset = NovaThemePreset.SUNSET_DARK,
        isLight = false,
        primary = Color(0xFFFFB599),
        onPrimary = Color(0xFF5A1C00),
        primaryContainer = Color(0xFFF66018),
        onPrimaryContainer = Color(0xFF401100),
        secondary = Color(0xFFFFB1C7),
        onSecondary = Color(0xFF650031),
        secondaryContainer = Color(0xFFBE0062),
        onSecondaryContainer = Color(0xFFFFD0DC),
        tertiary = Color(0xFF6BD8CB),
        onTertiary = Color(0xFF003732),
        tertiaryContainer = Color(0xFF00645B),
        onTertiaryContainer = Color(0xFF75E2D4),
        surface = Color(0xFF1D100B),
        surfaceContainerLowest = Color(0xFF170B07),
        surfaceContainerLow = Color(0xFF261813),
        surfaceContainer = Color(0xFF2B1C17),
        surfaceContainerHigh = Color(0xFF362621),
        surfaceContainerHighest = Color(0xFF42312B),
        onSurface = Color(0xFFF8DDD4),
        surfaceVariant = Color(0xFF5A4138),
        onSurfaceVariant = Color(0xFFE2BFB2),
        outlineVariant = Color(0xFF5A4138)
    )

    val CrimsonSky = NovaColorTokens(
        preset = NovaThemePreset.CRIMSON_SKY,
        isLight = true,
        primary = Color(0xFF95002A),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFBE123C),
        onPrimaryContainer = Color(0xFFFFD0D2),
        secondary = Color(0xFF006398),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFF5BB8FE),
        onSecondaryContainer = Color(0xFF00476E),
        tertiary = Color(0xFF00533B),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFF047857),
        onTertiaryContainer = Color(0xFF9FFDD3),
        surface = Color(0xFFFFF8F7),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFFFF0F0),
        surfaceContainer = Color(0xFFFFE9E9),
        surfaceContainerHigh = Color(0xFFFFE1E2),
        surfaceContainerHighest = Color(0xFFF9DCDC),
        onSurface = Color(0xFF271718),
        surfaceVariant = Color(0xFFFFDADB),
        onSurfaceVariant = Color(0xFF5B4041),
        outlineVariant = Color(0xFFE3BDBF)
    )

    val ForestAmber = NovaColorTokens(
        preset = NovaThemePreset.FOREST_AMBER,
        isLight = true,
        primary = Color(0xFF005D42),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFF047857),
        onPrimaryContainer = Color(0xFF9FFDD3),
        secondary = Color(0xFF904D00),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFFE932C),
        onSecondaryContainer = Color(0xFF663500),
        tertiary = Color(0xFF0047BF),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFF1D4ED8),
        onTertiaryContainer = Color(0xFFDBEAFE),
        surface = Color(0xFFF6FBF5),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF0F5F0),
        surfaceContainer = Color(0xFFEBEFEA),
        surfaceContainerHigh = Color(0xFFE5E9E4),
        surfaceContainerHighest = Color(0xFFDFE4DF),
        onSurface = Color(0xFF181D1A),
        surfaceVariant = Color(0xFFD9E5DD),
        onSurfaceVariant = Color(0xFF3E4943),
        outlineVariant = Color(0xFFBDC9C1)
    )

    fun forPreset(preset: NovaThemePreset, oledBlack: Boolean): NovaColorTokens {
        val base = when (preset) {
            NovaThemePreset.VIVID_PRISM_DARK -> VividPrismDark
            NovaThemePreset.VIVID_PRISM_LIGHT -> VividPrismLight
            NovaThemePreset.MIDNIGHT_CYAN -> MidnightCyan
            NovaThemePreset.SUNSET_DARK -> SunsetDark
            NovaThemePreset.CRIMSON_SKY -> CrimsonSky
            NovaThemePreset.FOREST_AMBER -> ForestAmber
        }
        return base.withOledBlack(oledBlack)
    }
}
