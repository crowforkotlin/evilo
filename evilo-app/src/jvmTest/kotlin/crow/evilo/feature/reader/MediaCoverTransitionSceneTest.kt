package crow.evilo.feature.reader

import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp
import crow.evilo.ui.EviloPageTransition
import crow.evilo.ui.EviloMotion
import crow.evilo.ui.LocalEviloAnimatedVisibilityScope
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Exercise the production modifier without network requests or decoded artwork. */
@OptIn(ExperimentalComposeUiApi::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class MediaCoverTransitionSceneTest {
    @Test
    fun catalogToDetailsAndBackKeepSharedBoundsActive() = runTest {
        var page by mutableStateOf(MediaBrowserPage.CATALOG)
        val cover = MediaCoverKey(Any(), "work", "https://images.invalid/cover", "source")
        var sharedRunning = false
        val scene = ImageComposeScene(400, 800, coroutineContext = backgroundScope.coroutineContext) {
            SharedTransitionLayout(Modifier.fillMaxSize()) {
                val sharedScope = this
                sharedRunning = isTransitionActive
                EviloPageTransition(page, { it }, { it.navigationDepth() }) { displayed ->
                    CompositionLocalProvider(LocalMediaCoverTransitionContext provides MediaCoverTransitionContext(
                        LocalEviloAnimatedVisibilityScope.current, "source", MediaBrowserPage.CATALOG)) {
                        Box(Modifier.size(if (displayed == MediaBrowserPage.CATALOG) 100.dp else 320.dp)
                            .then(mediaCoverSharedModifier(cover, sharedScope, true, RectangleShape, false))
                            .background(Color.Gray))
                    }
                }
            }
        }
        try {
            repeat(5) { frame(scene) }
            assertFalse(sharedRunning)
            page = MediaBrowserPage.DETAILS
            awaitShared(scene) { sharedRunning }
            repeat(40) { frame(scene) }
            assertFalse(sharedRunning)
            page = MediaBrowserPage.CATALOG
            awaitShared(scene) { sharedRunning }
            repeat(40) { frame(scene) }
            assertFalse(sharedRunning)
        } finally { scene.close() }
    }

    @Test
    fun heroToCompactAndBackRetainStableHeaderRegistrations() = runTest {
        var mode by mutableStateOf(DetailHeaderMode.FULL_WIDTH)
        val cover = MediaCoverKey(Any(), "work", "https://images.invalid/cover", "source")
        var sharedRunning = false
        val scene = ImageComposeScene(400, 800, coroutineContext = backgroundScope.coroutineContext) {
            SharedTransitionLayout(Modifier.fillMaxSize()) {
                val sharedScope = this
                sharedRunning = isTransitionActive
                val transition = updateTransition(mode, label = "test-header")
                val retained = transition.currentState != transition.targetState || transition.isRunning
                transition.AnimatedContent(transitionSpec = {
                    fadeIn(EviloMotion.spatialSpec()) togetherWith
                        (fadeOut(EviloMotion.spatialSpec()) + ExitTransition.KeepUntilTransitionsFinished)
                }) { displayed ->
                    CompositionLocalProvider(LocalMediaCoverHeader provides MediaCoverHeaderContext(
                        displayed, retained, this)) {
                        Box(Modifier.size(if (displayed == DetailHeaderMode.FULL_WIDTH) 320.dp else 104.dp)
                            .then(mediaCoverSharedModifier(cover, sharedScope, true, RectangleShape, false))
                            .background(Color.Gray))
                    }
                }
            }
        }
        try {
            repeat(5) { frame(scene) }
            mode = DetailHeaderMode.COMPACT
            awaitShared(scene) { sharedRunning }
            repeat(40) { frame(scene) }
            assertFalse(sharedRunning)
            mode = DetailHeaderMode.FULL_WIDTH
            awaitShared(scene) { sharedRunning }
            repeat(40) { frame(scene) }
            assertFalse(sharedRunning)
        } finally { scene.close() }
    }

    @Test
    fun previewEnlargementAndDismissalKeepBothCoverEndpoints() = runTest {
        var open by mutableStateOf(false)
        val cover = MediaCoverKey(Any(), "work", "https://images.invalid/cover", "source")
        var sharedRunning = false
        val scene = ImageComposeScene(400, 800, coroutineContext = backgroundScope.coroutineContext) {
            SharedTransitionLayout(Modifier.fillMaxSize()) {
                val sharedScope = this
                sharedRunning = isTransitionActive
                val transition = updateTransition(open, label = "test-preview")
                val retained = mediaCoverPreviewRetained(transition.currentState, transition.targetState, transition.isRunning)
                val detailVisibility = transition.detailCoverVisibility()
                val header = updateTransition(DetailHeaderMode.FULL_WIDTH, label = "test-preview-header")
                header.AnimatedContent { mode ->
                    CompositionLocalProvider(
                        LocalMediaCoverPreview provides MediaCoverPreviewContext(detailVisibility, retained),
                        LocalMediaCoverHeader provides MediaCoverHeaderContext(mode, false, this),
                    ) {
                        Box(Modifier.size(400.dp, 300.dp)
                            .then(mediaCoverSharedModifier(cover, sharedScope, true, RectangleShape, true))
                            .background(Color.Gray))
                    }
                }
                transition.AnimatedVisibility(visible = { it }, enter = EnterTransition.None, exit = ExitTransition.None) {
                    val alpha by this.transition.animateFloat(transitionSpec = { EviloMotion.spatialSpec() },
                        label = "test-preview-chrome") { if (it == androidx.compose.animation.EnterExitState.Visible) 1f else 0f }
                    val shared = mediaCoverPreviewBounds(sharedScope, MediaCoverPreviewKey(cover, DetailHeaderMode.FULL_WIDTH),
                        this, RectangleShape, preview = true)
                    Box(Modifier.size(400.dp, 800.dp).then(shared).background(Color.Gray.copy(alpha = alpha)))
                }
            }
        }
        try {
            repeat(5) { frame(scene) }
            open = true
            awaitShared(scene) { sharedRunning }
            repeat(40) { frame(scene) }
            assertFalse(sharedRunning)
            open = false
            awaitShared(scene) { sharedRunning }
            repeat(40) { frame(scene) }
            assertFalse(sharedRunning)
        } finally { scene.close() }
    }

    private fun TestScope.frame(scene: ImageComposeScene) {
        runCurrent()
        scene.render(testScheduler.currentTime * 1_000_000L).close()
        runCurrent()
        advanceTimeBy(16)
    }

    private fun TestScope.awaitShared(scene: ImageComposeScene, running: () -> Boolean) {
        repeat(20) {
            frame(scene)
            if (running()) return
        }
        assertTrue(running(), "The matching cover endpoints did not start a bounds transition")
    }
}
