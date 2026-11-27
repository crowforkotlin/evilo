package crow.evilo.feature.browse

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import crow.evilo.ui.eviloImeVisible
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import crow.evilo.app.EviloImages
import crow.evilo.app.resources.*
import crow.evilo.feature.reader.MediaBrowserRoute
import crow.evilo.feature.reader.ImageFailure
import crow.evilo.feature.settings.AppAboutScreen
import crow.evilo.feature.settings.AppSafetyScreen
import crow.evilo.feature.settings.SettingsScreen
import crow.evilo.feature.settings.SettingsSearchScreen
import crow.evilo.feature.settings.AboutLibrariesScreen
import crow.evilo.feature.settings.settingsSectionTitle
import crow.evilo.plugin.api.HostDescriptor
import crow.evilo.ui.EviloAsyncImage
import crow.evilo.ui.EviloBarTransition
import crow.evilo.ui.EviloContentTransition
import crow.evilo.ui.EviloElevation
import crow.evilo.ui.EviloEmptyState
import crow.evilo.ui.EviloIcons
import crow.evilo.ui.EviloLayout
import crow.evilo.ui.EviloMotion
import crow.evilo.ui.EviloPageTransition
import crow.evilo.ui.EviloPredictiveBackHandler
import crow.evilo.ui.rememberEviloBackTransition
import crow.evilo.ui.EviloSearchField
import crow.evilo.ui.EviloSpacing
import crow.evilo.ui.EviloToastHost
import crow.evilo.ui.EviloToastState
import crow.evilo.ui.ImagePresentation
import crow.evilo.ui.LocalEviloToastState
import crow.evilo.ui.eviloTransitionInput
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

@Composable
internal fun PluginHome() {
    val store = koinInject<PluginHomeStore>()
    val state by store.state.collectAsState()
    val toasts = remember { EviloToastState() }
    CompositionLocalProvider(LocalEviloToastState provides toasts) {
        PluginHomeScreen(state, koinInject(), koinInject(), store::dispatch)
    }
}

