package crow.evilo.feature.reader

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.ExperimentalTransitionApi
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.createChildTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.zIndex
import crow.evilo.app.*
import crow.evilo.app.resources.*
import crow.evilo.model.MediaItem
import crow.evilo.ui.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancelChildren
import org.jetbrains.compose.resources.stringResource

internal fun mediaCoverPreviewRetained(current: Boolean, target: Boolean, running: Boolean): Boolean =
    current || target || running

internal data class MediaCoverPreviewKey(val cover: MediaCoverKey, val headerMode: DetailHeaderMode)
internal data class MediaCoverPreviewTarget(val item: MediaItem, val cover: MediaCoverKey,
    val headerMode: DetailHeaderMode, val decodedImage: coil3.Image?)
internal data class MediaCoverPreviewContext(val visibility: AnimatedVisibilityScope, val retained: Boolean)
internal val LocalMediaCoverPreview = compositionLocalOf<MediaCoverPreviewContext?> { null }

/** Keep the detail endpoint composed while giving it the inverse of preview visibility. */
@OptIn(ExperimentalTransitionApi::class)
@Composable
internal fun Transition<Boolean>.detailCoverVisibility(): AnimatedVisibilityScope {
    val detail = createChildTransition(label = "detail-cover-preview") {
        if (it) EnterExitState.PostExit else EnterExitState.Visible
    }
    return remember(detail) { object : AnimatedVisibilityScope { override val transition = detail } }
}

/** Crop and Fit are different presentations, so both draw at the interpolated bounds. */
@Composable
internal fun mediaCoverPreviewBounds(transitions: SharedTransitionScope, key: MediaCoverPreviewKey,
    visibility: AnimatedVisibilityScope, shape: Shape, preview: Boolean): Modifier = with(transitions) {
    Modifier.sharedBounds(rememberSharedContentState(key), visibility,
        enter = fadeIn(EviloMotion.spatialSpec()), exit = fadeOut(EviloMotion.spatialSpec()),
        boundsTransform = { _, _ -> EviloMotion.spatialSpec() },
        resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
        clipInOverlayDuringTransition = OverlayClip(shape), zIndexInOverlay = if (preview) 3f else 2f)
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun DetailCompactToolbar(title: String, onBack: () -> Unit, onSettings: () -> Unit, enabled: Boolean,
    modifier: Modifier = Modifier, surfaceModifier: Modifier = Modifier,
    backModifier: Modifier = Modifier, settingsModifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth()) {
        androidx.compose.material3.Surface(Modifier.matchParentSize().then(surfaceModifier),
            color = crow.evilo.ui.eviloAppBarColor(MaterialTheme.colorScheme), shadowElevation = EviloElevation.AppBar) {}
        androidx.compose.material3.TopAppBar(title = {
            EviloEllipsisText(title, surfaceModifier, style = MaterialTheme.typography.titleMedium, maxLines = 1)
        }, navigationIcon = {
            IconButton(onClick = onBack, enabled = enabled, modifier = backModifier) {
                Icon(EviloIcons.Back, stringResource(Res.string.source_back))
            }
        }, actions = {
            IconButton(onClick = onSettings, enabled = enabled, modifier = settingsModifier) {
                Icon(EviloIcons.Settings, stringResource(Res.string.detail_settings_title))
            }
        }, colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent, scrolledContainerColor = Color.Transparent))
    }
}

/** The cover stays under the transparent status bar; only controls consume its inset. */
@Composable
internal fun DetailCoverToolbar(onBack: () -> Unit, onSettings: () -> Unit, enabled: Boolean,
    modifier: Modifier = Modifier, scrimModifier: Modifier = Modifier,
    backModifier: Modifier = Modifier, settingsModifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth()) {
        Box(Modifier.matchParentSize().then(scrimModifier).background(Brush.verticalGradient(
            listOf(Color.Black.copy(alpha = 0.78f), Color.Black.copy(alpha = 0.36f), Color.Transparent))))
        Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(
            WindowInsetsSides.Top + WindowInsetsSides.Horizontal)).padding(bottom = EviloSpacing.Small),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, enabled = enabled, modifier = backModifier) {
                Icon(EviloIcons.Back, stringResource(Res.string.source_back), tint = Color.White)
            }
            IconButton(onClick = onSettings, enabled = enabled, modifier = settingsModifier) {
                Icon(EviloIcons.Settings, stringResource(Res.string.detail_settings_title), tint = Color.White)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DetailAuthorSourceLabels(item: MediaItem, authors: String, source: String, modifier: Modifier = Modifier,
    authorModifier: Modifier = Modifier, sourceModifier: Modifier = Modifier) {
    FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(EviloSpacing.Small),
        verticalArrangement = Arrangement.spacedBy(EviloSpacing.Small)) {
        if (authors.isNotBlank()) DetailHeaderLabel(stringResource(Res.string.detail_cover_authors, authors),
            item.id to DetailHeaderPart.AUTHORS, authorModifier)
        if (source.isNotBlank()) DetailHeaderLabel(stringResource(Res.string.detail_settings_source, source),
            item.id to DetailHeaderPart.SOURCE, sourceModifier)
    }
}

@Composable
private fun DetailHeaderLabel(label: String, identity: Any, modifier: Modifier) {
    androidx.compose.material3.Surface(modifier, shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant) {
        EviloEllipsisText(label, Modifier.padding(horizontal = EviloSpacing.Small,
            vertical = EviloSpacing.ExtraSmall), style = MaterialTheme.typography.labelSmall,
            maxLines = 1, identity = identity)
    }
}

