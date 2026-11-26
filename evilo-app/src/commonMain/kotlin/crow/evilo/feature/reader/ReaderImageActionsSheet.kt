package crow.evilo.feature.reader

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import coil3.request.ImageRequest
import crow.evilo.app.*
import crow.evilo.app.resources.*
import crow.evilo.ui.EviloSpacing
import crow.evilo.ui.EviloIcons
import crow.evilo.ui.EviloLayout
import crow.evilo.ui.EviloMotion
import crow.evilo.ui.LocalEviloDarkTheme
import crow.evilo.ui.eviloSheetProperties
import crow.evilo.ui.imageFailureLabel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** Menu entry never fetches. The first Save/Share tap prepares verified original bytes;
 * the second explicit tap invokes the platform operation with browser user activation intact.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReaderImageActionsSheet(images: SessionImages, request: ImageRequest?, pageNumber: Int,
    chapterTitle: String, onDismiss: () -> Unit, onReload: () -> Unit) {
    val service = rememberImageExportService()
    val parentScope = rememberCoroutineScope()
    val actionJob = remember(images, request) { kotlinx.coroutines.SupervisorJob(parentScope.coroutineContext[kotlinx.coroutines.Job]) }
    val scope = remember(actionJob) { kotlinx.coroutines.CoroutineScope(parentScope.coroutineContext + actionJob) }
    DisposableEffect(actionJob) { onDispose { actionJob.cancel() } }
    var prepared by remember(images, request) { mutableStateOf<OriginalImage?>(null) }
    var preparing by remember(images, request) { mutableStateOf(false) }
    var exporting by remember(images, request) { mutableStateOf(false) }
    var failure by remember(images, request) { mutableStateOf<ImageFailure?>(null) }
    var result by remember(images, request) { mutableStateOf<ImageExportResult?>(null) }
    var info by remember(images, request) { mutableStateOf(false) }
    val connected by images.connected.collectAsState()
    DisposableEffect(service) { onDispose { service.close() } }
    LaunchedEffect(connected) { if (!connected) { actionJob.cancel(); prepared = null; service.close() } }
    fun prepare() {
        if (request == null || preparing || !connected) return
        preparing = true
        failure = null
        scope.launch {
            try {
                val original = images.original(request)
                validateOriginalImage(original.bytes)
                prepared = original
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) { failure = imageFailure(error, (request.data as? EviloImageData)?.url) }
            finally { preparing = false }
        }
    }
    fun export(action: ImageExportAction) {
        val original = prepared
        if (original == null) { prepare(); return }
        if (exporting || !connected) return
        exporting = true
        scope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            try {
                request?.let(images::approveOriginal) ?: error("The original request is unavailable.")
                result = service.export(original, imageExportFilename(pageNumber, original.metadata.mimeType), action)
            }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { result = ImageExportResult.FAILED }
            finally { exporting = false }
        }
    }
    MaterialTheme(motionScheme = EviloMotion.SheetScheme) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetMaxWidth = EviloLayout.SheetMaxWidth,
        containerColor = crow.evilo.ui.EviloSheetAppearance.containerColor,
        contentColor = crow.evilo.ui.EviloSheetAppearance.contentColor,
        scrimColor = crow.evilo.ui.EviloSheetAppearance.scrimColor,
        dragHandle = { crow.evilo.ui.EviloSheetAppearance.DragHandle() },
        tonalElevation = 0.dp,
        properties = eviloSheetProperties(LocalEviloDarkTheme.current)) {
        Column(Modifier.fillMaxWidth().padding(EviloSpacing.Large), verticalArrangement = Arrangement.spacedBy(EviloSpacing.Small)) {
            Text(stringResource(Res.string.image_info_page, pageNumber), style = MaterialTheme.typography.titleLarge)
            if (preparing) { LinearProgressIndicator(Modifier.fillMaxWidth()); Text(stringResource(Res.string.image_actions_preparing)) }
            if (prepared != null) Text(stringResource(Res.string.image_actions_prepared), style = MaterialTheme.typography.bodyMedium)
            failure?.let { Text(imageFailureLabel(it), color = MaterialTheme.colorScheme.error) }
            result?.let { Text(stringResource(when (it) {
                ImageExportResult.COMPLETED -> Res.string.image_export_completed
                ImageExportResult.PRESENTED -> Res.string.image_export_presented
                ImageExportResult.CANCELLED -> Res.string.image_export_cancelled
                ImageExportResult.NEEDS_ACTIVATION -> Res.string.image_export_activation
                ImageExportResult.UNSUPPORTED -> Res.string.image_export_unsupported
                ImageExportResult.FAILED -> Res.string.image_export_failed
            }), color = if (it == ImageExportResult.FAILED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface) }
            val enabled = connected && request != null && !preparing && !exporting
            Row(horizontalArrangement = Arrangement.spacedBy(EviloSpacing.Small)) {
                if (service.capabilities.save) OutlinedButton(onClick = { export(ImageExportAction.SAVE) }, enabled = enabled) {
                    Icon(EviloIcons.Save, null)
                    Spacer(Modifier.width(EviloSpacing.Small))
                    Text(stringResource(if (prepared == null) Res.string.image_actions_prepare_save else Res.string.image_actions_save))
                }
                if (service.capabilities.share) OutlinedButton(onClick = { export(ImageExportAction.SHARE) }, enabled = enabled) {
                    Icon(EviloIcons.Share, null)
                    Spacer(Modifier.width(EviloSpacing.Small))
                    Text(stringResource(if (prepared == null) Res.string.image_actions_prepare_share else Res.string.image_actions_share))
                }
            }
            if (!service.capabilities.share) Text(stringResource(Res.string.image_actions_share_unavailable), style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(EviloSpacing.Small)) {
                TextButton(onClick = { prepared = null; onReload(); onDismiss() }, enabled = connected && !preparing && !exporting) {
                    Icon(EviloIcons.Refresh, null)
                    Spacer(Modifier.width(EviloSpacing.Small))
                    Text(stringResource(Res.string.image_actions_reload))
                }
                TextButton(onClick = { info = true }) {
                    Icon(EviloIcons.Info, null)
                    Spacer(Modifier.width(EviloSpacing.Small))
                    Text(stringResource(Res.string.image_info_title))
                }
            }
        }
    }
    }
    if (info) ReaderImageInfoDialog(images, request, pageNumber, chapterTitle, onDismiss = { info = false })
}
