package crow.evilo.feature.reader

import androidx.compose.animation.SharedTransitionScope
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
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

internal data class MediaCoverPreviewKey(val cover: MediaCoverKey?)
internal data class MediaCoverPreviewContext(val open: Boolean, val retained: Boolean,
    val sourceKey: String, val origin: MediaBrowserPage)
internal val LocalMediaCoverPreview = compositionLocalOf<MediaCoverPreviewContext?> { null }

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun DetailCompactToolbar(title: String, onBack: () -> Unit, onSettings: () -> Unit, enabled: Boolean) {
    androidx.compose.material3.Surface(color = MaterialTheme.colorScheme.surface,
        shadowElevation = EviloElevation.AppBar) {
        androidx.compose.material3.TopAppBar(title = {
            EviloEllipsisText(title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
        }, navigationIcon = {
            IconButton(onClick = onBack, enabled = enabled) {
                Icon(EviloIcons.Back, stringResource(Res.string.source_back))
            }
        }, actions = {
            IconButton(onClick = onSettings, enabled = enabled) {
                Icon(EviloIcons.Settings, stringResource(Res.string.detail_settings_title))
            }
        }, colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface, scrolledContainerColor = MaterialTheme.colorScheme.surface))
    }
}

/** The cover stays under the transparent status bar; only controls consume its inset. */
@Composable
internal fun DetailCoverToolbar(onBack: () -> Unit, onSettings: () -> Unit, enabled: Boolean) {
    Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(
        listOf(Color.Black.copy(alpha = 0.78f), Color.Black.copy(alpha = 0.36f), Color.Transparent)))) {
        Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(
            WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, enabled = enabled) {
                Icon(EviloIcons.Back, stringResource(Res.string.source_back), tint = Color.White)
            }
            IconButton(onClick = onSettings, enabled = enabled) {
                Icon(EviloIcons.Settings, stringResource(Res.string.detail_settings_title), tint = Color.White)
            }
        }
        Spacer(Modifier.height(EviloSpacing.Small))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DetailAuthorSourceLabels(item: MediaItem, authors: String, source: String, modifier: Modifier = Modifier) {
    FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(EviloSpacing.Small),
        verticalArrangement = Arrangement.spacedBy(EviloSpacing.Small)) {
        val authorLabel = if (authors.isNotBlank()) stringResource(Res.string.detail_cover_authors, authors) else null
        val sourceLabel = if (source.isNotBlank()) stringResource(Res.string.detail_settings_source, source) else null
        val labels = listOfNotNull(authorLabel, sourceLabel)
        labels.forEachIndexed { index, label ->
            androidx.compose.material3.Surface(shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant) {
                EviloEllipsisText(label, Modifier.padding(horizontal = EviloSpacing.Small,
                    vertical = EviloSpacing.ExtraSmall), style = MaterialTheme.typography.labelSmall,
                    maxLines = 1, identity = item.id to index)
            }
        }
    }
}

/** No export fetch occurs on entry. Every fetch and platform export requires a tap. */
@Composable
internal fun MediaCoverPreview(item: MediaItem, images: SessionImages, transitions: SharedTransitionScope,
    sourceKey: String, origin: MediaBrowserPage, visible: Boolean, enabled: Boolean,
    onDismiss: () -> Unit, onPluginDetails: (() -> Unit)?) {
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
    val shared = with(transitions) {
        Modifier.sharedElementWithCallerManagedVisibility(
            rememberSharedContentState(MediaCoverPreviewKey(mediaCoverKey(item, images, sourceKey, origin))),
            visible = visible, boundsTransform = { _, _ -> EviloMotion.spatialSpec() },
            clipInOverlayDuringTransition = OverlayClip(androidx.compose.ui.graphics.RectangleShape),
            zIndexInOverlay = 2f)
    }
    Box(Modifier.fillMaxSize().background(Color.Black).eviloTransitionInput(enabled)) {
        ReaderImageGestureSurface(item.id, enabled, Modifier.fillMaxSize(), onTap = {}, onLongPress = {}) {
            EviloAsyncImage(request, images.loader, item.title, Modifier.fillMaxSize().then(shared),
                contentScale = ContentScale.Fit, presentation = ImagePresentation.COVER,
                onRetry = { if (enabled) attempt++ }, onPluginDetails = onPluginDetails)
        }
        Row(Modifier.fillMaxWidth().align(Alignment.TopCenter).background(Brush.verticalGradient(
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
        if (status != null) Text(status, Modifier.align(Alignment.BottomCenter)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
            .padding(EviloSpacing.Large).background(Color.Black.copy(alpha = 0.6f), MaterialTheme.shapes.small)
            .padding(EviloSpacing.Small), color = Color.White, style = MaterialTheme.typography.bodySmall)
    }
}
