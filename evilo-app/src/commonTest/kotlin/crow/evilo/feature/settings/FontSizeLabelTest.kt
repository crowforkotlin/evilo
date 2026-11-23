package crow.evilo.feature.settings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class FontSizeLabelTest {
    @Test
    fun smallFilesUseKiBAndLargeFilesUseRoundedDecimalMb() {
        assertEquals("0 KiB", fontSizeLabel(0))
        assertEquals("1 KiB", fontSizeLabel(1))
        assertEquals("1 KiB", fontSizeLabel(1024))
        assertEquals("2 KiB", fontSizeLabel(1025))
        assertEquals("977 KiB", fontSizeLabel(999_999))
        assertEquals("1.0 MB", fontSizeLabel(1_000_000))
        assertEquals("12.3 MB", fontSizeLabel(12_345_678))
        assertEquals("12.4 MB", fontSizeLabel(12_350_000))
        assertFailsWith<IllegalArgumentException> { fontSizeLabel(-1) }
    }
}
