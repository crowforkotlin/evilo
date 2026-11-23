package crow.evilo.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import crow.evilo.appearance.PageTransitionStyle
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.emptyFlow
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Mount the production page transition: seeking is a no-op without a composed Transition. */
@OptIn(ExperimentalComposeUiApi::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class EviloPredictiveBackSceneTest {
    @Test
    fun sharedPreviewSeeksAndCommitsTheMountedDestination() = runTest {
        val state = EviloBackTransitionState("details") { it }
        val captured = state.target("details")
        val events = Channel<EviloBackEvent>(Channel.UNLIMITED)
        var returns = 0
        var completed = false
        lateinit var scope: CoroutineScope
        val scene = ImageComposeScene(400, 800, coroutineContext = backgroundScope.coroutineContext) {
            scope = rememberCoroutineScope()
            EviloPageTransition("details", { it }, { if (it == "details") 1 else 0 }, backState = state) {
                Box(Modifier.size(100.dp))
            }
        }
        try {
            frame(scene)
            scope.launch {
                state.handle(events.receiveAsFlow(), "details", "catalog", { true }, { returns++ },
                    awaitNavigation = {
                        assertTrue(state.previewing)
                        assertTrue(state.seekSharedElements)
                        assertEquals("catalog", state.transition.currentState.value)
                        assertSame(captured, state.target("catalog"))
                    }, sharedElements = true)
                completed = true
            }
            events.trySend(EviloBackEvent(0.3f))
            framesUntil(scene) { state.transition.fraction == 0.3f }
            assertEquals("details", state.transition.currentState.value)
            assertEquals("catalog", state.transition.targetState.value)
            events.trySend(EviloBackEvent(0.7f))
            framesUntil(scene) { state.transition.fraction == 0.7f }
            events.close()
            framesUntil(scene) { completed }
            assertEquals(1, returns)
            assertFalse(state.previewing)
            assertFalse(state.seekSharedElements)
        } finally {
            scene.close()
            events.cancel()
        }
    }

    @Test
    fun cancelledSharedPreviewRestoresTheMountedCurrentPage() = runTest {
        val state = EviloBackTransitionState("details") { it }
        val events = Channel<EviloBackEvent>(Channel.UNLIMITED)
        var returns = 0
        var cancelled = false
        lateinit var scope: CoroutineScope
        val scene = ImageComposeScene(400, 800, coroutineContext = backgroundScope.coroutineContext) {
            scope = rememberCoroutineScope()
            EviloPageTransition("details", { it }, { if (it == "details") 1 else 0 }, backState = state) {
                Box(Modifier.size(100.dp))
            }
        }
        try {
            frame(scene)
            scope.launch {
                try {
                    state.handle(events.receiveAsFlow(), "details", "catalog", { true }, { returns++ },
                        sharedElements = true)
                } catch (_: CancellationException) {
                    cancelled = true
                }
            }
            events.trySend(EviloBackEvent(0.7f))
            framesUntil(scene) { state.transition.fraction == 0.7f }
            events.close(CancellationException("Gesture cancelled"))
            framesUntil(scene) { cancelled }
            assertEquals(0, returns)
            assertEquals("details", state.transition.currentState.value)
            assertEquals("details", state.transition.targetState.value)
            assertFalse(state.previewing)
            assertFalse(state.seekSharedElements)
        } finally {
            scene.close()
            events.cancel()
        }
    }

    @Test
    fun immediateBackWaitsForEnterWithoutDroppingItsOutgoingPayload() = runTest {
        var page by mutableStateOf("catalog")
        val state = EviloBackTransitionState(page) { it }
        val catalog = state.target(page)
        var returns = 0
        lateinit var scope: CoroutineScope
        val scene = ImageComposeScene(400, 800, coroutineContext = backgroundScope.coroutineContext) {
            scope = rememberCoroutineScope()
            EviloPageTransition(page, { it }, { if (it == "details") 1 else 0 }, backState = state) {
                Box(Modifier.size(100.dp))
            }
        }
        try {
            frame(scene)
            page = "details"
            framesUntil(scene) { state.ordinaryTransitionRunning }
            val entered = state.target(page)
            scope.launch {
                state.handle(emptyFlow(), "details", null, { page == "details" }, {
                    returns++
                    page = "catalog"
                })
            }
            runCurrent()
            assertEquals(0, returns)
            assertFalse(state.previewing)
            assertSame(catalog, state.transition.currentState)
            assertSame(entered, state.transition.targetState)
            // A second tap while Back is pending must not pop two pages.
            scope.launch {
                state.handle(emptyFlow(), "details", null, { page == "details" }, { returns++ })
            }
            framesUntil(scene) { returns == 1 }
            framesUntil(scene) { !state.ordinaryTransitionRunning && state.transition.currentState.key == "catalog" }
            assertEquals(1, returns)
            assertSame(catalog, state.transition.currentState)
        } finally {
            scene.close()
        }
    }

    @Test
    fun queuedBackDoesNotPopAReplacementDestination() = runTest {
        var page by mutableStateOf("catalog")
        val state = EviloBackTransitionState(page) { it }
        var returns = 0
        var finished = false
        lateinit var scope: CoroutineScope
        val scene = ImageComposeScene(400, 800, coroutineContext = backgroundScope.coroutineContext) {
            scope = rememberCoroutineScope()
            EviloPageTransition(page, { it }, { if (it == "catalog") 0 else 1 }, backState = state) {
                Box(Modifier.size(100.dp))
            }
        }
        try {
            frame(scene)
            page = "details"
            framesUntil(scene) { state.ordinaryTransitionRunning }
            scope.launch {
                state.handle(emptyFlow(), "details", null, { page == "details" }, { returns++ })
                finished = true
            }
            runCurrent()
            page = "replacement"
            framesUntil(scene) { finished && !state.ordinaryTransitionRunning }
            assertEquals(0, returns)
            assertEquals("replacement", state.transition.currentState.key)
        } finally {
            scene.close()
        }
    }

    @Test
    fun cancelledBackDuringEnterLeavesForwardTransitionMountedAndRunning() = runTest {
        var page by mutableStateOf("catalog")
        val state = EviloBackTransitionState(page) { it }
        val events = Channel<EviloBackEvent>(Channel.UNLIMITED)
        var returns = 0
        var cancelled = false
        lateinit var scope: CoroutineScope
        val scene = ImageComposeScene(400, 800, coroutineContext = backgroundScope.coroutineContext) {
            scope = rememberCoroutineScope()
            EviloPageTransition(page, { it }, { if (it == "details") 1 else 0 }, backState = state) {
                Box(Modifier.size(100.dp))
            }
        }
        try {
            frame(scene)
            page = "details"
            framesUntil(scene) { state.ordinaryTransitionRunning }
            scope.launch {
                try {
                    state.handle(events.receiveAsFlow(), "details", "catalog", { true }, { returns++ })
                } catch (_: CancellationException) {
                    cancelled = true
                }
            }
            events.trySend(EviloBackEvent(0.5f))
            frame(scene)
            assertFalse(state.previewing)
            events.close(CancellationException("Gesture cancelled"))
            framesUntil(scene) { cancelled && !state.ordinaryTransitionRunning }
            assertEquals(0, returns)
            assertEquals("details", state.transition.currentState.key)
            assertFalse(state.previewing)
        } finally {
            scene.close()
            events.cancel()
        }
    }

    @Test
    fun secondNestedSettingsBackKeepsTheOutgoingPageAnimating() = runTest {
        var page by mutableStateOf("settings")
        val depth: (String) -> Int = { when (it) { "settings" -> 1; "appearance" -> 2; else -> 3 } }
        val state = EviloBackTransitionState(page) { it }
        val positions = mutableMapOf<String, Float>()
        lateinit var back: () -> Unit
        val scene = ImageComposeScene(400, 800, coroutineContext = backgroundScope.coroutineContext) {
            back = rememberEviloBackAction(state, page, page) {
                page = if (page == "fonts") "appearance" else "settings"
            }
            EviloPageTransition(page, { it }, depth, backState = state) { route ->
                Box(Modifier.fillMaxSize().background(Color.White).onGloballyPositioned {
                    positions[route] = it.positionInRoot().x
                })
            }
        }
        try {
            frame(scene)
            page = "appearance"
            framesUntil(scene) { state.transition.currentState.key == page && !state.ordinaryTransitionRunning }
            page = "fonts"
            framesUntil(scene) { state.transition.currentState.key == page && !state.ordinaryTransitionRunning }
            back()
            framesUntil(scene) { page == "appearance" && state.ordinaryTransitionRunning }
            // The second completed return is accepted during the first return's
            // animation and runs automatically once that animation has finished.
            back()
            framesUntil(scene) { page == "settings" && state.ordinaryTransitionRunning }
            framesUntil(scene) { (positions["appearance"] ?: 0f) > 1f }
            assertEquals("appearance", state.transition.currentState.key)
            assertEquals("settings", state.transition.targetState.key)
            framesUntil(scene) { state.transition.currentState.key == "settings" && !state.ordinaryTransitionRunning }
        } finally {
            scene.close()
        }
    }

    @Test
    fun rejectedPredictiveReturnRestoresHolderBeforeTheNextBack() = runTest {
        var page by mutableStateOf("fonts")
        val state = EviloBackTransitionState(page) { it }
        val captured = state.target(page)
        var blockedFinished = false
        var returned = false
        lateinit var scope: CoroutineScope
        val scene = ImageComposeScene(400, 800, coroutineContext = backgroundScope.coroutineContext) {
            scope = rememberCoroutineScope()
            EviloPageTransition(page, { it }, { if (it == "fonts") 3 else 2 }, backState = state) {
                Box(Modifier.size(100.dp))
            }
        }
        try {
            frame(scene)
            scope.launch {
                state.handle(flow { emit(EviloBackEvent(0.5f)) }, "fonts", "appearance", { true }, {},
                    navigationChanged = { false })
                blockedFinished = true
            }
            framesUntil(scene) { blockedFinished }
            assertSame(captured, state.transition.currentState)
            assertSame(captured, state.target(page))
            assertFalse(state.previewing)
            scope.launch {
                state.handle(flow { emit(EviloBackEvent(0.5f)) }, "fonts", "appearance", { page == "fonts" },
                    { page = "appearance" }, awaitNavigation = {
                        snapshotFlow { page }.first { it == "appearance" }
                        withFrameNanos { }
                    }, navigationChanged = { page == "appearance" })
                returned = true
            }
            framesUntil(scene) { returned }
            assertEquals("appearance", state.transition.currentState.key)
            assertSame(state.transition.currentState, state.target(page))
        } finally {
            scene.close()
        }
    }

    @Test
    fun fadeStyleRemovesPageMovementWithoutChangingTweenDuration() = runTest {
        var page by mutableStateOf("appearance")
        val state = EviloBackTransitionState(page) { it }
        val positions = mutableMapOf<String, Float>()
        val scene = ImageComposeScene(400, 800, coroutineContext = backgroundScope.coroutineContext) {
            CompositionLocalProvider(LocalEviloPageTransitionStyle provides PageTransitionStyle.FADE) {
                EviloPageTransition(page, { it }, { if (it == "fonts") 3 else 2 }, backState = state) { route ->
                    Box(Modifier.fillMaxSize().onGloballyPositioned { positions[route] = it.positionInRoot().x })
                }
            }
        }
        try {
            frame(scene)
            page = "fonts"
            framesUntil(scene) { state.ordinaryTransitionRunning }
            repeat(8) { frame(scene) }
            assertTrue(state.ordinaryTransitionRunning)
            assertEquals(0f, positions["appearance"])
            assertEquals(0f, positions["fonts"])
            framesUntil(scene) { !state.ordinaryTransitionRunning && state.transition.currentState.key == "fonts" }
        } finally {
            scene.close()
        }
    }

    private fun TestScope.frame(scene: ImageComposeScene) {
        runCurrent()
        scene.render(testScheduler.currentTime * 1_000_000L).close()
        runCurrent()
        advanceTimeBy(16)
    }

    private fun TestScope.framesUntil(scene: ImageComposeScene, condition: () -> Boolean) {
        repeat(100) {
            frame(scene)
            if (condition()) return
        }
        assertTrue(condition(), "Mounted transition did not settle within 1600ms")
    }
}