@Suppress("DEPRECATION")
@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class, ExperimentalLayoutApi::class, ExperimentalSharedTransitionApi::class)
@Composable
private fun PluginHomeScreen(state: PluginHomeState, images: EviloImages, host: HostDescriptor, dispatch: (PluginHomeIntent) -> Unit) {
    val page = state.page
    val active = state.connection.active?.takeIf { page is HomePage.PluginBrowser && it.installationKey == page.key }
    val themeRevealing = crow.evilo.ui.LocalEviloThemeReveal.current.running
    val fullscreenOverlay = crow.evilo.ui.LocalEviloFullscreenOverlay.current
    val backEnabled = page != null || state.overlay != null
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val imeVisible = eviloImeVisible()
    val savedPages = rememberSaveableStateHolder()
    val backTransition = rememberEviloBackTransition(state, ::homeTransitionKey)
    val navigationKey = state.pages to state.overlay
    val releaseSearchFocus: () -> Unit = {
        focusManager.clearFocus(force = true)
        keyboard?.hide()
    }
    val performBack: () -> Unit = {
        if (!themeRevealing && !fullscreenOverlay.active) {
            releaseSearchFocus()
            dispatch(PluginHomeIntent.Back)
        }
    }
    val back = crow.evilo.ui.rememberEviloBackAction(backTransition, state, navigationKey,
        backEnabled && !themeRevealing && !fullscreenOverlay.active, onBack = performBack)
    val closeBrowser = crow.evilo.ui.rememberEviloBackAction(backTransition, state, navigationKey,
        page is HomePage.PluginBrowser && !themeRevealing && !fullscreenOverlay.active) {
        releaseSearchFocus()
        dispatch(PluginHomeIntent.ClosePlugin)
    }
    val browserPredictiveBack = crow.evilo.ui.rememberEviloPredictiveBackAction(
        page is HomePage.PluginBrowser && state.overlay == null && !themeRevealing && !fullscreenOverlay.active,
        backTransition, state, navigationKey, onBack = performBack)
    val latestHomeState by rememberUpdatedState(state)
    val browserBackOwner = remember(back, browserPredictiveBack, closeBrowser) {
        crow.evilo.ui.EviloBrowserBackOwner(back, browserPredictiveBack, closeBrowser,
            canHandle = { installationKey ->
                (latestHomeState.page as? HomePage.PluginBrowser)?.key == installationKey
            })
    }
    val rootBack = crow.evilo.ui.rememberEviloRootBackAction(page == null && state.overlay == null,
        listOf(state.destination, state.displayedKind, state.pages, state.overlay), imeVisible,
        enabled = !themeRevealing && !fullscreenOverlay.active)
    val pageDispatch: (PluginHomeIntent) -> Unit = { intent ->
        if (intent == PluginHomeIntent.Back) back() else dispatch(intent)
    }
    val toasts = LocalEviloToastState.current
    val latestState by rememberUpdatedState(state)
    var homeToastId by remember { mutableStateOf<Long?>(null) }
    val error = state.actionError ?: state.connection.error?.takeIf { active == null && page !is HomePage.PluginBrowser }
    val errorTitle = stringResource(Res.string.home_error)
    val installedMessage = stringResource(Res.string.plugin_installed_notice)
    val browseAction = stringResource(Res.string.plugin_browse)
    val searchLabels = browseSearchLabels()
    LaunchedEffect(homePageKey(state)) {
        if (page !is HomePage.PluginBrowser && page != HomePage.SettingsSearch && !themeRevealing && !fullscreenOverlay.active) {
            focusManager.clearFocus(force = true)
            keyboard?.hide()
            focus.requestFocus()
        }
    }
    LaunchedEffect(searchLabels) { dispatch(PluginHomeIntent.SetSearchLabels(searchLabels)) }
    LaunchedEffect(error, state.actionError, state.connection.error, state.notice) {
        homeToastId?.let { toasts.dismiss(it, notify = false) }
        val notice = state.notice
        homeToastId = when {
            error != null -> toasts.show(error, title = errorTitle, error = true, onDismiss = {
                dispatch(PluginHomeIntent.DismissTransientError(expectedActionError = state.actionError,
                    expectedConnectionError = state.connection.error?.takeIf { state.actionError == null }))
            })
            notice != null -> toasts.show(installedMessage, actionLabel = browseAction,
                onAction = { dispatch(PluginHomeIntent.OpenPlugin(notice.installationKey)) },
                onDismiss = { if (latestState.notice == notice) dispatch(PluginHomeIntent.DismissNotice) })
            else -> null
        }
    }
    // A browser mounts the appropriate child callback for catalog or nested Back.
    // The parent must not remain a fallback that can close a nested media route.
    // Android's IME consumes the first system Back. Keep the page callback enabled
    // beneath it so a second Back cannot fall through during IME inset updates.
    EviloPredictiveBackHandler(backEnabled && page !is HomePage.PluginBrowser && !themeRevealing && !fullscreenOverlay.active, backTransition, state,
        navigationKey = navigationKey, onBack = performBack)
    // One shared layout spans both mounted settings pages, not one layout per endpoint.
    SharedTransitionLayout {
    CompositionLocalProvider(crow.evilo.feature.settings.LocalSettingsSharedTransitionScope provides this) {
    // One stable focus target avoids requesting focus through both animated page copies.
    EviloPageTransition(state, contentKey = ::homeTransitionKey, depth = { it.pages.size },
        modifier = Modifier.onPreviewKeyEvent {
            if ((!imeVisible || page == HomePage.SettingsSearch) && active == null && it.key == Key.Escape && it.type == KeyEventType.KeyUp) {
                if (fullscreenOverlay.active) fullscreenOverlay.dismiss()
                else if (backEnabled) back() else rootBack()
                true
            } else false
        }.focusRequester(focus).focusable(), label = "home-page", backState = backTransition) { displayed ->
    val state = displayed
    val page = displayed.page
    val active = displayed.connection.active?.takeIf { page is HomePage.PluginBrowser && it.installationKey == page.key }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val expanded = maxWidth >= EviloLayout.RailBreakpoint
        Row(Modifier.fillMaxSize().imePadding()) {
            AnimatedVisibility(expanded && page !is HomePage.PluginBrowser,
                modifier = Modifier.eviloTransitionInput(expanded && page !is HomePage.PluginBrowser),
                enter = fadeIn(EviloMotion.componentSpec()) + expandHorizontally(EviloMotion.spatialSpec(), expandFrom = Alignment.Start),
                exit = fadeOut(EviloMotion.exitSpec()) + shrinkHorizontally(EviloMotion.spatialSpec(), shrinkTowards = Alignment.Start)) {
                ExpandedHomeNavigation(state.destination, state.displayedKind,
                    { dispatch(PluginHomeIntent.Navigate(it)) }, { dispatch(PluginHomeIntent.ShowContentKinds) })
            }
            Scaffold(Modifier.weight(1f).fillMaxHeight(), containerColor = Color.Transparent,
                contentWindowInsets = if (page is HomePage.PluginBrowser) WindowInsets(0, 0, 0, 0)
                    else NavigationBarDefaults.windowInsets.only(
                        if (page is HomePage.PluginDetail) androidx.compose.foundation.layout.WindowInsetsSides.Horizontal
                        else androidx.compose.foundation.layout.WindowInsetsSides.Horizontal +
                            androidx.compose.foundation.layout.WindowInsetsSides.Bottom),
                topBar = {
                    if (page !is HomePage.PluginBrowser) {
                        // Paint first, then inset the controls. Transparent Android bars now
                        // reveal this same surface, not an unrelated padded parent background.
                        Surface(color = crow.evilo.ui.eviloAppBarColor(MaterialTheme.colorScheme),
                            shadowElevation = EviloElevation.AppBar) {
                            Box(Modifier.fillMaxWidth().windowInsetsPadding(TopAppBarDefaults.windowInsets)) {
                                HomeAppBar(state, pageDispatch)
                            }
                        }
                    }
                    // The browser/reader owns its status-bar area; do not consume it here.
                },
                bottomBar = {
                    // Browser pages paint and consume their own bottom inset, including reader chrome.
                    if (page !is HomePage.PluginBrowser && page !is HomePage.PluginDetail) Box(Modifier.fillMaxWidth()) {
                        // Reserve hidden-bar insets without consuming the NavigationBar's painted padding.
                        Spacer(Modifier.fillMaxWidth().windowInsetsPadding(NavigationBarDefaults.windowInsets))
                        EviloBarTransition(!expanded && page == null && !imeVisible, alignment = Alignment.Bottom) {
                            CompactHomeNavigation(state.destination, state.displayedKind,
                                { dispatch(PluginHomeIntent.Navigate(it)) }, { dispatch(PluginHomeIntent.ShowContentKinds) })
                        }
                    }
                },
            ) { padding ->
                Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding), contentAlignment = Alignment.TopCenter) {
                        val displayedPage = displayed.page
                        val contentWidth = when (displayedPage) {
                            null, is HomePage.SourceCatalog, is HomePage.PluginBrowser, HomePage.InstalledPlugins -> EviloLayout.ContentMaxWidth
                            is HomePage.Settings -> if (displayedPage.section == SettingsSection.ROOT) EviloLayout.ContentMaxWidth else EviloLayout.ReaderMaxWidth
                            else -> EviloLayout.ReaderMaxWidth
                        }
                        // Browser chrome and system-inset backgrounds span the window; its content owns width limits.
                        Box((if (displayedPage is HomePage.PluginBrowser || displayedPage is HomePage.PluginDetail) Modifier else Modifier.widthIn(max = contentWidth)).fillMaxSize()) {
                            savedPages.SaveableStateProvider(homeTransitionKey(displayed)) {
                                when (displayedPage) {
                                    null -> EviloContentTransition(displayed, Modifier.fillMaxSize(),
                                        contentKey = { it.destination }, label = "home-destination",
                                        direction = { from, to -> to.destination.ordinal.compareTo(from.destination.ordinal) }) { root ->
                                        savedPages.SaveableStateProvider("root:${root.destination}") {
                                            when (root.destination) {
                                                HomeDestination.BROWSE -> EviloContentTransition(root.displayedKind, label = "browse-kind") {
                                                    kind -> savedPages.SaveableStateProvider("browse:$kind") {
                                                        val projection = root.browseByKind[kind] ?: root.browse
                                                        PluginBrowseScreen(root.copy(browse = projection), images, dispatch,
                                                            enabled = kind == root.displayedKind, displayedKind = kind)
                                                    }
                                                }
                                                HomeDestination.MORE -> PluginMoreScreen(root, dispatch)
                                            }
                                        }
                                    }
                                    HomePage.Sources -> PluginSourcesScreen(displayed, dispatch)
                                    HomePage.AddSource -> AddPluginSourceScreen(displayed, dispatch)
                                    is HomePage.SourceCatalog -> SourceCatalogScreen(displayed, displayedPage.id, images, dispatch)
                                    is HomePage.SourceSettings -> PluginSourceSettingsScreen(displayed, displayedPage.id, dispatch)
                                    is HomePage.PluginDetail -> displayed.entries[displayedPage.key]?.let { PluginDetailScreen(displayed, it, images, dispatch) }
                                    is HomePage.ChooseSource -> ChoosePluginSourceScreen(displayed, displayedPage.pluginId, images, dispatch)
                                    HomePage.InstalledPlugins -> InstalledPluginsScreen(displayed, images, dispatch)
                                    is HomePage.Settings -> SettingsScreen(displayed, displayedPage.section, host, pageDispatch)
                                    HomePage.Safety -> AppSafetyScreen()
                                    HomePage.About -> AppAboutScreen(host, pageDispatch)
                                    HomePage.SettingsSearch -> SettingsSearchScreen(displayed, host, pageDispatch)
                                    HomePage.Libraries -> AboutLibrariesScreen(displayed, pageDispatch)
                                    is HomePage.PluginBrowser -> {
                                        val installation = displayed.catalog.installed.firstOrNull { it.key == displayedPage.key }
                                        val entry = displayed.entries[displayedPage.key]
                                        CompositionLocalProvider(crow.evilo.ui.LocalEviloBrowserBackOwner provides browserBackOwner) {
                                        MediaBrowserRoute(active?.session, displayed.catalog.selectedKind,
                                            onClose = closeBrowser,
                                            onReopen = { dispatch(PluginHomeIntent.OpenPlugin(displayedPage.key, rememberSource = false)) },
                                            onPluginDetails = { dispatch(PluginHomeIntent.ManagePlugin(displayedPage.key)) },
                                            pluginName = installation?.plugin?.name ?: entry?.plugin?.name.orEmpty(),
                                            pluginVersion = installation?.release?.version ?: entry?.installation?.release?.version.orEmpty(),
                                            connecting = displayed.connection.busy || (active == null && displayed.connection.error == null),
                                            connectionError = displayed.connection.error,
                                            loadTimings = displayed.connection.loadTimings, installationKey = displayedPage.key)
                                        }
                                    }
                                }
                            }
                        }
                    Box(Modifier.fillMaxSize()) { EviloToastHost(toasts, expanded) }
                }
            }
        }
    }
    }
    }
    }
    when (val overlay = state.overlay) {
        HomeOverlay.ContentKinds -> ContentTypeSheet(state.catalog, state.kindCounts, enabled = state.canMutate,
            onDismiss = { dispatch(PluginHomeIntent.DismissOverlay) }, onSelect = { dispatch(PluginHomeIntent.SelectKind(it)) })
        HomeOverlay.BrowseSources -> BrowseSourcesDialog(state, dispatch)
        is HomeOverlay.RemoveSource -> SourceRemovalDialog(sourceName(state, overlay.id),
            state.catalog.installed.count { it.sourceId == overlay.id }, !state.canMutate,
            onDismiss = { dispatch(PluginHomeIntent.DismissOverlay) }, onConfirm = { dispatch(PluginHomeIntent.ConfirmSourceRemoval(overlay.id)) })
        is HomeOverlay.ReleaseReview -> state.entries[overlay.key]?.let { entry ->
            val choice = entry.releases.firstOrNull { it.release == overlay.release }
            PluginReleaseReviewDialog(entry, overlay.release, !state.canMutate,
                blocked = if (choice == null) stringResource(Res.string.plugin_release_changed) else pluginBlockLabel(choice.block) ?: choice.blocked,
                openAfterInstall = overlay.openAfterInstall,
                sharedPluginData = choice?.sharedPluginData == true,
                onDismiss = { dispatch(PluginHomeIntent.DismissOverlay) },
                onApprove = { publisherApproved -> dispatch(PluginHomeIntent.ApproveInstall(overlay, publisherApproved)) })
        }
        is HomeOverlay.Uninstall -> state.entries[overlay.key]?.let { entry ->
            PluginUninstallDialog(entry.plugin.name, sourceName(state, entry.sourceId),
                (state.catalog.installed.count { it.plugin.id == entry.plugin.id } - 1).coerceAtLeast(0), !state.canMutate,
                onDismiss = { dispatch(PluginHomeIntent.DismissOverlay) }, onConfirm = { dispatch(PluginHomeIntent.ConfirmUninstall(entry.key)) })
        }
        null -> Unit
    }
}

