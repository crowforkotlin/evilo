package crow.evilo.ui

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import coil3.compose.CrossfadePainter
import coil3.decode.DataSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.TestTimeSource
import kotlin.time.Duration.Companion.milliseconds

class EviloImageRevealTest {
    @Test
    fun coilPainterActuallyRevealsDecodedImageAndKeepsEndIntrinsicSize() {
        val clock = TestTimeSource()
        val end = object : Painter() {
            override val intrinsicSize = Size(8f, 12f)
            override fun DrawScope.onDraw() { drawRect(Color.White) }
        }
        val reveal = imageRevealPainter(end, DataSource.NETWORK, ImagePresentation.COVER,
            pageFade = false, durationScale = 1f, contentScale = ContentScale.Fit, timeSource = clock)
        assertTrue(reveal is CrossfadePainter)
        assertEquals(end.intrinsicSize, reveal.intrinsicSize)
        assertEquals(0f, alpha(reveal))
        clock += 110.milliseconds
        assertTrue(alpha(reveal) in 0.45f..0.55f)
        clock += 110.milliseconds
        assertEquals(1f, alpha(reveal))
    }

    @Test
    fun memoryHitsReducedMotionIconsAndDisabledReaderFadeStayOpaque() {
        val end = object : Painter() {
            override val intrinsicSize = Size(8f, 12f)
            override fun DrawScope.onDraw() { drawRect(Color.White) }
        }
        fun painter(source: DataSource, presentation: ImagePresentation, fade: Boolean = true, scale: Float = 1f) =
            imageRevealPainter(end, source, presentation, fade, scale, ContentScale.Fit)
        assertSame(end, painter(DataSource.MEMORY_CACHE, ImagePresentation.COVER))
        assertSame(end, painter(DataSource.NETWORK, ImagePresentation.COVER, scale = 0f))
        assertSame(end, painter(DataSource.NETWORK, ImagePresentation.ICON))
        assertSame(end, painter(DataSource.NETWORK, ImagePresentation.PAGE, fade = false))
        assertTrue(painter(DataSource.NETWORK, ImagePresentation.PAGE) is CrossfadePainter)
    }

    private fun alpha(painter: Painter): Float {
        val bitmap = ImageBitmap(8, 12)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bitmap), Size(8f, 12f)) {
            with(painter) { draw(Size(8f, 12f)) }
        }
        return bitmap.toPixelMap()[4, 6].alpha
    }
}
