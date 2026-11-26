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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import kotlinx.coroutines.CancellationException
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import crow.evilo.appearance.AppearanceSettings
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

private class ThemeFrameRequest(val completion: CompletableDeferred<IntSize> = CompletableDeferred())
private class ThemeDrawRequest(
    val appearance: AppearanceSettings,
    val revision: Long,
    val completion: CompletableDeferred<Unit> = CompletableDeferred(),
)

/**
 * One app/session tree, two bounded display-list layers. Request an actual old-theme
 * draw before capture, then record the committed theme into the other layer. An
 * immutable in-memory frame preserves nested child drawings; the retained display
 * list is an optional fallback if readback is unavailable. Failed writes release
 * both without changing the theme; reduced motion applies directly.
 */
@Composable
internal fun EviloThemeRevealHost(appearance: AppearanceSettings, revision: Long, saving: Boolean,
    content: @Composable () -> Unit) {
    val firstLayer = rememberGraphicsLayer()
    val secondLayer = rememberGraphicsLayer()
    var useFirstLayer by remember { mutableStateOf(true) }
    val liveLayer = if (useFirstLayer) firstLayer else secondLayer
    val scope = rememberCoroutineScope()
    val state = remember { EviloThemeRevealState() }
    val latestAppearance by rememberUpdatedState(appearance)
    val latestRevision by rememberUpdatedState(revision)
    val latestSaving by rememberUpdatedState(saving)
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    var frozenLayer by remember { mutableStateOf<GraphicsLayer?>(null) }
    var frozenFrame by remember { mutableStateOf<ImageBitmap?>(null) }
    var frozenSize by remember { mutableStateOf(IntSize.Zero) }
    var frameRequest by remember { mutableStateOf<ThemeFrameRequest?>(null) }
    var drawRequest by remember { mutableStateOf<ThemeDrawRequest?>(null) }
    var center by remember { mutableStateOf(Offset.Zero) }
    val progress = remember { Animatable(1f) }
    val circle = remember { Path() }

    SideEffect {
        state.request = { requestedOrigin, action ->
            if (!state.running) {
                val pixels = viewport.width.toLong() * viewport.height.toLong()
                val scale = scope.coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
                if (pixels !in 1..ThemeRevealMaxPixels || scale == 0f) action()
                else {
                    state.running = true
                    scope.launch {
                        try {
                            val before = latestAppearance
                            val beforeRevision = latestRevision
                            // Request one actual old-theme draw before reusing its display list.
                            val frame = ThemeFrameRequest()
                            frameRequest = frame
                            val drawnSize = withTimeoutOrNull(1_000) { frame.completion.await() }
                            frameRequest = null
                            if (drawnSize == null || drawnSize != viewport) {
                                action()
                                return@launch
                            }
                            // Read back only after the requested frame has been recorded.
                            // A failed readback must not abort the preference action or mask.
                            frozenFrame = try {
                                withTimeoutOrNull(2_000) { liveLayer.toImageBitmap() }
                            } catch (cancelled: CancellationException) { throw cancelled }
                            catch (_: Exception) { null }
                            if (drawnSize != viewport) {
                                action()
                                return@launch
                            }
                            center = themeRevealOrigin(requestedOrigin,
                                Size(drawnSize.width.toFloat(), drawnSize.height.toFloat()))
                            progress.snapTo(0f)
                            frozenSize = drawnSize
                            frozenLayer = liveLayer
                            // From now until finally, never record over the old-theme layer.
                            useFirstLayer = !useFirstLayer
                            action()
                            val completed = withTimeoutOrNull(5_000) {
                                snapshotFlow { latestRevision to latestSaving }
                                    .first { (number, busy) -> number != beforeRevision && !busy }
                            }
                            if (completed != null && latestAppearance != before && viewport == drawnSize) {
                                val nextDraw = ThemeDrawRequest(latestAppearance, latestRevision)
                                drawRequest = nextDraw
                                if (withTimeoutOrNull(1_000) { nextDraw.completion.await(); true } == true) {
                                    progress.animateTo(1f, tween(ThemeRevealDurationMillis, easing = EviloMotion.Easing))
                                }
                            }
                        } finally {
                            frameRequest = null
                            drawRequest = null
                            frozenLayer = null
                            frozenFrame = null
                            frozenSize = IntSize.Zero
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
                liveLayer.record { this@drawWithContent.drawContent() }
                drawLayer(liveLayer)
                frameRequest?.completion?.complete(IntSize(size.width.toInt(), size.height.toInt()))
                drawRequest?.let { request ->
                    if (appearance == request.appearance && revision == request.revision && !saving)
                        request.completion.complete(Unit)
                }
                // Resizing must not stretch a retained old drawing over a new viewport.
                val oldLayer = frozenLayer
                if (oldLayer != null && frozenSize.width == size.width.toInt() && frozenSize.height == size.height.toInt()) {
                    val radius = themeRevealRadius(center, size) * progress.value
                    circle.reset()
                    circle.addOval(Rect(center.x - radius, center.y - radius,
                        center.x + radius, center.y + radius))
                    clipPath(circle, ClipOp.Difference) {
                        val frame = frozenFrame
                        if (frame != null) drawImage(frame) else drawLayer(oldLayer)
                    }
                }
            }) { content() }
    }
}
