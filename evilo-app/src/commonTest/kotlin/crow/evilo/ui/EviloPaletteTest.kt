package crow.evilo.ui

import crow.evilo.appearance.AppearanceSettings
import crow.evilo.appearance.CustomThemeColors
import crow.evilo.appearance.ThemePreset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EviloPaletteTest {
    @Test
    fun dynamicHasDeterministicPortableTealFallback() {
        for (dark in listOf(false, true)) {
            assertEquals(eviloColorScheme(dark), eviloColorScheme(dark, AppearanceSettings(preset = ThemePreset.DYNAMIC)))
        }
    }

    @Test
    fun presetsAndExtremeCustomSeedsKeepReadableLabelsAndStableNeutralRoles() {
        for (dark in listOf(false, true)) {
            val base = eviloColorScheme(dark)
            val settings = ThemePreset.entries.filter { it != ThemePreset.CUSTOM }.map { AppearanceSettings(preset = it) } +
                listOf(CustomThemeColors(0, 0xFFFFFF, 0xFFFF00), CustomThemeColors(0xFFFFFF, 0, 0x0000FF))
                    .map { AppearanceSettings(preset = ThemePreset.CUSTOM, customColors = it) }
            for (setting in settings) {
                val scheme = eviloColorScheme(dark, setting)
                for ((background, foreground) in listOf(scheme.primary to scheme.onPrimary,
                    scheme.secondary to scheme.onSecondary, scheme.tertiary to scheme.onTertiary,
                    scheme.primaryContainer to scheme.onPrimaryContainer,
                    scheme.secondaryContainer to scheme.onSecondaryContainer,
                    scheme.tertiaryContainer to scheme.onTertiaryContainer)) {
                    assertTrue(themeContrast(background, foreground) >= 4.5, "$dark/${setting.preset}")
                }
                if (setting.preset != ThemePreset.TEAL && setting.preset != ThemePreset.DYNAMIC) {
                    for (accent in listOf(scheme.primary, scheme.secondary, scheme.tertiary)) {
                        for (surface in listOf(scheme.background, scheme.surface, scheme.surfaceContainerLowest,
                            scheme.surfaceContainerLow, scheme.surfaceContainer, scheme.surfaceContainerHigh, scheme.surfaceContainerHighest)) {
                            assertTrue(themeContrast(accent, surface) >= 4.5, "$dark/${setting.preset}: accent on surface")
                        }
                    }
                }
                assertEquals(base.surface, scheme.surface)
                assertEquals(base.background, scheme.background)
                assertEquals(base.error, scheme.error)
            }
        }
    }
}
