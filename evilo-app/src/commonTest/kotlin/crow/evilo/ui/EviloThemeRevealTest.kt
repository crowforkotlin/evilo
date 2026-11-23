package crow.evilo.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EviloThemeRevealTest {
    @Test
    fun radiusCoversEveryCornerFromAnOffCenterControl() {
        val size = Size(1080f, 2400f)
        val origin = Offset(900f, 320f)
        val radius = themeRevealRadius(origin, size)
        listOf(Offset.Zero, Offset(size.width, 0f), Offset(0f, size.height),
            Offset(size.width, size.height)).forEach { corner ->
            assertTrue((corner - origin).getDistance() <= radius + 0.01f)
        }
    }

    @Test
    fun missingInvalidOrOutsideOriginsStayInsideTheViewport() {
        val size = Size(100f, 200f)
        assertEquals(Offset(50f, 100f), themeRevealOrigin(null, size))
        assertEquals(Offset(50f, 100f), themeRevealOrigin(Offset(Float.NaN, 0f), size))
        assertEquals(Offset(0f, 200f), themeRevealOrigin(Offset(-20f, 400f), size))
    }

    @Test
    fun anUnmountedControllerAppliesWithoutRequiringGraphics() {
        var calls = 0
        val state = EviloThemeRevealState()
        state.change { calls++ }
        assertEquals(1, calls)
        state.running = true
        state.change { calls++ }
        assertEquals(1, calls)
    }
}
