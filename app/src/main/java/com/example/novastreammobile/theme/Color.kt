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
    ),
    SHADOW_MONARCH(
        id = "SHADOW_MONARCH",
        displayName = "Shadow Monarch",
        subtitle = "Obsidian void & abyssal violet",
        isLight = false,
        swatchPrimary = Color(0xFF8B5CF6),
        swatchSecondary = Color(0xFF38BDF8),
        swatchTertiary = Color(0xFFA855F7),
        swatchSurface = Color(0xFF07060E)
    ),
    SAKURA_BLOSSOM(
        id = "SAKURA_BLOSSOM",
        displayName = "Sakura Blossom",
        subtitle = "Velvet plum & cherry petal pink",
        isLight = false,
        swatchPrimary = Color(0xFFF472B6),
        swatchSecondary = Color(0xFFFB7185),
        swatchTertiary = Color(0xFFFBBF24),
        swatchSurface = Color(0xFF130A12)
    ),
    CYBERPUNK_NEON(
        id = "CYBERPUNK_NEON",
        displayName = "Cyberpunk Neon",
        subtitle = "Night city magenta & electric cyan",
        isLight = false,
        swatchPrimary = Color(0xFFEC4899),
        swatchSecondary = Color(0xFF22D3EE),
        swatchTertiary = Color(0xFFFACC15),
        swatchSurface = Color(0xFF060A15)
    ),
    NICHIRIN_GOLD(
        id = "NICHIRIN_GOLD",
        displayName = "Nichirin Gold",
        subtitle = "Forged charcoal & molten sun",
        isLight = false,
        swatchPrimary = Color(0xFFF59E0B),
        swatchSecondary = Color(0xFFEF4444),
        swatchTertiary = Color(0xFFFBBF24),
        swatchSurface = Color(0xFF0F0B08)
    ),
    CUSTOM(
        id = "CUSTOM",
        displayName = "Custom Studio",
        subtitle = "Your own hand-crafted palette",
        isLight = false,
        swatchPrimary = Color(0xFF8B5CF6),
        swatchSecondary = Color(0xFFEC4899),
        swatchTertiary = Color(0xFF10B981),
        swatchSurface = Color(0xFF090910)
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

    val ShadowMonarch = NovaColorTokens(
        preset = NovaThemePreset.SHADOW_MONARCH,
        isLight = false,
        primary = Color(0xFFA78BFA),
        onPrimary = Color(0xFF1E0B4B),
        primaryContainer = Color(0xFF7C3AED),
        onPrimaryContainer = Color(0xFFEDE9FE),
        secondary = Color(0xFF38BDF8),
        onSecondary = Color(0xFF082F49),
        secondaryContainer = Color(0xFF0284C7),
        onSecondaryContainer = Color(0xFFE0F2FE),
        tertiary = Color(0xFFC084FC),
        onTertiary = Color(0xFF2E1065),
        tertiaryContainer = Color(0xFF6B21A8),
        onTertiaryContainer = Color(0xFFF3E8FF),
        surface = Color(0xFF07060E),
        surfaceContainerLowest = Color(0xFF040309),
        surfaceContainerLow = Color(0xFF0E0C1A),
        surfaceContainer = Color(0xFF141124),
        surfaceContainerHigh = Color(0xFF1C1830),
        surfaceContainerHighest = Color(0xFF25203E),
        onSurface = Color(0xFFF5F3FF),
        surfaceVariant = Color(0xFF1C1830),
        onSurfaceVariant = Color(0xFFC4B5FD),
        outlineVariant = Color(0xFF3B3063)
    )

    val SakuraBlossom = NovaColorTokens(
        preset = NovaThemePreset.SAKURA_BLOSSOM,
        isLight = false,
        primary = Color(0xFFF472B6),
        onPrimary = Color(0xFF3B0724),
        primaryContainer = Color(0xFFDB2777),
        onPrimaryContainer = Color(0xFFFCE7F3),
        secondary = Color(0xFFFB7185),
        onSecondary = Color(0xFF4C0519),
        secondaryContainer = Color(0xFFE11D48),
        onSecondaryContainer = Color(0xFFFFE4E6),
        tertiary = Color(0xFFFBBF24),
        onTertiary = Color(0xFF451A03),
        tertiaryContainer = Color(0xFFB45309),
        onTertiaryContainer = Color(0xFFFEF3C7),
        surface = Color(0xFF130A12),
        surfaceContainerLowest = Color(0xFF0C050B),
        surfaceContainerLow = Color(0xFF1D101B),
        surfaceContainer = Color(0xFF241422),
        surfaceContainerHigh = Color(0xFF2F1B2C),
        surfaceContainerHighest = Color(0xFF3B2337),
        onSurface = Color(0xFFFDF2F8),
        surfaceVariant = Color(0xFF2F1B2C),
        onSurfaceVariant = Color(0xFFF9A8D4),
        outlineVariant = Color(0xFF5A3152)
    )

    val CyberpunkNeon = NovaColorTokens(
        preset = NovaThemePreset.CYBERPUNK_NEON,
        isLight = false,
        primary = Color(0xFFEC4899),
        onPrimary = Color(0xFF420624),
        primaryContainer = Color(0xFFBE185D),
        onPrimaryContainer = Color(0xFFFCE7F3),
        secondary = Color(0xFF22D3EE),
        onSecondary = Color(0xFF083344),
        secondaryContainer = Color(0xFF0891B2),
        onSecondaryContainer = Color(0xFFCFFAFE),
        tertiary = Color(0xFFFACC15),
        onTertiary = Color(0xFF422006),
        tertiaryContainer = Color(0xFFCA8A04),
        onTertiaryContainer = Color(0xFFFEF9C3),
        surface = Color(0xFF060A15),
        surfaceContainerLowest = Color(0xFF03050C),
        surfaceContainerLow = Color(0xFF0D1326),
        surfaceContainer = Color(0xFF121A33),
        surfaceContainerHigh = Color(0xFF192444),
        surfaceContainerHighest = Color(0xFF222F57),
        onSurface = Color(0xFFF8FAFC),
        surfaceVariant = Color(0xFF192444),
        onSurfaceVariant = Color(0xFF67E8F9),
        outlineVariant = Color(0xFF27396B)
    )

    val NichirinGold = NovaColorTokens(
        preset = NovaThemePreset.NICHIRIN_GOLD,
        isLight = false,
        primary = Color(0xFFF59E0B),
        onPrimary = Color(0xFF2D1600),
        primaryContainer = Color(0xFFD97706),
        onPrimaryContainer = Color(0xFFFEF3C7),
        secondary = Color(0xFFEF4444),
        onSecondary = Color(0xFF450A0A),
        secondaryContainer = Color(0xFFB91C1C),
        onSecondaryContainer = Color(0xFFFEE2E2),
        tertiary = Color(0xFFFBBF24),
        onTertiary = Color(0xFF451A03),
        tertiaryContainer = Color(0xFFB45309),
        onTertiaryContainer = Color(0xFFFEF3C7),
        surface = Color(0xFF0F0B08),
        surfaceContainerLowest = Color(0xFF090604),
        surfaceContainerLow = Color(0xFF1A130E),
        surfaceContainer = Color(0xFF211811),
        surfaceContainerHigh = Color(0xFF2B2017),
        surfaceContainerHighest = Color(0xFF382A1E),
        onSurface = Color(0xFFFFFBEB),
        surfaceVariant = Color(0xFF2B2017),
        onSurfaceVariant = Color(0xFFFCD34D),
        outlineVariant = Color(0xFF523C28)
    )

    private fun parseHex(hex: String, fallback: Color): Color = try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        fallback
    }

    fun fromCustom(spec: com.example.novastreammobile.data.local.UserPreferences.CustomThemeSpec): NovaColorTokens {
        val pri = parseHex(spec.primaryHex, Color(0xFF8B5CF6))
        val sec = parseHex(spec.secondaryHex, Color(0xFFEC4899))
        val bg = parseHex(spec.bgHex, Color(0xFF090910))
        val surf = parseHex(spec.surfaceHex, Color(0xFF12121D))
        val textCol = if (spec.isLight) Color(0xFF111827) else Color(0xFFF8FAFC)
        val mutedCol = if (spec.isLight) Color(0xFF4B5563) else Color(0xFF94A3B8)
        val outlineCol = if (spec.isLight) Color(0xFFD1D5DB) else Color(0xFF33364A)
        val onPri = if ((pri.red * 0.299f + pri.green * 0.587f + pri.blue * 0.114f) > 0.62f) Color(0xFF0B0B12) else Color.White
        return NovaColorTokens(
            preset = NovaThemePreset.CUSTOM,
            isLight = spec.isLight,
            primary = pri,
            onPrimary = onPri,
            primaryContainer = pri.copy(alpha = 0.24f),
            onPrimaryContainer = textCol,
            secondary = sec,
            onSecondary = Color.White,
            secondaryContainer = sec.copy(alpha = 0.24f),
            onSecondaryContainer = textCol,
            tertiary = sec,
            onTertiary = Color.White,
            tertiaryContainer = sec.copy(alpha = 0.20f),
            onTertiaryContainer = textCol,
            surface = bg,
            surfaceContainerLowest = bg,
            surfaceContainerLow = surf,
            surfaceContainer = surf,
            surfaceContainerHigh = surf,
            surfaceContainerHighest = surf,
            onSurface = textCol,
            surfaceVariant = surf,
            onSurfaceVariant = mutedCol,
            outlineVariant = outlineCol
        )
    }

    fun forPreset(
        preset: NovaThemePreset,
        oledBlack: Boolean,
        customSpec: com.example.novastreammobile.data.local.UserPreferences.CustomThemeSpec =
            com.example.novastreammobile.data.local.UserPreferences.CustomThemeSpec()
    ): NovaColorTokens {
        val base = when (preset) {
            NovaThemePreset.VIVID_PRISM_DARK -> VividPrismDark
            NovaThemePreset.VIVID_PRISM_LIGHT -> VividPrismLight
            NovaThemePreset.MIDNIGHT_CYAN -> MidnightCyan
            NovaThemePreset.SUNSET_DARK -> SunsetDark
            NovaThemePreset.CRIMSON_SKY -> CrimsonSky
            NovaThemePreset.FOREST_AMBER -> ForestAmber
            NovaThemePreset.SHADOW_MONARCH -> ShadowMonarch
            NovaThemePreset.SAKURA_BLOSSOM -> SakuraBlossom
            NovaThemePreset.CYBERPUNK_NEON -> CyberpunkNeon
            NovaThemePreset.NICHIRIN_GOLD -> NichirinGold
            NovaThemePreset.CUSTOM -> fromCustom(customSpec)
        }
        return base.withOledBlack(oledBlack)
    }
}
