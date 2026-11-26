package crow.evilo.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.platform.LocalInspectionMode
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Retention coverage for pointer-release exit motion; not native pointer/callback verification. */
@OptIn(ExperimentalComposeUiApi::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class EviloTooltipSceneTest {
    @Test
    fun releasingHeldTooltipKeepsPopupComposedUntilItsExitFinishes() = runTest {
        var visible by mutableStateOf(false)
        var mounted = false
        val scene = ImageComposeScene(400, 300, coroutineContext = backgroundScope.coroutineContext) {
            CompositionLocalProvider(LocalInspectionMode provides true) {
                MaterialTheme {
                    EviloFullTextTooltip("A complete title", onDismiss = { visible = false },
                        visible = visible, held = true, timeoutMillis = null,
                        modifier = Modifier.composed {
                            DisposableEffect(Unit) { mounted = true; onDispose { mounted = false } }
                            this
                        })
                }
            }
        }
        try {
            frame(scene)
            assertFalse(mounted)
            visible = true
            frame(scene)
            assertTrue(mounted)
            advanceTimeBy(300)
            frame(scene)
            visible = false
            frame(scene)
            assertTrue(mounted, "Release must start the exit, not remove its popup immediately.")
            advanceTimeBy(300)
            frame(scene)
            frame(scene)
            assertFalse(mounted)
        } finally { scene.close() }
    }

    private fun TestScope.frame(scene: ImageComposeScene) {
        runCurrent()
        scene.render(testScheduler.currentTime * 1_000_000L).close()
        runCurrent()
        advanceTimeBy(16)
    }
}