/** No export fetch occurs on entry. Every fetch and platform export requires a tap. */
@Composable
internal fun MediaCoverPreview(target: MediaCoverPreviewTarget, images: SessionImages, transitions: SharedTransitionScope,
    visibility: AnimatedVisibilityScope, visible: Boolean, enabled: Boolean,
    onDismiss: () -> Unit, onPluginDetails: (() -> Unit)?) {
    val item = target.item
    var attempt by remember(item.id, images) { mutableStateOf(0) }
    val request = remember(item.coverUrl, images, attempt) { images.request(item.coverUrl, emptyMap(), attempt) }
    val exporter = rememberImageExportService()
    val parent = rememberCoroutineScope()
    val job = remember(images, item.id) { SupervisorJob(parent.coroutineContext[Job]) }
    val scope = remember(job) { kotlinx.coroutines.CoroutineScope(parent.coroutineContext + job) }
    var prepared by remember(request) { mutableStateOf<OriginalImage?>(null) }
    var pending by remember(request) { mutableStateOf(false) }
    var result by remember(request) { mutableStateOf<ImageExportResult?>(null) }
    val connected by images.connected.collectAsState()
    DisposableEffect(exporter, job) { onDispose { job.cancel(); exporter.close() } }
    LaunchedEffect(visible, connected) {
        if (!visible || !connected) { job.cancelChildren(); prepared = null }
        if (!connected) onDismiss()
    }
    fun export(action: ImageExportAction) {
        if (!enabled || !connected || pending || request == null) return
        pending = true
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                val original = prepared
                if (original == null) {
                    val verified = images.original(request)
                    validateOriginalImage(verified.bytes)
                    prepared = verified
                } else {
                    images.approveOriginal(request)
                    // Never put provider titles, private URLs or headers in an exported name.
                    val filename = imageExportFilename(1, original.metadata.mimeType).replace("evilo-page-1", "evilo-cover")
                    result = exporter.export(original, filename, action)
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { result = ImageExportResult.FAILED }
            finally { pending = false }
        }
    }
    val shared = mediaCoverPreviewBounds(transitions, MediaCoverPreviewKey(target.cover, target.headerMode),
        visibility, RectangleShape, preview = true)
    val progress by visibility.transition.animateFloat(transitionSpec = { EviloMotion.spatialSpec() },
        label = "preview chrome and zoom") { if (it == EnterExitState.Visible) 1f else 0f }
    val chrome = with(transitions) { Modifier.renderInSharedTransitionScopeOverlay(zIndexInOverlay = 4f) }
        .graphicsLayer { alpha = progress }
    Box(Modifier.fillMaxSize().eviloTransitionInput(enabled)) {
        Box(Modifier.matchParentSize().graphicsLayer { alpha = progress }.background(Color.Black))
        val gesturesEnabled = enabled && visibility.transition.currentState == EnterExitState.Visible
        ReaderImageGestures(target.cover, gesturesEnabled, Modifier.fillMaxSize()) { zoom ->
            Box(Modifier.fillMaxSize().then(shared).graphicsLayer { clip = true }) {
                EviloAsyncImage(request, images.loader, item.title, Modifier.fillMaxSize().graphicsLayer {
                    val current = zoom.value
                    val scale = 1f + (current.scale - 1f) * progress
                    scaleX = scale; scaleY = scale
                    translationX = current.offset.x * progress
                    translationY = current.offset.y * progress
                }, contentScale = ContentScale.Fit, presentation = ImagePresentation.COVER,
                    onRetry = { if (enabled) attempt++ }, onPluginDetails = onPluginDetails,
                    fallbackImage = target.decodedImage, containerColor = Color.Transparent)
            }
        }
        Row(Modifier.fillMaxWidth().align(Alignment.TopCenter).zIndex(1f).then(chrome).background(Brush.verticalGradient(
            listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)))
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
            verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onDismiss, enabled = enabled) {
                Icon(EviloIcons.Back, stringResource(Res.string.source_back), tint = Color.White)
            }
            Spacer(Modifier.weight(1f))
            if (exporter.capabilities.save) IconButton(onClick = { export(ImageExportAction.SAVE) }, enabled = enabled && !pending) {
                Icon(EviloIcons.Save, stringResource(if (prepared == null) Res.string.image_actions_prepare_save else Res.string.image_actions_save), tint = Color.White)
            }
            if (exporter.capabilities.share) IconButton(onClick = { export(ImageExportAction.SHARE) }, enabled = enabled && !pending) {
                Icon(EviloIcons.Share, stringResource(if (prepared == null) Res.string.image_actions_prepare_share else Res.string.image_actions_share), tint = Color.White)
            }
        }
        val status = when {
            pending -> stringResource(Res.string.image_actions_preparing)
            result != null -> stringResource(when (result!!) {
                ImageExportResult.COMPLETED -> Res.string.image_export_completed
                ImageExportResult.PRESENTED -> Res.string.image_export_presented
                ImageExportResult.CANCELLED -> Res.string.image_export_cancelled
                ImageExportResult.NEEDS_ACTIVATION -> Res.string.image_export_activation
                ImageExportResult.UNSUPPORTED -> Res.string.image_export_unsupported
                ImageExportResult.FAILED -> Res.string.image_export_failed
            })
            prepared != null -> stringResource(Res.string.image_actions_prepared) + "\n" +
                stringResource(Res.string.image_info_privacy)
            else -> null
        }
        if (status != null) Text(status, Modifier.align(Alignment.BottomCenter).zIndex(1f).then(chrome)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
            .padding(EviloSpacing.Large).background(Color.Black.copy(alpha = 0.6f), MaterialTheme.shapes.small)
            .padding(EviloSpacing.Small), color = Color.White, style = MaterialTheme.typography.bodySmall)
    }
}
