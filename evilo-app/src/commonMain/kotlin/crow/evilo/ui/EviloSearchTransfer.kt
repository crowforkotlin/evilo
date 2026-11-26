package crow.evilo.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.ResolvedTextDirection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal val LocalEviloSearchTransfer = staticCompositionLocalOf<EviloSearchTransferState?> { null }

internal class EviloSearchTransferState(private val scope: CoroutineScope) {
    internal data class Flight(
        val term: String,
        val source: Rect,
        val targetText: TextLayoutResult,
        val fontRatio: Float,
        val sourceColor: Color,
        val targetColor: Color,
        val targetCoordinates: LayoutCoordinates,
        val hostCoordinates: LayoutCoordinates,
        val progress: Animatable<Float, androidx.compose.animation.core.AnimationVector1D> = Animatable(0f),
    )

    var flight by mutableStateOf<Flight?>(null)
        private set
    var enabled = true
    var host: LayoutCoordinates? = null
    var field: LayoutCoordinates? = null
    var fieldStyle = TextStyle.Default
    var fieldColor = Color.Unspecified
    var acceptTerm: (String) -> Unit = {}
    var measurer: TextMeasurer? = null
    private var job: Job? = null

    fun positionField(coordinates: LayoutCoordinates) {
        val selected = flight
        if (selected != null && selected.targetCoordinates !== coordinates) cancel()
        field = coordinates
    }

    fun positionHost(coordinates: LayoutCoordinates) {
        val selected = flight
        if (selected != null && selected.hostCoordinates !== coordinates) cancel()
        host = coordinates
    }

    fun cancel() {
        job?.cancel()
        job = null
        flight = null
    }

    fun pick(term: String, coordinates: LayoutCoordinates?, layout: TextLayoutResult?, color: Color,
        onComplete: () -> Unit) {
        cancel()
        if (!enabled) return
        val root = host
        val target = field
        val textMeasurer = measurer
        // An unmeasured/offscreen counterpart cannot support a spatial transition.
        val motionScale = scope.coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
        if (motionScale <= 0f || term.isEmpty() || root == null || !root.isAttached ||
            target == null || !target.isAttached || coordinates == null || !coordinates.isAttached ||
            layout == null || textMeasurer == null) {
            acceptTerm(term)
            onComplete()
            return
        }
        val ratio = (fieldStyle.fontSize.value / layout.layoutInput.style.fontSize.value)
            .takeIf { it.isFinite() && it > 0f } ?: 1f
        val selected = Flight(term, root.localBoundingBoxOf(coordinates, clipBounds = false),
            textMeasurer.measure(term, style = fieldStyle, softWrap = false, maxLines = 1),
            ratio, color, fieldColor, target, root)
        flight = selected
        job = scope.launch {
            try {
                selected.progress.animateTo(1f, EviloMotion.componentSpec())
                if (enabled && flight === selected && host === root && field === target &&
                    root.isAttached && target.isAttached) {
                    flight = null
                    acceptTerm(term)
                    onComplete()
                }
            } finally {
                if (flight === selected) flight = null
            }
        }
    }
}

/** A drawing-only copy flies from history to the editor; source capsules never hide their text. */
@Composable
internal fun EviloSearchTransferHost(modifier: Modifier = Modifier, enabled: Boolean = true,
    content: @Composable () -> Unit) {
    val scope = rememberCoroutineScope()
    val state = remember(scope) { EviloSearchTransferState(scope) }
    val measurer = rememberTextMeasurer()
    val active = enabled && LocalEviloPageActive.current
    SideEffect {
        state.enabled = active
        state.measurer = measurer
        if (!active) state.cancel()
    }
    LaunchedEffect(active) { if (!active) state.cancel() }
    DisposableEffect(state) { onDispose { state.cancel() } }
    CompositionLocalProvider(LocalEviloSearchTransfer provides state) {
        Box(modifier.onGloballyPositioned { state.positionHost(it) }.drawWithContent {
            drawContent()
            val flight = state.flight ?: return@drawWithContent
            val host = state.host ?: return@drawWithContent
            val field = state.field ?: return@drawWithContent
            if (!host.isAttached || !field.isAttached || host !== flight.hostCoordinates ||
                field !== flight.targetCoordinates) return@drawWithContent
            val target = host.localBoundingBoxOf(field, clipBounds = false)
            val fraction = flight.progress.value
            val textWidth = flight.targetText.size.width.toFloat()
            val rtl = flight.targetText.getParagraphDirection(0) == ResolvedTextDirection.Rtl
            val targetLeft = when {
                rtl && textWidth <= target.width -> target.right - textWidth
                !rtl && textWidth > target.width -> target.right - textWidth
                else -> target.left
            }
            val destination = Offset(targetLeft, target.top + (target.height - flight.targetText.size.height) / 2f)
            val position = mix(flight.source.topLeft, destination, fraction)
            val clip = mix(flight.source, target, fraction)
            clipRect(clip.left, clip.top, clip.right, clip.bottom) {
                // One measured text copy follows one progress value; no stacked text crossfade.
                val textScale = 1f / flight.fontRatio + (1f - 1f / flight.fontRatio) * fraction
                scale(textScale, textScale, pivot = position) {
                    drawText(flight.targetText, color = lerp(flight.sourceColor, flight.targetColor, fraction), topLeft = position)
                }
            }
        }) { content() }
    }
}

private fun mix(start: Offset, end: Offset, fraction: Float) = start + (end - start) * fraction
private fun mix(start: Rect, end: Rect, fraction: Float) = Rect(
    mix(start.topLeft, end.topLeft, fraction), mix(start.bottomRight, end.bottomRight, fraction))
