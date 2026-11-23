package crow.evilo.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontSynthesis
import crow.evilo.app.AppFontLoader
import crow.evilo.app.resources.*
import crow.evilo.font.FontCatalog
import crow.evilo.font.FontSettingsIntent
import crow.evilo.font.FontSettingsStore
import crow.evilo.ui.EviloLayout
import crow.evilo.ui.EviloSpacing
import crow.evilo.ui.LocalEviloToastState
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

@Composable
internal fun FontSettingsScreen() {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(EviloLayout.PagePadding)) {
        item { FontSettingsSection() }
    }
}

/** Original MD3 cards; downloads remain app-owned when this settings page is left. */
@Composable
internal fun FontSettingsSection() {
    val store = koinInject<FontSettingsStore>()
    val loader = koinInject<AppFontLoader>()
    val state by store.state.collectAsState()
    val uri = LocalUriHandler.current
    val toasts = LocalEviloToastState.current
    val errorTitle = stringResource(Res.string.home_error)
    LaunchedEffect(store) { store.dispatch(FontSettingsIntent.Refresh) }
    Column(verticalArrangement = Arrangement.spacedBy(EviloSpacing.Medium)) {
        SettingsSearchAnchor("fonts.application") {
            Column(verticalArrangement = Arrangement.spacedBy(EviloSpacing.Small)) {
                Text(stringResource(Res.string.more_font), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(Res.string.more_font_description), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        state.storageError?.let { error ->
            Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = { store.dispatch(FontSettingsIntent.Refresh) }) { Text(stringResource(Res.string.app_retry)) }
        }
        state.catalog.forEach { font ->
            val selected = state.selectedId == font.id
            val ready = font.id in state.readyIds
            val downloading = state.downloadingId == font.id
            SettingsSearchAnchor("font.${font.id}") {
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(EviloLayout.BorderWidth,
                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)) {
                Column(Modifier.fillMaxWidth().padding(EviloSpacing.Large), verticalArrangement = Arrangement.spacedBy(EviloSpacing.Small)) {
                    Text(if (font.isSystem) stringResource(Res.string.font_system_default) else font.name,
                        style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(when (font.id) {
                        FontCatalog.SYSTEM_ID -> Res.string.font_system_description
                        "hanchan-half-round" -> Res.string.font_half_description
                        "hanchan-full-round" -> Res.string.font_full_description
                        else -> Res.string.font_wenkai_description
                    }), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (font.author.isNotEmpty()) Text(font.author, style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("永和九年，岁在癸丑。ABC 0123", style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = if (ready) loader.family(font.id) else FontFamily.Default,
                        fontWeight = FontWeight(font.weight), fontSynthesis = FontSynthesis.None))
                    if (!font.isSystem) Text(stringResource(if (ready) Res.string.appearance_font_downloaded_size else Res.string.appearance_font_download_size,
                        fontSizeLabel(font.size)), style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (downloading) {
                        LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
                        Text(stringResource(Res.string.font_progress, (state.progress * 100).toInt()),
                            style = MaterialTheme.typography.labelMedium)
                    }
                    state.errors[font.id]?.let { error -> Text(error, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error) }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(EviloSpacing.Small)) {
                        when {
                            downloading -> OutlinedButton(onClick = { store.dispatch(FontSettingsIntent.CancelDownload(font.id)) }) {
                                Text(stringResource(Res.string.home_cancel))
                            }
                            ready -> OutlinedButton(onClick = { store.dispatch(FontSettingsIntent.Apply(font.id)) },
                                enabled = state.initialized && !selected && state.applyingId == null) {
                                Text(stringResource(when {
                                    selected -> Res.string.font_applied
                                    state.applyingId == font.id -> Res.string.font_applying
                                    else -> Res.string.font_apply
                                }))
                            }
                            else -> OutlinedButton(onClick = { store.dispatch(FontSettingsIntent.Download(font.id)) },
                                enabled = state.initialized && state.downloadingId == null) {
                                Text(stringResource(Res.string.font_download))
                            }
                        }
                    }
                }
            }
            }
        }
        SettingsSearchAnchor("fonts.source") {
            Column(verticalArrangement = Arrangement.spacedBy(EviloSpacing.Small)) {
                TextButton(onClick = {
                    try { uri.openUri(FontCatalog.RELEASE_URL) }
                    catch (failure: Exception) { toasts.show((failure.message ?: failure.toString()).take(500), title = errorTitle, error = true) }
                }) { Text(stringResource(Res.string.font_source)) }
                Text(stringResource(Res.string.font_network_note), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
