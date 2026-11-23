package crow.evilo.feature.browse

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.AbstractLongTimeSource
import kotlin.time.DurationUnit

@OptIn(ExperimentalComposeUiApi::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class, kotlin.time.ExperimentalTime::class)
class SourceCheckPresentationSceneTest {
    @Test
    fun aFastRequestRemainsVisibleForSixHundredMilliseconds() = runTest {
        val running = mutableStateOf(true)
        var visible = false
        val clock = object : AbstractLongTimeSource(DurationUnit.MILLISECONDS) {
            override fun read(): Long = testScheduler.currentTime
        }
        val scene = ImageComposeScene(100, 100, coroutineContext = backgroundScope.coroutineContext) {
            visible = rememberMinimumSourceCheck(running.value, "source", clock)
        }
        try {
            frame(scene)
            advanceTimeBy(20)
            running.value = false
            frame(scene)
            advanceTimeBy(579)
            frame(scene)
            assertTrue(visible)
            advanceTimeBy(1)
            frame(scene)
            assertFalse(visible)
        } finally { scene.close() }
    }

    @Test
    fun aClickedCheckIsVisibleEvenIfBusyWasNeverObservedAndDoesNotLeakToAnotherSource() = runTest {
        val request = mutableStateOf(0)
        val owner = mutableStateOf("first")
        var visible = false
        val clock = object : AbstractLongTimeSource(DurationUnit.MILLISECONDS) {
            override fun read(): Long = testScheduler.currentTime
        }
        val scene = ImageComposeScene(100, 100, coroutineContext = backgroundScope.coroutineContext) {
            visible = rememberMinimumSourceCheck(false, owner.value, clock, request.value)
        }
        try {
            frame(scene)
            assertFalse(visible)
            request.value++
            frame(scene)
            assertTrue(visible)
            advanceTimeBy(599)
            frame(scene)
            assertTrue(visible)
            owner.value = "second"
            frame(scene)
            assertFalse(visible)
            advanceTimeBy(2)
            frame(scene)
            assertFalse(visible)
        } finally { scene.close() }
    }

    private fun TestScope.frame(scene: ImageComposeScene) {
        runCurrent()
        scene.render(testScheduler.currentTime * 1_000_000L).close()
        runCurrent()
    }
}
