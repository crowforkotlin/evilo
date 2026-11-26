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
            assertEquals(eviloColorScheme(dark, AppearanceSettings(preset = ThemePreset.TEAL)),
                eviloColorScheme(dark, AppearanceSettings(preset = ThemePreset.DYNAMIC)))
        }
    }

    @Test
    fun defaultSchemeIsAchromaticApartFromSemanticErrors() {
        assertEquals(ThemePreset.MONOCHROME, AppearanceSettings().preset)
        for (dark in listOf(false, true)) {
            val scheme = eviloColorScheme(dark)
            for (color in listOf(scheme.primary, scheme.secondary, scheme.tertiary, scheme.surface,
                scheme.background, scheme.surfaceContainer, scheme.onSurface)) {
                assertEquals(color.red, color.green)
                assertEquals(color.green, color.blue)
            }
        }
    }

    @Test
    fun historicalBlackAndWhiteUseTheSingleDefaultPalette() {
        for (dark in listOf(false, true)) {
            val default = eviloColorScheme(dark)
            assertEquals(default, eviloColorScheme(dark, AppearanceSettings(preset = ThemePreset.BLACK)))
            assertEquals(default, eviloColorScheme(dark, AppearanceSettings(preset = ThemePreset.WHITE)))
        }
        assertEquals(androidx.compose.ui.graphics.Color.White, eviloColorScheme(false).surface)
    }

    @Test
    fun presetsAndExtremeCustomSeedsKeepReadableLabelsAndStableErrorRoles() {
        for (dark in listOf(false, true)) {
            val base = eviloColorScheme(dark, AppearanceSettings(preset = ThemePreset.TEAL))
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
                if (setting.preset in setOf(ThemePreset.TEAL, ThemePreset.DYNAMIC, ThemePreset.CUSTOM)) {
                    assertEquals(base.surface, scheme.surface)
                    assertEquals(base.background, scheme.background)
                }
                for (surface in listOf(scheme.background, scheme.surface, scheme.surfaceContainerLowest,
                    scheme.surfaceContainerLow, scheme.surfaceContainer, scheme.surfaceContainerHigh, scheme.surfaceContainerHighest)) {
                    assertTrue(themeContrast(surface, scheme.onSurface) >= 4.5, "$dark/${setting.preset}: text on surface")
                }
                assertEquals(base.error, scheme.error)
            }
        }
    }
}
