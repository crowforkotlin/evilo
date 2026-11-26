package crow.evilo.ui

import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.backhandler.PredictiveBackHandler
import androidx.compose.ui.platform.LocalInspectionMode
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Platform events are consumed until release; progress never transforms a page. */
internal data class EviloBackEvent(val progress: Float, val touchY: Float = 0f, val fromRight: Boolean = false)

/** The home transition owns browser-to-home Back; media owns only its nested pages. */
internal class EviloBrowserBackOwner(
    val back: () -> Unit,
    val predictiveBack: suspend (Flow<EviloBackEvent>) -> Unit,
    val close: () -> Unit,
    val canHandle: (String) -> Boolean,
)
internal val LocalEviloBrowserBackOwner = compositionLocalOf<EviloBrowserBackOwner?> { null }

/** Queues completed Back actions; EviloPageTransition alone animates published routes. */
internal class EviloBackTransitionState<T>(initialState: T, private val contentKey: (T) -> Any?) {
    private val payloads = EviloTransitionPayloadCache(initialState, contentKey)
    val transition = SeekableTransitionState(payloads.target(initialState))
    fun target(value: T): EviloTransitionPayload<T> = payloads.target(value)

    private var mounted = false
    private var handling by mutableStateOf(false)
    private var handlingKey: Any? = null
    private val waitingKeys = mutableSetOf<Any?>()
    var ordinaryTransitionRunning by mutableStateOf(false)
        private set

    fun mounted(running: Boolean) {
        mounted = true
        ordinaryTransitionRunning = running
    }

    fun unmounted() {
        mounted = false
        ordinaryTransitionRunning = false
    }

    private suspend fun awaitIdle(key: Any?, isCurrent: () -> Boolean) {
        // Never snap away an unfinished enter or return. Inspect keys without
        // refreshing its payload from the gesture's potentially stale snapshot.
        snapshotFlow {
            !isCurrent() || !mounted || (!ordinaryTransitionRunning &&
                transition.currentState.key == key && transition.targetState.key == key)
        }.first { it }
    }

    suspend fun handle(progress: Flow<EviloBackEvent>, current: T, isCurrent: () -> Boolean,
        onBack: () -> Unit, awaitNavigation: suspend () -> Unit = {}) {
        if (!isCurrent()) { progress.collect { }; return }
        val key = contentKey(current)
        var consumed = false
        if (handling) {
            if (handlingKey == key || !waitingKeys.add(key)) { progress.collect { }; return }
            try {
                progress.collect { }
                consumed = true
                // One completed waiter per route, even when several collectors
                // wake after the previous return publishes its destination.
                while (handling && isCurrent()) snapshotFlow { !handling || !isCurrent() }.first { it }
                currentCoroutineContext().ensureActive()
                if (!isCurrent()) return
            } finally {
                waitingKeys.remove(key)
            }
        }
        handling = true
        handlingKey = key
        try {
            // A hold at progress 1 is still only a gesture. Cancellation exits
            // here without navigation, preview, rollback, or animation replay.
            if (!consumed) progress.collect { }
            currentCoroutineContext().ensureActive()
            awaitIdle(key, isCurrent)
            currentCoroutineContext().ensureActive()
            if (isCurrent()) {
                onBack()
                awaitNavigation()
            }
        } finally {
            handling = false
            handlingKey = null
        }
    }
}

@Composable
internal fun <T> rememberEviloBackTransition(initialState: T, contentKey: (T) -> Any?): EviloBackTransitionState<T> =
    remember { EviloBackTransitionState(initialState, contentKey) }

/** App-bar and Escape use the same completed-return action as system Back. */
@Composable
internal fun <T> rememberEviloBackAction(state: EviloBackTransitionState<T>, current: T,
    navigationKey: Any?, enabled: Boolean = true, canHandle: () -> Boolean = { true },
    onBack: () -> Unit): () -> Unit {
    val scope = rememberCoroutineScope()
    val latestCurrent by rememberUpdatedState(current)
    val latestEnabled by rememberUpdatedState(enabled)
    val latestKey by rememberUpdatedState(navigationKey)
    val latestOnBack by rememberUpdatedState(onBack)
    val latestCanHandle by rememberUpdatedState(canHandle)
    return remember(state, scope) {
        {
            val startedKey = latestKey
            val startedCurrent = latestCurrent
            scope.launch {
                state.handle(emptyFlow(), startedCurrent,
                    isCurrent = { latestEnabled && latestCanHandle() && latestKey == startedKey },
                    onBack = { latestOnBack() }, awaitNavigation = {
                        withTimeoutOrNull(1_000) {
                            snapshotFlow { latestKey }.first { it != startedKey }
                            withFrameNanos { }
                        }
                    })
            }
            Unit
        }
    }
}

/**
 * The platform flow signals release/cancel only; all motion is ordinary route motion.
 * Enablement follows route/overlay ownership, not IME visibility. Android dismisses
 * the IME before invoking application Back; its pending inset update must not leave
 * an owned page without a callback or discard the next completed return.
 */
@Composable
internal fun <T> rememberEviloPredictiveBackAction(enabled: Boolean, state: EviloBackTransitionState<T>, current: T,
    navigationKey: Any?, onBack: () -> Unit, canHandle: () -> Boolean = { true }): suspend (Flow<EviloBackEvent>) -> Unit {
    val latestCurrent by rememberUpdatedState(current)
    val latestEnabled by rememberUpdatedState(enabled)
    val latestKey by rememberUpdatedState(navigationKey)
    val latestOnBack by rememberUpdatedState(onBack)
    val latestCanHandle by rememberUpdatedState(canHandle)
    return remember(state) {
        { progress ->
            val startedKey = latestKey
            state.handle(progress, latestCurrent,
                isCurrent = { latestEnabled && latestCanHandle() && latestKey == startedKey },
                onBack = { latestOnBack() }, awaitNavigation = {
                    // Serialize duplicate returns until composition sees navigation.
                    // Rejected Back leaves its untouched page usable after this bound.
                    withTimeoutOrNull(1_000) {
                        snapshotFlow { latestKey }.first { it != startedKey }
                        withFrameNanos { }
                    }
                })
        }
    }
}

@Suppress("DEPRECATION")
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun <T> EviloPredictiveBackHandler(enabled: Boolean, state: EviloBackTransitionState<T>, current: T,
    navigationKey: Any?, onBack: () -> Unit, canHandle: () -> Boolean = { true }) {
    val handler = rememberEviloPredictiveBackAction(enabled, state, current, navigationKey, onBack, canHandle)
    if (!LocalInspectionMode.current) PredictiveBackHandler(enabled = enabled, onBack = remember(handler) {
        { progress -> handler(progress.map { EviloBackEvent(it.progress, it.touchY, it.swipeEdge == 1) }) }
    })
}
