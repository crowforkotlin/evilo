package crow.evilo.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import crow.evilo.appearance.AppearanceSettings
import crow.evilo.appearance.CustomThemeColors
import crow.evilo.appearance.ThemePreset
import kotlin.math.pow

/** Preset names follow the read-only Mihon reference; these RGB accents are app-owned. */
internal fun presetThemeColors(preset: ThemePreset): CustomThemeColors = when (preset) {
    ThemePreset.GREEN_APPLE -> CustomThemeColors(0x386A20, 0x57624B, 0x386568)
    ThemePreset.LAVENDER -> CustomThemeColors(0x6750A4, 0x625B71, 0x7D5260)
    ThemePreset.MIDNIGHT_DUSK -> CustomThemeColors(0x475D92, 0x595E71, 0x76546F)
    ThemePreset.MONOCHROME -> CustomThemeColors(0x505050, 0x5E5E5E, 0x666666)
    else -> CustomThemeColors()
}

internal fun eviloColorScheme(dark: Boolean, settings: AppearanceSettings = AppearanceSettings()): ColorScheme {
    val base = eviloBaseColorScheme(dark)
    // Dynamic color is resolved by the platform; its portable and pre-Android-12 fallback is teal.
    if (settings.preset == ThemePreset.TEAL || settings.preset == ThemePreset.DYNAMIC) return base
    val colors = if (settings.preset == ThemePreset.CUSTOM) settings.customColors else presetThemeColors(settings.preset)
    fun rgb(value: Int) = Color(0xFF000000L or value.toLong())
    fun container(value: Int) = lerp(if (dark) Color.Black else Color.White, rgb(value), if (dark) 0.28f else 0.16f)
    val primary = themeAccent(colors.primary, dark)
    val secondary = themeAccent(colors.secondary, dark)
    val tertiary = themeAccent(colors.tertiary, dark)
    val primaryContainer = container(colors.primary)
    val secondaryContainer = container(colors.secondary)
    val tertiaryContainer = container(colors.tertiary)
    return base.copy(
        primary = primary, onPrimary = themeForeground(primary),
        primaryContainer = primaryContainer, onPrimaryContainer = themeForeground(primaryContainer),
        secondary = secondary, onSecondary = themeForeground(secondary),
        secondaryContainer = secondaryContainer, onSecondaryContainer = themeForeground(secondaryContainer),
        tertiary = tertiary, onTertiary = themeForeground(tertiary),
        tertiaryContainer = tertiaryContainer, onTertiaryContainer = themeForeground(tertiaryContainer),
        surfaceTint = primary,
        inversePrimary = themeAccent(colors.primary, !dark),
    )
}

private fun themeAccent(value: Int, dark: Boolean): Color {
    val seed = Color(0xFF000000L or value.toLong())
    val foreground = if (dark) Color.Black else Color.White
    val target = if (dark) Color.White else Color.Black
    val base = eviloBaseColorScheme(dark)
    val surfaces = listOf(base.background, base.surface, base.surfaceContainerLowest,
        base.surfaceContainerLow, base.surfaceContainer, base.surfaceContainerHigh, base.surfaceContainerHighest)
    var result = seed
    for (step in 0..20) {
        result = lerp(seed, target, step / 20f)
        if (themeContrast(result, foreground) >= 4.5 && surfaces.all { themeContrast(result, it) >= 4.5 }) break
    }
    return result
}

internal fun themeForeground(color: Color): Color =
    if (themeContrast(color, Color.White) >= themeContrast(color, Color.Black)) Color.White else Color.Black

internal fun themeContrast(first: Color, second: Color): Double {
    fun luminance(color: Color): Double {
        fun channel(value: Float): Double = if (value <= 0.04045f) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
        return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
    }
    val a = luminance(first)
    val b = luminance(second)
    return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
}
