package crow.evilo.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Shared registration tests, not Android IME or native callback-priority tests. */
@OptIn(ExperimentalComposeUiApi::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class EviloRootBackSceneTest {
    @Test
    fun rootRemainsRegisteredWhileKeyboardVisibilityAndHideUpdatesArePending() = runTest {
        var imeVisible by mutableStateOf(false)
        val delegate = NativeBackDelegate()
        val toasts = EviloToastState()
        val scene = ImageComposeScene(100, 100, coroutineContext = backgroundScope.coroutineContext) {
            CompositionLocalProvider(LocalEviloPlatformBackDelegate provides delegate, LocalEviloToastState provides toasts) {
                rememberEviloRootBackAction(atRoot = true, navigationKey = "browse", imeVisible = imeVisible)
            }
        }
        try {
            frame(scene)
            assertTrue(delegate.intercept)
            imeVisible = true
            frame(scene)
            assertTrue(delegate.intercept)
            assertNull(toasts.current)
            // Android dismisses the IME without calling this default-priority
            // callback. A subsequent Back may arrive before Compose sees the hide.
            delegate.onBack()
            assertNotNull(toasts.current)
            assertFalse(delegate.intercept)
            assertEquals(0, delegate.exits)
            imeVisible = false
            frame(scene)
            assertTrue(delegate.intercept)
            assertNull(toasts.current)
            delegate.onBack()
            assertNotNull(toasts.current)
            assertEquals(0, delegate.exits)
        } finally {
            scene.close()
        }
    }

    @Test
    fun nonRootStillDisablesTheNativeExitCallbackWhileKeyboardChanges() = runTest {
        var atRoot by mutableStateOf(true)
        var imeVisible by mutableStateOf(false)
        val delegate = NativeBackDelegate()
        val toasts = EviloToastState()
        val scene = ImageComposeScene(100, 100, coroutineContext = backgroundScope.coroutineContext) {
            CompositionLocalProvider(LocalEviloPlatformBackDelegate provides delegate, LocalEviloToastState provides toasts) {
                rememberEviloRootBackAction(atRoot, if (atRoot) "root" else "search", imeVisible)
            }
        }
        try {
            frame(scene)
            assertTrue(delegate.intercept)
            atRoot = false
            imeVisible = true
            frame(scene)
            assertFalse(delegate.intercept)
            imeVisible = false
            frame(scene)
            assertFalse(delegate.intercept)
            assertEquals(0, delegate.exits)
        } finally {
            scene.close()
        }
    }

    private class NativeBackDelegate : EviloPlatformBackDelegate {
        override val handlesRootBack = true
        var intercept = false
        var onBack: () -> Unit = {}
        var exits = 0
        override fun rootBack(intercept: Boolean, onBack: () -> Unit) {
            this.intercept = intercept
            this.onBack = onBack
        }
        override fun clearRootBack() { intercept = false; onBack = {} }
        override fun exit(): Boolean { exits++; return true }
    }

    private fun TestScope.frame(scene: ImageComposeScene) {
        runCurrent()
        scene.render(testScheduler.currentTime * 1_000_000L).close()
        runCurrent()
        advanceTimeBy(16)
    }
}
