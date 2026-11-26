package crow.evilo.ui

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class EviloFullscreenOverlayStateTest {
    @Test
    fun overlayMountsHiddenUntilTheHostStartsEntrance() {
        val state = EviloFullscreenOverlayState()
        state.show("themes") { }
        val entry = checkNotNull(state.entry)
        assertTrue(state.active)
        assertFalse(entry.visibility.currentState)
        assertFalse(entry.visibility.targetState)
        state.show("ignored") { }
        assertSame(entry, state.entry)
    }

    @Test
    fun dismissalBeforeFirstFramePreventsAnEntrance() {
        val state = EviloFullscreenOverlayState()
        state.show("themes") { }
        val entry = checkNotNull(state.entry)
        state.dismiss()
        assertTrue(entry.closing)
        assertFalse(entry.visibility.targetState)
    }
}
