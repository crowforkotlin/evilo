package crow.evilo.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import com.mikepenz.aboutlibraries.Libs
import com.mikepenz.aboutlibraries.entity.Library
import crow.evilo.app.resources.*
import crow.evilo.feature.browse.HomePage
import crow.evilo.feature.browse.PluginHomeIntent
import crow.evilo.feature.browse.PluginHomeState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import crow.evilo.ui.EviloEmptyState
import crow.evilo.ui.EviloLoadingState
import crow.evilo.ui.EviloRetryState
import crow.evilo.ui.EviloLayout
import crow.evilo.ui.LocalEviloToastState
import crow.evilo.ui.EviloIcons
import crow.evilo.ui.EviloSettingContent
import crow.evilo.ui.EviloSpacing
import crow.evilo.ui.LocalEviloPageActive
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

private data class LibrariesLoad(val libraries: Libs? = null, val failed: Boolean = false)

/** Read only the Gradle-exported definitions packaged in the shared Compose resources. */
@Composable
internal fun AboutLibrariesScreen(state: PluginHomeState, dispatch: (PluginHomeIntent) -> Unit) {
    val active = LocalEviloPageActive.current
    val uri = LocalUriHandler.current
    val toasts = LocalEviloToastState.current
    val errorTitle = stringResource(Res.string.home_error)
    var reload by rememberSaveable { mutableStateOf(0) }
    val target = state.settingsSearchTarget?.takeIf { it.destination == HomePage.Libraries }
    val loaded by produceState(LibrariesLoad(), reload) {
        value = LibrariesLoad()
        value = try {
            withContext(Dispatchers.Default) {
                LibrariesLoad(Libs.Builder().withJson(Res.readBytes("files/aboutlibraries.json").decodeToString()).build())
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            LibrariesLoad(failed = true)
        }
    }
    fun open(url: String) {
        if (!active) return
        try { uri.openUri(url) }
        catch (_: Exception) { toasts.show(errorTitle, title = errorTitle, error = true) }
    }
    CompositionLocalProvider(LocalSettingsSearchTarget provides target, LocalSettingsSearchItem provides null) {
        Column(Modifier.fillMaxSize()) {
            SettingsSearchAnchor("about.licenses") {
                Text(stringResource(Res.string.settings_experience_open_source_summary), Modifier.padding(EviloLayout.PagePadding),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            when {
                loaded.failed -> EviloRetryState(stringResource(Res.string.settings_plan_libraries_error_title),
                    stringResource(Res.string.settings_plan_libraries_error_hint), { if (active) reload++ }, Modifier.weight(1f))
                loaded.libraries == null -> EviloLoadingState(stringResource(Res.string.settings_experience_libraries_loading), Modifier.weight(1f))
                loaded.libraries?.libraries.isNullOrEmpty() -> EviloEmptyState(EviloIcons.Book,
                    stringResource(Res.string.settings_plan_libraries_empty_title), stringResource(Res.string.settings_plan_libraries_empty_hint), Modifier.weight(1f)) { }
                else -> LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = rememberSettingsListState(emptyList()),
                    contentPadding = PaddingValues(EviloLayout.PagePadding), verticalArrangement = Arrangement.spacedBy(EviloSpacing.Medium)) {
                    items(loaded.libraries!!.libraries, key = { it.uniqueId }) { library -> OpenSourceLibrary(library, ::open) }
                }
            }
        }
    }
}

/** App-owned MD3 rows avoid depending on unverified Compose-library web variants. */
@Composable
private fun OpenSourceLibrary(library: Library, openUri: (String) -> Unit) {
    var expanded by rememberSaveable(library.uniqueId) { mutableStateOf(false) }
    Surface(onClick = { expanded = !expanded }, enabled = LocalEviloPageActive.current,
        shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column {
            EviloSettingContent(EviloIcons.Book, library.name,
                listOfNotNull(library.artifactVersion, library.licenses.joinToString { it.name }.takeIf { it.isNotBlank() })
                    .joinToString(" · ")) {
                Icon(EviloIcons.ChevronRight,
                    stringResource(if (expanded) Res.string.settings_plan_license_collapse else Res.string.settings_plan_license_expand),
                    Modifier.rotate(if (expanded) -90f else 90f))
            }
            if (expanded) Column(Modifier.padding(horizontal = EviloSpacing.Large, vertical = EviloSpacing.Medium),
                verticalArrangement = Arrangement.spacedBy(EviloSpacing.Small)) {
                if (library.licenses.isEmpty()) Text(stringResource(Res.string.settings_experience_license_missing),
                    style = MaterialTheme.typography.bodySmall)
                library.licenses.forEach { license ->
                    Text(license.name, style = MaterialTheme.typography.titleSmall)
                    SelectionContainer {
                        Text(license.licenseContent?.takeIf { it.isNotBlank() }
                            ?: stringResource(Res.string.settings_experience_license_missing),
                            style = MaterialTheme.typography.bodySmall)
                    }
                    license.url?.takeIf { it.startsWith("https://") || it.startsWith("http://") }?.let { url ->
                        TextButton(onClick = { openUri(url) }, enabled = LocalEviloPageActive.current) {
                            Text(stringResource(Res.string.settings_experience_license_link))
                        }
                    }
                }
            }
        }
    }
}
