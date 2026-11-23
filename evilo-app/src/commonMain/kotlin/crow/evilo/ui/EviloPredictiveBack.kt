package crow.evilo.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.backhandler.PredictiveBackHandler
import androidx.compose.ui.platform.LocalInspectionMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.sign
import crow.evilo.appearance.PageTransitionStyle

/** Platform-neutral event fields; Android's compatibility event typealias is internal. */
internal data class EviloBackEvent(val progress: Float, val touchY: Float = 0f, val fromRight: Boolean = false)

internal data class EviloBackGeometry(val scale: Float, val x: Float, val y: Float, val radius: Float, val alpha: Float)

/** Gesture-following page motion in physical pixels; commit continues toward the swipe edge. */
internal object EviloPredictiveMotion {
    const val CommitMillis = EviloMotion.ReplacementDurationMillis
    const val CancelMillis = EviloMotion.ReplacementDurationMillis
    private val easeOut = CubicBezierEasing(0f, 0f, 0.58f, 1f)

    fun geometry(progress: Float, dragY: Float, fromRight: Boolean, width: Float, height: Float,
        density: Float, commit: Float = 0f, style: PageTransitionStyle = PageTransitionStyle.SLIDE_FADE): EviloBackGeometry {
        val p = progress.coerceIn(0f, 1f)
        val c = commit.coerceIn(0f, 1f)
        if (style == PageTransitionStyle.FADE) return EviloBackGeometry(1f, 0f, 0f, 0f, 1f - c)
        val xShift = (width * 0.06f).coerceIn(0f, 28f * density)
        val yMax = (height * 0.025f).coerceIn(0f, 20f * density)
        val y = if (height > 0f) easeOut.transform((abs(dragY) / height).coerceIn(0f, 1f)) * sign(dragY) * yMax else 0f
        val direction = if (fromRight) -1f else 1f
        val dragX = xShift * p
        val commitX = (if (style == PageTransitionStyle.SLIDE) width else width * 0.14f).coerceAtLeast(dragX)
        return EviloBackGeometry(
            scale = 1f - 0.06f * p,
            x = direction * (dragX + (commitX - dragX) * c),
            y = y * p * (1f - c),
            radius = 24f * density * p,
            alpha = if (style == PageTransitionStyle.SLIDE) 1f else 1f - c,
        )
    }
}

/** The store is changed only after completion; both pages stay composed during a gesture. */
internal class EviloBackTransitionState<T>(initialState: T, private val contentKey: (T) -> Any?) {
    private val payloads = EviloTransitionPayloadCache(initialState, contentKey)
    val transition = SeekableTransitionState(payloads.target(initialState))

    // Recomposition during a gesture must not overwrite either captured page.
    fun target(value: T): EviloTransitionPayload<T> =
        if (previewing) checkNotNull(capturedTarget) else payloads.target(value)
    var previewing by mutableStateOf(false)
        private set
    var outgoing: T? by mutableStateOf(null)
        private set
    private var capturedTarget: EviloTransitionPayload<T>? = null
    private var mounted = false
    private var handling by mutableStateOf(false)
    private var handlingKey: Any? = null
    var ordinaryTransitionRunning by mutableStateOf(false)
        private set

    fun mounted(running: Boolean) {
        mounted = true
        ordinaryTransitionRunning = running
    }

    private fun entering(target: EviloTransitionPayload<T>): Boolean = mounted &&
        (ordinaryTransitionRunning || transition.currentState !== target || transition.targetState !== target)

    private suspend fun awaitIdle(target: EviloTransitionPayload<T>, isCurrent: () -> Boolean) {
        // The page transition continues running; Back never snaps away its outgoing
        // payload or destroys the partially entered destination. No user retry is needed.
        snapshotFlow { !isCurrent() || !entering(target) }.first { it }
    }
    var seekSharedElements by mutableStateOf(false)
        private set
    var event by mutableStateOf(EviloBackEvent(0f))
        private set
    var startY by mutableStateOf(0f)
        private set
    var commitFraction by mutableStateOf(0f)
        private set

