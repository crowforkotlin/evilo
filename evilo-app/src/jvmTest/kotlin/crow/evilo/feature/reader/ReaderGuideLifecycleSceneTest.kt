package crow.evilo.feature.reader

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalComposeUiApi::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class ReaderGuideLifecycleSceneTest {
    @Test fun guideDismissesAtThreeSecondsBeforeAnUnsuccessfulSaveAndDoesNotReopen() = runTest {
        val session = ReaderGuideSession()
        val navigation = mutableStateOf(ReaderGuideNavigation(ReaderLayout.CONTINUOUS, ReaderDirection.VERTICAL))
        val eligible = mutableStateOf(false)
        var saveAttempts = 0
        val scene = ImageComposeScene(100, 100, coroutineContext = backgroundScope.coroutineContext) {
            // Persistence deliberately stays incomplete after the dismissal callback.
            ReaderGuideLifecycle(session, navigation.value, eligible.value, needsFirstUse = true) {
                assertFalse(session.visible)
                saveAttempts++
            }
        }
        try {
            frame(scene)
            assertFalse(session.visible)
            eligible.value = true
            frame(scene)
            assertTrue(session.visible)
            advanceTimeBy(READER_GUIDE_DURATION_MILLIS - 1)
            frame(scene)
            assertTrue(session.visible)
            advanceTimeBy(1)
            frame(scene)
            assertFalse(session.visible)
            assertEquals(1, saveAttempts)
            frame(scene)
            assertFalse(session.visible)
            navigation.value = navigation.value.copy(layout = ReaderLayout.PAGED)
            frame(scene)
            assertTrue(session.visible)
            advanceTimeBy(READER_GUIDE_DURATION_MILLIS)
            frame(scene)
            assertFalse(session.visible)
        } finally { scene.close() }
    }

    @Test fun helpAndDirectionChangesRestartTheTimerAndInactivityCancelsIt() = runTest {
        val session = ReaderGuideSession()
        val navigation = mutableStateOf(ReaderGuideNavigation(ReaderLayout.PAGED, ReaderDirection.LEFT_TO_RIGHT))
        val eligible = mutableStateOf(true)
        var dismissals = 0
        val scene = ImageComposeScene(100, 100, coroutineContext = backgroundScope.coroutineContext) {
            ReaderGuideLifecycle(session, navigation.value, eligible.value, needsFirstUse = false) { dismissals++ }
        }
        try {
            frame(scene)
            assertFalse(session.visible)
            session.show()
            frame(scene)
            advanceTimeBy(2_000)
            navigation.value = navigation.value.copy(direction = ReaderDirection.RIGHT_TO_LEFT)
            frame(scene)
            advanceTimeBy(1_000)
            frame(scene)
            assertTrue(session.visible)
            assertEquals(0, dismissals)
            session.show()
            frame(scene)
            advanceTimeBy(READER_GUIDE_DURATION_MILLIS - 1)
            frame(scene)
            assertTrue(session.visible)
            advanceTimeBy(1)
            frame(scene)
            assertFalse(session.visible)
            assertEquals(1, dismissals)
            session.show()
            frame(scene)
            eligible.value = false
            frame(scene)
            advanceTimeBy(READER_GUIDE_DURATION_MILLIS)
            frame(scene)
            assertFalse(session.visible)
            assertEquals(1, dismissals)
        } finally { scene.close() }
    }

    private fun TestScope.frame(scene: ImageComposeScene) {
        repeat(3) {
            runCurrent()
            scene.render(testScheduler.currentTime * 1_000_000)
        }
        runCurrent()
    }
}