/** Route identity excludes queries, connection status and other presentation updates. */
internal fun homeTransitionKey(state: PluginHomeState): String = when (val page = state.page) {
    null -> "home-root"
    HomePage.Sources -> "sources"
    HomePage.AddSource -> "add-source"
    is HomePage.SourceCatalog -> "source-catalog:${page.id}"
    is HomePage.SourceSettings -> "source-settings:${page.id}"
    is HomePage.PluginDetail -> "plugin-detail:${page.key}"
    is HomePage.ChooseSource -> "choose-source:${page.pluginId}"
    is HomePage.PluginBrowser -> "plugin-browser:${page.key}"
    HomePage.InstalledPlugins -> "installed-plugins"
    // Opening an indexed row in the originating category must not reuse its
    // saved scroll position or erase that category's original return entry.
    is HomePage.Settings -> "settings:${page.section}:${state.pages.count { it == page }}"
    HomePage.SettingsSearch -> "settings-search"
    HomePage.Libraries -> "libraries"
    HomePage.Safety -> "safety"
    HomePage.About -> "about"
}

private fun homePageKey(state: PluginHomeState): String = if (state.page == null) "root:${state.destination}" else homeTransitionKey(state)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeAppBar(state: PluginHomeState, dispatch: (PluginHomeIntent) -> Unit) {
    Surface(color = crow.evilo.ui.eviloAppBarColor(MaterialTheme.colorScheme)) {
    TopAppBar(title = {
            Column {
                crow.evilo.ui.EviloAnimatedText(pageTitle(state), style = MaterialTheme.typography.titleLarge,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, label = "home-title")
                val section = (state.page as? HomePage.Settings)?.section
                val path = section?.let { crow.evilo.feature.settings.settingsSectionPath(it) }
                if (path != null) Text(path, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        navigationIcon = { AnimatedVisibility(state.page != null,
            enter = fadeIn(EviloMotion.componentSpec()) + expandHorizontally(EviloMotion.componentSpec(), expandFrom = Alignment.Start),
            exit = fadeOut(EviloMotion.exitSpec()) + shrinkHorizontally(EviloMotion.componentSpec(), shrinkTowards = Alignment.Start)) {
            IconButton(onClick = { dispatch(PluginHomeIntent.Back) }) { Icon(EviloIcons.Back, stringResource(Res.string.source_back)) }
        } },
        actions = {
            if (state.connection.busy) IconButton(onClick = { dispatch(PluginHomeIntent.ClosePlugin) }) {
                Icon(EviloIcons.Close, stringResource(Res.string.home_cancel))
            }
            when (val page = state.page) {
                null -> if (state.destination == HomeDestination.BROWSE) IconButton(onClick = { dispatch(PluginHomeIntent.ShowSources) }) {
                    Icon(EviloIcons.Link, stringResource(Res.string.home_manage_sources))
                }
                HomePage.Sources -> {
                    IconButton(onClick = { dispatch(PluginHomeIntent.ShowAddSource) }) { Icon(EviloIcons.Add, stringResource(Res.string.source_add_title)) }
                    var menu by remember { mutableStateOf(false) }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(EviloIcons.More, stringResource(Res.string.source_check_all)) }
                        DropdownMenu(menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text(stringResource(Res.string.source_check_all)) },
                                onClick = { menu = false; dispatch(PluginHomeIntent.Refresh) },
                                enabled = !state.catalog.refreshing && state.catalog.subscriptions.any { it.enabled })
                        }
                    }
                }
                is HomePage.SourceCatalog -> {
                    IconButton(onClick = { dispatch(PluginHomeIntent.ShowContentKinds) }) {
                        Icon(EviloIcons.kind(state.displayedKind), stringResource(Res.string.home_select_kind))
                    }
                    IconButton(onClick = { dispatch(PluginHomeIntent.RefreshSource(page.id)) },
                        enabled = !state.catalog.refreshing && state.catalog.subscriptions.any { it.id == page.id && it.enabled }) {
                        Icon(EviloIcons.Refresh, stringResource(Res.string.source_check_updates))
                    }
                    IconButton(onClick = { dispatch(PluginHomeIntent.ShowSourceSettings(page.id)) }) { Icon(EviloIcons.Settings, stringResource(Res.string.source_settings)) }
                }
                is HomePage.Settings -> {
                    IconButton(onClick = { dispatch(PluginHomeIntent.ShowSettingsSearch) }) {
                        Icon(EviloIcons.Search, stringResource(Res.string.settings_plan_search_title))
                    }
                }
                else -> Unit
            }
        }, colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent),
        windowInsets = WindowInsets(0, 0, 0, 0))
    }
}

