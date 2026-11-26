package crow.evilo.storage

import crow.evilo.appearance.AppearanceSettings
import crow.evilo.appearance.ThemePreset
import crow.evilo.feature.reader.ReaderDirection
import crow.evilo.feature.reader.ReaderGuideState
import crow.evilo.feature.reader.ReaderLayout
import crow.evilo.feature.reader.ReaderReadingProgress
import crow.evilo.feature.reader.ReaderSettings
import crow.evilo.feature.reader.ReaderWorkKey
import crow.evilo.feature.reader.ReaderWorkOverride
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Uses the production codec with encodeDefaults=true, not an in-memory store alone. */
class NullableReaderPreferencesTest {
    private val work = ReaderWorkKey("source", "plugin", "work")

    @Test
    fun defaultBrightnessDoesNotBlockPresetOrGuideWrites() {
        for (preset in ThemePreset.entries) {
            val preferences = EviloPreferences(themePreset = preset, readerGuide = ReaderGuideState(1))
            val restored = EviloPreferencesCodec.decode(EviloPreferencesCodec.encode(preferences))
            assertEquals(preferences, restored)
            assertNull(restored.readerSettings.brightnessPercent)
        }
    }

    @Test
    fun absentImageAnchorAndPartialWorkOverrideRoundTripAsNullNotZero() {
        val preferences = EviloPreferences(
            readerPositions = listOf(ReaderReadingProgress(work, "chapter", textCharacter = 64)),
            readerWorkOverrides = listOf(ReaderWorkOverride(work, direction = ReaderDirection.RIGHT_TO_LEFT)),
        )
        val restored = EviloPreferencesCodec.decode(EviloPreferencesCodec.encode(preferences))
        assertEquals(preferences, restored)
        assertNull(restored.readerPositions.single().imageIndex)
        assertNull(restored.readerWorkOverrides.single().layout)
        assertNull(restored.readerWorkOverrides.single().fit)
    }

    @Test
    fun explicitZeroImageAnchorAndFirstEnumValueAreNotOmitted() {
        val preferences = EviloPreferences(
            readerSettings = ReaderSettings(brightnessPercent = 50),
            readerPositions = listOf(ReaderReadingProgress(work, "chapter", imageIndex = 0)),
            readerWorkOverrides = listOf(ReaderWorkOverride(work, layout = ReaderLayout.CONTINUOUS)),
        )
        assertEquals(preferences, EviloPreferencesCodec.decode(EviloPreferencesCodec.encode(preferences)))
    }

    @Test
    fun freshMonochromeDoesNotChangeHistoricalMissingFieldOrExplicitPreset() {
        assertEquals(ThemePreset.MONOCHROME, AppearanceSettings().preset)
        assertEquals(ThemePreset.MONOCHROME, EviloPreferencesCodec.fresh().themePreset)
        assertEquals(ThemePreset.TEAL, EviloPreferencesCodec.decode(byteArrayOf()).themePreset)
        for (preset in listOf(ThemePreset.TEAL, ThemePreset.ROSE, ThemePreset.MONOCHROME)) {
            val preferences = EviloPreferences(themePreset = preset)
            assertEquals(preset, EviloPreferencesCodec.decode(EviloPreferencesCodec.encode(preferences)).themePreset)
        }
    }
}
