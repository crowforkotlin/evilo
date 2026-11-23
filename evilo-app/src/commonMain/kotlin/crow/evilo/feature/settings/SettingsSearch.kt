package crow.evilo.feature.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import crow.evilo.app.resources.*
import crow.evilo.feature.browse.PluginHomeIntent
import crow.evilo.search.SearchHistoryLimits
import crow.evilo.search.SearchHistoryScope
import crow.evilo.ui.EviloIcons
import crow.evilo.ui.EviloLayout
import crow.evilo.ui.EviloMotion
import crow.evilo.ui.EviloSearchField
import crow.evilo.ui.EviloSearchHistoryChips
import crow.evilo.ui.EviloSpacing
import crow.evilo.ui.EviloTransitionPayloadCache
import crow.evilo.ui.LocalEviloPageActive
import crow.evilo.ui.LocalEviloSearchHistory
import crow.evilo.ui.eviloTransitionInput
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun SettingsSearch(
    query: String,
    onQueryChange: (String) -> Unit,
    index: List<SettingsSearchItem>,
    dispatch: (PluginHomeIntent) -> Unit,
    categories: @Composable () -> Unit,
) {
    val histories = LocalEviloSearchHistory.current
    val entries = histories?.entries?.collectAsState()?.value.orEmpty()
    val error = histories?.error?.collectAsState()?.value
    val history = entries[SearchHistoryScope.Settings].orEmpty()
    val pageActive = LocalEviloPageActive.current
    val saved = rememberSaveableStateHolder()
    // Clearing the query must retain the outgoing result rows until their fade completes.
    val payloads = remember { EviloTransitionPayloadCache(query) { it.isNotBlank() } }
    SharedTransitionLayout {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(EviloSpacing.Small)) {
            EviloSearchField(query, { onQueryChange(it.take(SearchHistoryLimits.QUERY_LENGTH)) },
                stringResource(Res.string.settings_search_hint),
                Modifier.padding(horizontal = EviloLayout.PagePadding).padding(top = EviloSpacing.Medium),
                historyScope = SearchHistoryScope.Settings, showHistory = false)
            if (error != null) Text(error, Modifier.padding(horizontal = EviloLayout.PagePadding),
                color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            AnimatedContent(targetState = payloads.target(query), contentKey = { it.key }, modifier = Modifier.weight(1f),
                transitionSpec = { (fadeIn(EviloMotion.componentSpec()) togetherWith
                    (fadeOut(EviloMotion.componentSpec()) + androidx.compose.animation.ExitTransition.KeepUntilTransitionsFinished)).using(null) },
                label = "Settings search") { payload ->
                val visibilityScope = this
                val displayedQuery = payload.value
                val searching = displayedQuery.isNotBlank()
                val active = pageActive && searching == query.isNotBlank()
                val results = index.filter { it.matches(displayedQuery) }
                CompositionLocalProvider(LocalEviloPageActive provides active) {
                saved.SaveableStateProvider(searching) {
                Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).eviloTransitionInput(active)) {
                    if (!searching) {
                        EviloSearchHistoryChips(history,
                            onPick = { term -> if (active) { onQueryChange(term); histories?.record(SearchHistoryScope.Settings, term) } },
                            onRemove = { term -> if (active) histories?.remove(SearchHistoryScope.Settings, term) },
                            onClear = { if (active) histories?.clear(SearchHistoryScope.Settings) },
                            modifier = Modifier.padding(horizontal = EviloLayout.PagePadding),
                            termModifier = { term -> Modifier.sharedBounds(
                                rememberSharedContentState("settings-query:${term.trim().lowercase()}"), visibilityScope,
                                boundsTransform = { _, _ -> EviloMotion.spatialSpec() }) })
                        categories()
                    } else {
                        Column(Modifier.fillMaxWidth().padding(horizontal = EviloLayout.PagePadding)
                            .sharedBounds(rememberSharedContentState("settings-query:${displayedQuery.trim().lowercase()}"), visibilityScope,
                                boundsTransform = { _, _ -> EviloMotion.spatialSpec() })
                            .animateContentSize(EviloMotion.componentSpec())) {
                            Text(displayedQuery, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            Text(stringResource(Res.string.settings_search_results, results.size), style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(EviloLayout.PagePadding),
                            verticalArrangement = Arrangement.spacedBy(EviloSpacing.Small)) {
                            if (results.isEmpty()) item { Text(stringResource(Res.string.settings_search_empty)) }
                            items(results, key = { it.itemId }) { result ->
                                val section = settingsSectionTitle(result.section)
                                SettingLink(EviloIcons.Settings, result.title,
                                    listOf(section, result.description).filter { it.isNotEmpty() }.joinToString(" · "),
                                    enabled = active, modifier = settingsSearchItemModifier(result.itemId)) {
                                    histories?.record(SearchHistoryScope.Settings, displayedQuery)
                                    dispatch(PluginHomeIntent.NavigateSettingsSearch(result.section, result.itemId, displayedQuery))
                                }
                            }
                        }
                    }
                }
                }
                }
            }
        }
    }
}