@Composable
private fun pageTitle(state: PluginHomeState): String = when (val page = state.page) {
    null -> stringResource(if (state.destination == HomeDestination.BROWSE) Res.string.home_browse else Res.string.home_more)
    HomePage.Sources -> stringResource(Res.string.source_title)
    HomePage.AddSource -> stringResource(Res.string.source_add_title)
    is HomePage.SourceCatalog -> sourceName(state, page.id)
    is HomePage.SourceSettings -> stringResource(Res.string.source_settings)
    is HomePage.PluginDetail -> stringResource(Res.string.plugin_details)
    is HomePage.ChooseSource -> stringResource(Res.string.plugin_choose_source)
    HomePage.InstalledPlugins -> stringResource(Res.string.browse_manage_installed)
    is HomePage.Settings -> settingsSectionTitle(page.section)
    HomePage.Safety -> stringResource(Res.string.more_safety)
    HomePage.About -> stringResource(Res.string.settings_experience_about)
    HomePage.SettingsSearch -> stringResource(Res.string.settings_plan_search_title)
    HomePage.Libraries -> stringResource(Res.string.settings_experience_open_source)
    is HomePage.PluginBrowser -> state.entries[page.key]?.plugin?.name ?: stringResource(Res.string.home_browse)
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun PluginBrowseScreen(state: PluginHomeState, images: EviloImages, dispatch: (PluginHomeIntent) -> Unit, enabled: Boolean = true,
    displayedKind: crow.evilo.model.MediaKind = state.displayedKind) {
    val history = crow.evilo.ui.LocalEviloSearchHistory.current
    val historyEntries = history?.entries?.collectAsState()?.value
        ?.get(crow.evilo.search.SearchHistoryScope.Browse).orEmpty()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val padding = if (maxWidth >= EviloLayout.ExpandedBreakpoint) EviloLayout.WidePagePadding else EviloLayout.PagePadding
        LazyVerticalGrid(GridCells.Adaptive(EviloLayout.PluginCardMinWidth), Modifier.fillMaxSize(), contentPadding = PaddingValues(padding),
            horizontalArrangement = Arrangement.spacedBy(EviloSpacing.Large), verticalArrangement = Arrangement.spacedBy(EviloSpacing.Medium)) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(EviloSpacing.Small)) {
                    crow.evilo.ui.EviloSearchTransferHost(enabled = enabled) {
                        Column(verticalArrangement = Arrangement.spacedBy(EviloSpacing.Small)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(EviloSpacing.Small)) {
                                EviloSearchField(state.query, { dispatch(PluginHomeIntent.Search(it)) },
                                    stringResource(Res.string.browse_search_installed), Modifier.weight(1f), enabled = enabled,
                                    historyScope = crow.evilo.search.SearchHistoryScope.Browse, showHistory = false)
                                val filterDescription = state.browseSourceId?.let { sourceName(state, it) }
                                    ?: stringResource(Res.string.browse_all_sources)
                                IconButton(onClick = { dispatch(PluginHomeIntent.ShowBrowseSources) }, enabled = enabled,
                                    modifier = Modifier.semantics { stateDescription = filterDescription }) {
                                    Icon(EviloIcons.Tune, stringResource(Res.string.browse_filter_source),
                                        tint = if (state.browseSourceId != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            if (history != null) crow.evilo.ui.EviloSearchHistoryChips(
                                history = if (enabled && crow.evilo.ui.LocalEviloPageActive.current) historyEntries else emptyList(),
                                onPick = { term ->
                                    dispatch(PluginHomeIntent.Search(term))
                                    history.record(crow.evilo.search.SearchHistoryScope.Browse, term)
                                },
                                onRemove = { history.remove(crow.evilo.search.SearchHistoryScope.Browse, it) },
                                onClear = { history.clear(crow.evilo.search.SearchHistoryScope.Browse) }, enabled = enabled)
                        }
                    }
                    state.browseSourceId?.let { Text(sourceName(state, it), style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    if (state.browse.hiddenNsfw > 0) {
                        Text(stringResource(Res.string.home_hidden_nsfw, state.browse.hiddenNsfw), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        TextButton(onClick = { dispatch(PluginHomeIntent.ShowSettings(SettingsSection.BROWSE)) }, enabled = enabled) { Text(stringResource(Res.string.settings_browse)) }
                    }
                }
            }
            if (state.browse.count > 0) item(key = "installed-heading", span = { GridItemSpan(maxLineSpan) }) {
                Text(stringResource(Res.string.browse_installed_heading), style = MaterialTheme.typography.titleMedium)
            }
            state.browse.groups.forEach { group ->
                items(group.items, key = { it.key }) { row ->
                    val onUse = {
                        if (row.needsSourceChoice) dispatch(PluginHomeIntent.ChoosePluginSource(row.pluginId))
                        else dispatch(PluginHomeIntent.OpenPlugin(checkNotNull(row.installationKey), rememberSource = state.browseSourceId == null))
                    }
                    PluginRow(row.entry, images, enabled = enabled && !state.changing && !state.selectingKind, nsfw = row.nsfw,
                        modifier = Modifier.animateItem(fadeInSpec = EviloMotion.componentSpec(),
                            placementSpec = EviloMotion.spatialSpec(), fadeOutSpec = EviloMotion.exitSpec()),
                        sourceCaption = row.sourceId?.let { stringResource(Res.string.browse_source_caption, sourceName(state, it)) }
                            ?: stringResource(Res.string.browse_choose_source_caption),
                        status = if (row.needsSourceChoice) stringResource(Res.string.plugin_choose_source) else null,
                        onOpen = onUse, onSettings = {
                            dispatch(PluginHomeIntent.ManagePlugin(row.entry.key, rememberSourceOnOpen = !row.needsSourceChoice && state.browseSourceId == null))
                        })
                }
            }
            if (state.browse.count == 0) item(span = { GridItemSpan(maxLineSpan) }) { BrowseEmptyState(state, dispatch, enabled, displayedKind) }
        }
    }
}

@Composable
private fun BrowseEmptyState(state: PluginHomeState, dispatch: (PluginHomeIntent) -> Unit, enabled: Boolean,
    displayedKind: crow.evilo.model.MediaKind) {
    val ready = state.catalog.subscriptions.isNotEmpty()
    val title = when (state.browse.emptyReason) {
        BrowseEmptyReason.NO_INSTALLATIONS -> if (ready) Res.string.browse_sources_ready else Res.string.browse_empty_installed
        BrowseEmptyReason.SOURCES_DISABLED -> Res.string.browse_disabled_title
        BrowseEmptyReason.UNSUPPORTED_KIND -> Res.string.browse_kind_empty
        BrowseEmptyReason.NSFW_HIDDEN -> Res.string.home_hidden_title
        BrowseEmptyReason.SOURCE_FILTER -> Res.string.browse_source_empty
        else -> Res.string.home_no_matches
    }
    val description = when (state.browse.emptyReason) {
        BrowseEmptyReason.NO_INSTALLATIONS -> if (ready) Res.string.browse_sources_ready_hint else Res.string.browse_empty_install_hint
        BrowseEmptyReason.SOURCES_DISABLED -> Res.string.browse_disabled_description
        BrowseEmptyReason.UNSUPPORTED_KIND -> Res.string.browse_kind_description
        BrowseEmptyReason.NSFW_HIDDEN -> Res.string.more_nsfw_description
        BrowseEmptyReason.SOURCE_FILTER -> Res.string.browse_source_description
        else -> Res.string.home_no_matches_description
    }
    EviloEmptyState(EviloIcons.kind(displayedKind), stringResource(title), stringResource(description), Modifier.fillMaxWidth()) {
        when (state.browse.emptyReason) {
            BrowseEmptyReason.NO_MATCHES, BrowseEmptyReason.SOURCE_FILTER -> TextButton(onClick = {
                dispatch(PluginHomeIntent.Search("")); dispatch(PluginHomeIntent.SelectBrowseSource(null))
            }, enabled = enabled) { Text(stringResource(Res.string.home_clear_filters)) }
            BrowseEmptyReason.NSFW_HIDDEN -> Button(onClick = { dispatch(PluginHomeIntent.ShowSettings(SettingsSection.BROWSE)) }, enabled = enabled) { Text(stringResource(Res.string.settings_browse)) }
            BrowseEmptyReason.UNSUPPORTED_KIND -> Button(onClick = { dispatch(PluginHomeIntent.ShowContentKinds) }, enabled = enabled) { Text(stringResource(Res.string.home_select_kind)) }
            else -> Button(onClick = { dispatch(PluginHomeIntent.ShowSources) }, enabled = enabled) { Text(stringResource(Res.string.home_manage_sources)) }
        }
    }
}

@Composable
private fun InstalledPluginsScreen(state: PluginHomeState, images: EviloImages, dispatch: (PluginHomeIntent) -> Unit) {
    val projection = remember(state.entries, state.catalog, state.installedQuery) { projectInstalledManagement(state) }
    LazyVerticalGrid(GridCells.Adaptive(EviloLayout.PluginCardMinWidth), Modifier.fillMaxSize(), contentPadding = PaddingValues(EviloLayout.PagePadding),
        horizontalArrangement = Arrangement.spacedBy(EviloSpacing.Large), verticalArrangement = Arrangement.spacedBy(EviloSpacing.Medium)) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            EviloSearchField(state.installedQuery, { dispatch(PluginHomeIntent.SearchInstalled(it)) }, stringResource(Res.string.browse_search_installed), Modifier.fillMaxWidth(),
                historyScope = crow.evilo.search.SearchHistoryScope.InstalledPlugins)
        }
        if (projection.hiddenNsfw > 0) item(span = { GridItemSpan(maxLineSpan) }) {
            TextButton(onClick = { dispatch(PluginHomeIntent.ShowSettings(SettingsSection.BROWSE)) }) {
                Text(stringResource(Res.string.home_hidden_nsfw, projection.hiddenNsfw))
            }
        }
        projection.groups.forEach { group ->
            item(key = "installed:${group.sourceId}", span = { GridItemSpan(maxLineSpan) }) {
                Text(stringResource(Res.string.browse_source_group, sourceName(state, group.sourceId), group.entries.size), style = MaterialTheme.typography.titleMedium)
            }
            items(group.entries, key = { it.key }) { entry -> PluginRow(entry, images, !state.changing, compact = false,
                nsfw = entry.plugin.nsfw || state.catalog.isPluginNsfw(entry.plugin.id),
                modifier = Modifier.animateItem(fadeInSpec = EviloMotion.componentSpec(),
                    placementSpec = EviloMotion.spatialSpec(), fadeOutSpec = EviloMotion.exitSpec()),
                onOpen = { dispatch(PluginHomeIntent.ManagePlugin(entry.key)) }, onSettings = { dispatch(PluginHomeIntent.ManagePlugin(entry.key)) }) }
        }
        if (projection.groups.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
            val onlyHidden = state.catalog.installed.isNotEmpty() && projection.hiddenNsfw == state.catalog.installed.size
            EviloEmptyState(EviloIcons.Book, stringResource(if (onlyHidden) Res.string.home_hidden_title else Res.string.more_no_installed),
                stringResource(if (onlyHidden) Res.string.more_nsfw_description else if (state.catalog.installed.isEmpty()) Res.string.more_install_hint else Res.string.home_no_matches_description),
                Modifier.fillMaxWidth()) {
                if (onlyHidden) Button(onClick = { dispatch(PluginHomeIntent.ShowSettings(SettingsSection.BROWSE)) }) { Text(stringResource(Res.string.settings_browse)) }
                else if (state.installedQuery.isNotBlank()) TextButton(onClick = { dispatch(PluginHomeIntent.SearchInstalled("")) }) { Text(stringResource(Res.string.home_clear_search)) }
                else Button(onClick = { dispatch(PluginHomeIntent.ShowSources) }) { Text(stringResource(Res.string.home_manage_sources)) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PluginRow(entry: PluginEntry, images: EviloImages, enabled: Boolean, onOpen: () -> Unit, onSettings: () -> Unit,
    compact: Boolean = true, nsfw: Boolean = entry.plugin.nsfw, status: String? = null, modifier: Modifier = Modifier,
    sourceCaption: String? = null) {
    val plugin = entry.plugin
    val colors = MaterialTheme.colorScheme
    val nameLines = if (LocalDensity.current.fontScale > 1.2f) 2 else 1
    val languages = entry.installation?.release?.languages ?: plugin.languages
    val update = entry.installation?.let { installed -> entry.recommended?.versionCode?.let { it > installed.release.versionCode } } == true
    Card(onClick = onOpen, enabled = enabled, modifier = modifier, shape = MaterialTheme.shapes.large,
        border = BorderStroke(EviloLayout.BorderWidth, colors.outlineVariant), elevation = CardDefaults.cardElevation(defaultElevation = EviloElevation.Flat),
        colors = CardDefaults.cardColors(containerColor = colors.surface, disabledContainerColor = colors.surface)) {
        Column(Modifier.fillMaxWidth().padding(EviloSpacing.Large), verticalArrangement = Arrangement.spacedBy(EviloSpacing.Small)) {
            Row(horizontalArrangement = Arrangement.spacedBy(EviloSpacing.Small), verticalAlignment = Alignment.CenterVertically) {
                PluginAvatar(plugin.name, plugin.iconUrl, entry.allowHttp, images)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(EviloSpacing.ExtraSmall)) {
                    Text(plugin.name, style = MaterialTheme.typography.titleMedium, maxLines = nameLines, overflow = TextOverflow.Ellipsis)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(EviloSpacing.Small), verticalArrangement = Arrangement.spacedBy(EviloSpacing.ExtraSmall)) {
                        PluginRegionBadge(plugin.overseas)
                        if (entry.installation != null) PluginBadge(stringResource(Res.string.home_filter_installed), success = true)
                        if (nsfw) PluginBadge(stringResource(Res.string.plugin_nsfw), warning = true)
                        if (update) PluginBadge(stringResource(Res.string.plugin_update_available))
                        if (!nsfw && !update && languages.size == 1) PluginBadge(languages.single())
                    }
                }
                IconButton(onClick = onSettings, enabled = enabled, modifier = Modifier.size(EviloLayout.MinimumTouchTarget).clip(MaterialTheme.shapes.medium).background(colors.surfaceContainer)) {
                    Icon(EviloIcons.Info, stringResource(Res.string.plugin_about_for, plugin.name), tint = colors.onSurfaceVariant)
                }
            }
            if (!compact) Text(plugin.description, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            sourceCaption?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                maxLines = 2, overflow = TextOverflow.Ellipsis) }
            if (entry.installation == null || !compact) Text(entry.installation?.let { stringResource(Res.string.plugin_installed_version, it.release.version) } ?: stringResource(Res.string.plugin_not_installed),
                style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            (status ?: pluginBlockLabel(entry.openBlock))?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.error, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        }
    }
}

@Composable
internal fun PluginAvatar(name: String, url: String, allowHttp: Boolean, images: EviloImages, attempt: Int = 0, onFailure: ((ImageFailure?) -> Unit)? = null) {
    val request = remember(url, allowHttp, images, attempt) { if (url.isBlank()) null else images.iconRequest(url, allowHttp, attempt) }
    EviloAsyncImage(request, images.loader, name, Modifier.size(EviloLayout.AvatarSize).clip(MaterialTheme.shapes.medium), contentScale = ContentScale.Fit,
        placeholder = { Text(name.take(1).uppercase(), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary) },
        presentation = ImagePresentation.ICON, address = url, onFailure = onFailure)
}

@Composable
private fun BrowseSourcesDialog(state: PluginHomeState, dispatch: (PluginHomeIntent) -> Unit) {
    AlertDialog(onDismissRequest = { dispatch(PluginHomeIntent.DismissOverlay) }, title = { Text(stringResource(Res.string.browse_filter_source)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Surface(onClick = { dispatch(PluginHomeIntent.SelectBrowseSource(null)) }, color = Color.Transparent) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(state.browseSourceId == null, onClick = null)
                        Text(stringResource(Res.string.browse_all_sources))
                    }
                }
                state.catalog.subscriptions.filter { it.enabled }.forEach { source ->
                    Surface(onClick = { dispatch(PluginHomeIntent.SelectBrowseSource(source.id)) }, color = Color.Transparent) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(state.browseSourceId == source.id, onClick = null)
                            Text(sourceName(state, source.id), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }, confirmButton = {}, dismissButton = { TextButton(onClick = { dispatch(PluginHomeIntent.DismissOverlay) }) { Text(stringResource(Res.string.home_cancel)) } })
}