    suspend fun handle(progress: Flow<EviloBackEvent>, current: T, previous: T?, isCurrent: () -> Boolean, onBack: () -> Unit,
        awaitNavigation: suspend () -> Unit = {}, sharedElements: Boolean = false,
        navigationChanged: () -> Boolean = { true }) {
        if (!isCurrent()) { progress.collect { }; return }
        if (handling) {
            if (handlingKey == contentKey(current)) { progress.collect { }; return }
            // A new route can publish while the prior committed preview waits for
            // a frame. Accept its Back, but never run two seek owners together.
            progress.collect { }
            snapshotFlow { !handling || !isCurrent() }.first { it }
            if (isCurrent()) handle(emptyFlow(), current, previous, isCurrent, onBack, awaitNavigation,
                sharedElements, navigationChanged)
            return
        }
        handling = true
        handlingKey = contentKey(current)
        val currentTarget = target(current)
        val previousTarget = previous?.let(payloads::backTarget)
        // Starting predictive seeking by snapTo during an enter removes its mounted
        // outgoing page. Accept this Back now, drain/cancel its gesture normally, and
        // run the ordinary return automatically after the current enter settles.
        val deferred = entering(currentTarget)
        var started = false
        var committing = false
        try {
            progress.collect { next ->
                if (!deferred && previousTarget != null) {
                    if (!started) {
                        started = true
                        startY = next.touchY
                        outgoing = current
                        capturedTarget = currentTarget
                        seekSharedElements = sharedElements
                        previewing = true
                        transition.snapTo(currentTarget)
                        // Mount the real destination without playing the ordinary slide/fade.
                        transition.seekTo(0f, previousTarget)
                    }
                    event = next.copy(progress = next.progress.coerceIn(0f, 1f))
                    if (seekSharedElements) transition.seekTo(event.progress, previousTarget)
                }
            }
            if (deferred) awaitIdle(currentTarget, isCurrent)
            if (isCurrent()) {
                if (started) {
                    if (seekSharedElements && previousTarget != null) {
                        transition.animateTo(previousTarget,
                            tween(EviloPredictiveMotion.CommitMillis, easing = EviloMotion.SettleEasing))
                        commitFraction = 1f
                    } else {
                        Animatable(0f).animateTo(1f, tween(EviloPredictiveMotion.CommitMillis, easing = EviloMotion.SettleEasing)) {
                            commitFraction = value
                        }
                    }
                }
                if (isCurrent()) {
                    if (started && previousTarget != null) {
                        transition.snapTo(previousTarget)
                        payloads.adopt(previousTarget)
                        committing = true
                    }
                    onBack()
                    awaitNavigation()
                    if (committing && !navigationChanged()) {
                        // A rejected/blocked Back must restore cache and seek state
                        // together. Otherwise target(current) reintroduces the old
                        // page after the preview and the next Back starts mismatched.
                        payloads.adopt(currentTarget)
                        transition.snapTo(currentTarget)
                    }
                } else if (started) {
                    transition.snapTo(currentTarget)
                }
            }
        } catch (cancelled: CancellationException) {
            if (started && !committing && currentCoroutineContext().isActive && isCurrent()) {
                if (seekSharedElements) {
                    transition.animateTo(currentTarget,
                        tween(EviloPredictiveMotion.CancelMillis, easing = EviloMotion.SettleEasing))
                } else {
                    val cancelledEvent = event
                    Animatable(1f).animateTo(0f, tween(EviloPredictiveMotion.CancelMillis, easing = EviloMotion.SettleEasing)) {
                        event = cancelledEvent.copy(progress = cancelledEvent.progress * value,
                            touchY = startY + (cancelledEvent.touchY - startY) * value)
                    }
                }
                transition.snapTo(currentTarget)
            }
            throw cancelled
        } finally {
            handling = false
            handlingKey = null
            previewing = false
            outgoing = null
            capturedTarget = null
            seekSharedElements = false
            commitFraction = 0f
            event = EviloBackEvent(0f)
        }
    }
}

@Composable
internal fun <T> rememberEviloBackTransition(initialState: T, contentKey: (T) -> Any?): EviloBackTransitionState<T> =
    remember { EviloBackTransitionState(initialState, contentKey) }

/**
 * Use for app-bar and Escape Back so a quick return cannot discard an enter.
 * Predictive handlers must receive the raw onBack action, not this queued wrapper.
 */
@Composable
internal fun <T> rememberEviloBackAction(state: EviloBackTransitionState<T>, current: T,
    navigationKey: Any?, enabled: Boolean = true, onBack: () -> Unit): () -> Unit {
    val scope = rememberCoroutineScope()
    val latestCurrent by rememberUpdatedState(current)
    val latestKey by rememberUpdatedState(navigationKey)
    val latestEnabled by rememberUpdatedState(enabled)
    val latestOnBack by rememberUpdatedState(onBack)
    return remember(state, scope) {
        {
            val startedKey = latestKey
            scope.launch {
                state.handle(emptyFlow(), latestCurrent, null,
                    isCurrent = { latestEnabled && latestKey == startedKey }, onBack = { latestOnBack() },
                    awaitNavigation = {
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

@Suppress("DEPRECATION")
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun <T> EviloPredictiveBackHandler(enabled: Boolean, state: EviloBackTransitionState<T>, current: T,
    previous: T?, navigationKey: Any?, onBack: () -> Unit, sharedElements: Boolean = false) {
    val latestCurrent by rememberUpdatedState(current)
    val latestPrevious by rememberUpdatedState(previous)
    val latestEnabled by rememberUpdatedState(enabled)
    val latestKey by rememberUpdatedState(navigationKey)
    val latestOnBack by rememberUpdatedState(onBack)
    val latestSharedElements by rememberUpdatedState(sharedElements)
    val handler: suspend (Flow<EviloBackEvent>) -> Unit = remember(state) {
        { progress ->
            val startedKey = latestKey
            state.handle(progress, latestCurrent, latestPrevious,
                isCurrent = { latestEnabled && latestKey == startedKey }, onBack = { latestOnBack() },
                awaitNavigation = {
                    // Keep the preview mounted until collection observes the real destination.
                    // A blocked Back must not leave input disabled indefinitely.
                    withTimeoutOrNull(1_000) {
                        snapshotFlow { latestKey }.first { it != startedKey }
                        withFrameNanos { }
                    }
                }, sharedElements = latestSharedElements, navigationChanged = { latestKey != startedKey })
        }
    }
    if (!LocalInspectionMode.current) PredictiveBackHandler(enabled = enabled, onBack = remember(handler) {
        { progress -> handler(progress.map { EviloBackEvent(it.progress, it.touchY, it.swipeEdge == 1) }) }
    })
}
