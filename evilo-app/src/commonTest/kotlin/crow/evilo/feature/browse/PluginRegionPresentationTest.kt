package crow.evilo.feature.browse

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PluginRegionPresentationTest {
    @Test
    fun sourceInitialHandlesChineseBlankAndSupplementaryCharacters() {
        assertEquals("A", sourceInitial(" apricot"))
        assertEquals("漫", sourceInitial("漫画源"))
        assertEquals("?", sourceInitial(" "))
        assertEquals("🌸", sourceInitial("🌸 comics"))
    }

    @Test
    fun onlyOverseasPluginsInChineseShowTheRegionBadge() {
        assertTrue(showOverseasBadge(true, "zh"))
        assertTrue(showOverseasBadge(true, "zh-CN"))
        assertTrue(showOverseasBadge(true, "zh_TW"))
        assertFalse(showOverseasBadge(false, "zh"))
        assertFalse(showOverseasBadge(true, "en"))
        assertFalse(showOverseasBadge(true, "ja"))
    }
}
