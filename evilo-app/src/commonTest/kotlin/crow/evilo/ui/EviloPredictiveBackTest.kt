package crow.evilo.ui

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

/** Platform completion/cancellation tests; rendering is covered by the JVM scene sources. */
class EviloPredictiveBackTest {
    @Test
    fun holdingFullProgressLeavesThePageUntouchedUntilRelease() = runTest {
        val state = EviloBackTransitionState("details") { it }
        val captured = state.target("details")
        val holding = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        var returns = 0
        val gesture = launch {
            state.handle(flow {
                emit(EviloBackEvent(0.4f, 80f))
                emit(EviloBackEvent(1f, 120f, fromRight = true))
                holding.complete(Unit)
                release.await()
            }, "details", { true }, { returns++ })
        }
        holding.await()
        assertEquals(0, returns)
        assertSame(captured, state.transition.currentState)
        assertSame(captured, state.transition.targetState)
        assertEquals(0f, state.transition.fraction)
        release.complete(Unit)
        gesture.join()
        assertEquals(1, returns)
        // The handler itself never mutates the transition, even on completion.
        assertSame(captured, state.transition.currentState)
        assertSame(captured, state.transition.targetState)
    }

    @Test
    fun collectorJobCancellationDoesNotChangeThePageOrDispatchBack() = runTest {
        val state = EviloBackTransitionState("details") { it }
        val captured = state.target("details")
        val holding = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        var returns = 0
        val gesture = launch {
            state.handle(flow { emit(EviloBackEvent(1f)); holding.complete(Unit); release.await() },
                "details", { true }, { returns++ })
        }
        holding.await()
        gesture.cancel()
        gesture.join()
        assertEquals(0, returns)
        assertSame(captured, state.transition.currentState)
        assertSame(captured, state.transition.targetState)
        state.handle(emptyFlow(), "details", { true }, { returns++ })
        assertEquals(1, returns)
    }

    @Test
    fun cancelledFlowDoesNotDispatchBack() = runTest {
        val state = EviloBackTransitionState("details") { it }
        var returns = 0
        assertFailsWith<CancellationException> {
            state.handle(flow { emit(EviloBackEvent(0.7f)); throw CancellationException("Gesture cancelled") },
                "details", { true }, { returns++ })
        }
        assertEquals(0, returns)
        assertEquals("details", state.transition.targetState.key)
    }

    @Test
    fun replacementDuringTheGestureCannotPopTheNewRoute() = runTest {
        val state = EviloBackTransitionState("details") { it }
        var current = true
        var returns = 0
        state.handle(flow { emit(EviloBackEvent(0.4f)); current = false }, "details", { current }, { returns++ })
        assertEquals(0, returns)
        assertEquals("details", state.transition.currentState.key)
    }

    @Test
    fun disabledStaleCallbackStillConsumesThePlatformFlow() = runTest {
        val state = EviloBackTransitionState("details") { it }
        var consumed = false
        var returns = 0
        state.handle(flow { emit(EviloBackEvent(1f)); consumed = true }, "details", { false }, { returns++ })
        assertEquals(true, consumed)
        assertEquals(0, returns)
    }

    @Test
    fun instantAndSystemCompletionDispatchTheSameActionOnce() = runTest {
        val state = EviloBackTransitionState("details") { it }
        var returns = 0
        state.handle(emptyFlow(), "details", { true }, { returns++ })
        state.handle(flow { emit(EviloBackEvent(0.3f)); emit(EviloBackEvent(1f)) }, "details", { true }, { returns++ })
        assertEquals(2, returns)
        assertEquals(0f, state.transition.fraction)
    }

    @Test
    fun concurrentCompletedWaitersForOneRouteDispatchOnlyOnce() = runTest {
        val state = EviloBackTransitionState("first") { it }
        val navigation = CompletableDeferred<Unit>()
        val waiting = CompletableDeferred<Unit>()
        var current = "first"
        var returns = 0
        val first = launch {
            state.handle(emptyFlow(), "first", { current == "first" }, { current = "second" },
                awaitNavigation = { waiting.complete(Unit); navigation.await() })
        }
        waiting.await()
        val second = launch {
            state.handle(emptyFlow(), "second", { current == "second" }, { returns++ })
        }
        val duplicate = launch {
            state.handle(emptyFlow(), "second", { current == "second" }, { returns++ })
        }
        testScheduler.runCurrent()
        assertEquals(0, returns)
        navigation.complete(Unit)
        first.join()
        second.join()
        duplicate.join()
        assertEquals(1, returns)
    }
}
