package crow.evilo.feature.settings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AppearanceColorPickerTest {
    @Test
    fun primaryAndSecondaryHuesRoundTrip() {
        listOf(0xFF0000, 0xFFFF00, 0x00FF00, 0x00FFFF, 0x0000FF, 0xFF00FF).forEachIndexed { index, rgb ->
            val hsv = appearanceRgbToHsv(rgb)
            assertEquals(index * 60f, hsv.hue)
            assertEquals(1f, hsv.saturation)
            assertEquals(1f, hsv.value)
            assertEquals(rgb, hsv.rgb())
        }
    }

    @Test
    fun savedAccentColorsRoundTrip() {
        listOf(0x006A6B, 0x4B6462, 0x795A30, 0x6750A4, 0x475D92, 0x123456).forEach { rgb ->
            assertEquals(rgb, appearanceRgbToHsv(rgb).rgb())
        }
    }

    @Test
    fun neutralColorsHaveDefinedHueAndSaturation() {
        listOf(0x000000, 0x808080, 0xFFFFFF).forEach { rgb ->
            val hsv = appearanceRgbToHsv(rgb)
            assertEquals(0f, hsv.hue)
            assertEquals(0f, hsv.saturation)
            assertEquals(rgb, hsv.rgb())
        }
    }

    @Test
    fun hueEndpointsProduceTheSameRed() {
        assertEquals(0xFF0000, AppearanceHsv(0f, 1f, 1f).rgb())
        assertEquals(0xFF0000, AppearanceHsv(360f, 1f, 1f).rgb())
    }

    @Test
    fun sliderValuesProduceOpaqueRgbStorageValues() {
        listOf(0f, 60f, 180f, 359f, 360f).forEach { hue ->
            listOf(0f, 0.5f, 1f).forEach { saturation ->
                listOf(0f, 0.5f, 1f).forEach { value ->
                    assertTrue(AppearanceHsv(hue, saturation, value).rgb() in 0..0xFFFFFF)
                }
            }
        }
    }
}
