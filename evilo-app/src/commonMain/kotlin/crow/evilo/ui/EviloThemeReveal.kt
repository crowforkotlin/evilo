package crow.evilo.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import crow.evilo.appearance.AppearanceSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.hypot

internal const val ThemeRevealDurationMillis = 560
private const val ThemeRevealMaxPixels = 8_000_000L

/** Presentation only: the preference store still decides whether a theme is committed. */
internal class EviloThemeRevealState {
    var running by mutableStateOf(false)
        internal set
    internal var request: ((Offset?, () -> Unit) -> Unit)? = null

    fun change(origin: Offset? = null, action: () -> Unit) {
        if (running) return
        val handler = request
        if (handler == null) action() else handler(origin, action)
    }
}

internal val LocalEviloThemeReveal = staticCompositionLocalOf { EviloThemeRevealState() }

internal fun themeRevealOrigin(origin: Offset?, size: Size): Offset {
    val candidate = origin?.takeIf { it.x.isFinite() && it.y.isFinite() }
        ?: Offset(size.width / 2f, size.height / 2f)
    return Offset(candidate.x.coerceIn(0f, size.width), candidate.y.coerceIn(0f, size.height))
}

/** The final circle covers the farthest corner, including off-center accessibility actions. */
internal fun themeRevealRadius(origin: Offset, size: Size): Float = hypot(
    maxOf(origin.x, size.width - origin.x), maxOf(origin.y, size.height - origin.y),
)

/**
 * Keep one app composition and one plugin/session owner. A single in-memory old-theme
 * frame covers the new theme outside an expanding circle; no file/export or second UI
 * tree is created. A failed/stalled preference write never leaves input masked forever.
 */
@Composable
internal fun EviloThemeRevealHost(appearance: AppearanceSettings, revision: Long, saving: Boolean,
    content: @Composable () -> Unit) {
    val layer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    val state = remember { EviloThemeRevealState() }
    val latestAppearance by rememberUpdatedState(appearance)
    val latestRevision by rememberUpdatedState(revision)
    val latestSaving by rememberUpdatedState(saving)
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    var oldFrame by remember { mutableStateOf<ImageBitmap?>(null) }
    var center by remember { mutableStateOf(Offset.Zero) }
    val progress = remember { Animatable(1f) }
    val circle = remember { Path() }
    var nextThemeDraw by remember { mutableStateOf<CompletableDeferred<Unit>?>(null) }

    SideEffect {
        state.request = { requestedOrigin, action ->
            if (!state.running) {
                val pixels = viewport.width.toLong() * viewport.height.toLong()
                val scale = scope.coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
                if (pixels !in 1..ThemeRevealMaxPixels || scale == 0f) {
                    action()
                } else {
                    state.running = true
                    scope.launch {
                        try {
                            val before = latestAppearance
                            val beforeRevision = latestRevision
                            val capturedSize = viewport
                            // A graphics frame is optional presentation, not a condition of saving.
                            val captured = try {
                                withTimeoutOrNull(500) { layer.toImageBitmap() }
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                null
                            }
                            if (captured == null || viewport != capturedSize) {
                                action()
                                return@launch
                            }
                            center = themeRevealOrigin(requestedOrigin,
                                Size(capturedSize.width.toFloat(), capturedSize.height.toFloat()))
                            progress.snapTo(0f)
                            oldFrame = captured
                            action()
                            val completed = withTimeoutOrNull(5_000) {
                                snapshotFlow { latestRevision to latestSaving }
                                    .first { (number, busy) -> number != beforeRevision && !busy }
                            }
                            if (completed != null && latestAppearance != before && viewport == capturedSize) {
                                // The root has recomposed with the committed colors, but its
                                // first draw must finish before revealing any of that content.
                                val drawn = CompletableDeferred<Unit>()
                                nextThemeDraw = drawn
                                if (withTimeoutOrNull(1_000) { drawn.await(); true } == true) {
                                    progress.animateTo(1f, tween(ThemeRevealDurationMillis, easing = EviloMotion.Easing))
                                }
                            }
                        } finally {
                            nextThemeDraw = null
                            oldFrame = null
                            state.running = false
                        }
                    }
                }
            }
        }
    }
    DisposableEffect(state) { onDispose { state.request = null } }
    CompositionLocalProvider(LocalEviloThemeReveal provides state) {
        Box(Modifier.fillMaxSize().onSizeChanged { viewport = it }
            .eviloTransitionInput(!state.running)
            .drawWithContent {
                layer.record { this@drawWithContent.drawContent() }
                drawLayer(layer)
                nextThemeDraw?.complete(Unit)
                val frame = oldFrame
                // Resizing cannot stretch an old frame over a newly laid out window.
                if (frame != null && frame.width == size.width.toInt() && frame.height == size.height.toInt()) {
                    val radius = themeRevealRadius(center, size) * progress.value
                    circle.reset()
                    circle.addOval(Rect(center.x - radius, center.y - radius,
                        center.x + radius, center.y + radius))
                    clipPath(circle, ClipOp.Difference) { drawImage(frame) }
                }
            }) { content() }
    }
}
