package crow.evilo.feature.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.collectAsState
import crow.evilo.font.FontSettingsStore
import crow.evilo.model.MediaKind
import org.koin.compose.koinInject
import kotlin.time.Clock
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import crow.evilo.app.SessionImages
import crow.evilo.app.resources.*
import crow.evilo.ui.EviloAsyncImage
import crow.evilo.ui.EviloAnimatedText
import crow.evilo.ui.EviloEllipsisText
import crow.evilo.ui.EviloIcons
import crow.evilo.ui.EviloLayout
import crow.evilo.ui.EviloMotion
import crow.evilo.ui.EviloRetryState
import crow.evilo.ui.EviloSpacing
import crow.evilo.ui.ImagePresentation
import crow.evilo.ui.LocalEviloPageActive
import crow.evilo.ui.LocalEviloToastState
import crow.evilo.ui.EviloBarTransition
import crow.evilo.ui.eviloImeVisible
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** Visible pages, bounded thumbnails and optional lookahead use approved session requests. */
@Composable
internal fun ReaderScreen(state: MediaBrowserState, session: MediaSourceSession, images: SessionImages,
    settings: ReaderSettings, onChapter: (Int) -> Unit, onBack: () -> Unit, onClose: () -> Unit,
    onSettings: () -> Unit, onPluginDetails: (() -> Unit)?, onRetry: () -> Unit,
    installationKey: String = "", onAccess: () -> Unit = {}, guideSession: ReaderGuideSession? = null,
    guideEnabled: Boolean = true, onAccessInteraction: (String, String) -> Unit = { _, _ -> }) {
    val index = state.chapterIndex ?: return
    val chapter = state.chapters.getOrNull(index) ?: return
    val imageSettingsStore = koinInject<ImageSettingsStore>()
    val imageSettings by imageSettingsStore.state.collectAsState()
    val experienceStore = koinInject<ReaderExperienceStore>()
    val experience by experienceStore.state.collectAsState()
    val fontState by koinInject<FontSettingsStore>().state.collectAsState()
    val work = remember(installationKey, state.selectedItem?.id) { readerWorkKey(installationKey, state) }
    val resume = experience.positions.firstOrNull { it.work == work && it.chapterId == chapter.id }
    val localGuideSession = remember(experienceStore) { ReaderGuideSession() }
    val guide = guideSession ?: localGuideSession
    var guideSaveAttempted by remember { mutableStateOf(false) }
    var guideSaveNoticeShown by remember { mutableStateOf(false) }
    var chapterPicker by remember { mutableStateOf(false) }
    ReaderPageSurface(settings.background) {
        val scheme = MaterialTheme.colorScheme
        val imeVisible = eviloImeVisible()
        var chrome by rememberSaveable { mutableStateOf(true) }
        val active = LocalEviloPageActive.current
        val chapterContent = state.content
        val novel = state.kind == MediaKind.NOVEL && !state.content?.text.isNullOrEmpty()
        val baseUnitCount = readerUnitCount(state)
        var wideViewport by remember { mutableStateOf(false) }
        val displayGroups = remember(state.content, state.readerTextBlocks, settings.layout, settings.spread, wideViewport) {
            readerDisplayGroups(state, settings, wideViewport)
        }
        val attempts = remember(chapter.id, images) { androidx.compose.runtime.mutableStateMapOf<Int, Int>() }
        val zoomedPages = remember(chapter.id, images) { androidx.compose.runtime.mutableStateMapOf<Int, Boolean>() }
        var restored by rememberSaveable(chapter.id) { mutableStateOf(false) }
        var zoomRevision by remember(chapter.id) { mutableIntStateOf(0) }
        var novelPosition by remember(state.content) { mutableStateOf(NovelReaderPosition(0, 0, NovelReaderAnchor())) }
        var novelSeek by remember { mutableStateOf<Int?>(null) }
        val unitCount = if (novel) novelPosition.pageCount else baseUnitCount
        val position = rememberSaveable(chapter.id) { mutableIntStateOf(0) }
        var retainedOffset by rememberSaveable(chapter.id) { mutableIntStateOf(0) }
        LaunchedEffect(novelPosition) { if (novel) position.intValue = novelPosition.pageIndex }
        val toasts = LocalEviloToastState.current
        val systemBars = rememberReaderSystemBarsEffects()
        val platformFailure = stringResource(Res.string.reader_platform_failed)
        ReaderSystemBarsEffect(systemBars, active, visible = chrome || imeVisible || chapterPicker || !guideEnabled) {
            toasts.show(platformFailure, error = true)
        }
        val viewportInsets = if (systemBars.immersive) WindowInsets.displayCutout else WindowInsets.safeDrawing
        val controlsInsets = readerControlsWindowInsets()
        val guideSaveFailure = stringResource(Res.string.reader_guide_save_failed)
        val guideEligible = active && guideEnabled && !imeVisible && !chapterPicker && chapterContent != null &&
            experience.initialized && unitCount > 0 && state.access.isEmpty()
        if (active) ReaderGuideLifecycle(guide, ReaderGuideNavigation(settings.layout, settings.direction), guideEligible,
            needsFirstUse = experience.guide.needsGuide() && !experience.storageError, onDismiss = {
                if (experience.guide.needsGuide() && !experience.storageError && !guideSaveAttempted) {
                    guideSaveAttempted = true
                    experienceStore.completeGuide()
                }
            })
        LaunchedEffect(active, experience.storageError, experience.guide, guideSaveAttempted) {
            if (active && experience.storageError && experience.guide.needsGuide() && guideSaveAttempted && !guideSaveNoticeShown) {
                guideSaveNoticeShown = true
                toasts.show(guideSaveFailure, error = true)
            }
        }
        if (chapterPicker && active) ReaderChapterPicker(state, onSelect = { chapterPicker = false; onChapter(it) },
            onDismiss = { chapterPicker = false })
        val list = rememberLazyListState()
        val pager = rememberPagerState { if (novel) unitCount else displayGroups.size }
        val scope = rememberCoroutineScope()
        val paged = settings.layout == ReaderLayout.PAGED
        val latestPaged by rememberUpdatedState(paged)
        val goTo: (Int) -> Unit = { target ->
            if (active && unitCount > 0) scope.launch {
                val page = target.coerceIn(0, unitCount - 1)
                zoomRevision++
                zoomedPages.clear()
                if (novel) novelSeek = page
                else if (latestPaged) pager.scrollToPage(readerDisplayIndex(displayGroups, page)) else list.scrollToItem(page)
            }
        }
        val turnPage: (Int) -> Unit = { delta ->
            val target = if (!novel && paged) {
                val group = (readerDisplayIndex(displayGroups, position.intValue) + delta).coerceIn(0, (displayGroups.size - 1).coerceAtLeast(0))
                displayGroups.getOrNull(group)?.firstOrNull() ?: position.intValue
            } else position.intValue + delta
            goTo(target)
        }
        // Read scrolling in this collector, not in the screen's composition or image items.
        LaunchedEffect(paged, settings.direction, settings.fit, settings.crop, displayGroups, novel, chapter.id, active, experience.initialized) {
            if (!active) return@LaunchedEffect
            if (unitCount > 0 && !novel && experience.initialized) {
                val initial = if (!restored) resume?.imageIndex?.let {
                    state.readerTextBlocks.size + state.content?.streams.orEmpty().size + it
                } else null
                val retained = (initial ?: position.intValue).coerceIn(0, unitCount - 1)
                val offset = if (!restored) resume?.offset ?: 0 else if (paged) 0 else retainedOffset
                if (paged) pager.scrollToPage(readerDisplayIndex(displayGroups, retained)) else list.scrollToItem(retained, offset)
                restored = true
                snapshotFlow {
                    if (paged) (displayGroups.getOrNull(pager.currentPage)?.firstOrNull() ?: 0) to 0
                    else list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset
                }.distinctUntilChanged().collect { (unit, scrollOffset) ->
                    position.intValue = unit
                    retainedOffset = scrollOffset
                    if (active && work.isValid()) {
                        val address = readerUnitPosition(state, unit)
                        experienceStore.record(ReaderReadingProgress(work, chapter.id,
                            textCharacter = if (address?.kind == ReaderUnitKind.TEXT) state.readerTextBlocks[address.index].start else 0,
                            imageIndex = address?.index?.takeIf { address.kind == ReaderUnitKind.IMAGE },
                            offset = scrollOffset, updatedAtEpochMillis = Clock.System.now().toEpochMilliseconds()))
                    }
                }
            }
        }
        val previousPageLabel = stringResource(Res.string.reader_previous_page)
        val nextPageLabel = stringResource(Res.string.reader_next_page)
        BoxWithConstraints(Modifier.fillMaxSize().background(scheme.background)
            .semantics { customActions = listOf(
                androidx.compose.ui.semantics.CustomAccessibilityAction(previousPageLabel) {
                    if (active && position.intValue > 0) { turnPage(-1); true } else false
                },
                androidx.compose.ui.semantics.CustomAccessibilityAction(nextPageLabel) {
                    if (active && position.intValue + 1 < unitCount) { turnPage(1); true } else false
                }) }
            .readerVolumeKeys(active && settings.volumeKeyNavigation) { delta -> turnPage(delta) }.onPreviewKeyEvent { event ->
            if (!active || event.type != KeyEventType.KeyDown || unitCount == 0) false
            else {
                val delta = when (event.key) {
                    Key.DirectionDown, Key.PageDown -> 1
                    Key.DirectionUp, Key.PageUp -> -1
                    Key.DirectionRight -> if (settings.direction == ReaderDirection.RIGHT_TO_LEFT) -1 else 1
                    Key.DirectionLeft -> if (settings.direction == ReaderDirection.RIGHT_TO_LEFT) 1 else -1
                    else -> 0
                }
                if (delta == 0) false else { turnPage(delta); true }
            }
        }, contentAlignment = Alignment.Center) {
            val landscape = maxWidth > maxHeight
            val readerWidth = minOf(maxWidth, EviloLayout.ReaderMaxWidth)
            val tap: () -> Unit = { if (active) chrome = !chrome }
            val horizontal = readerUsesHorizontalAxis(settings)
            // Reader direction is explicit and must not be reversed a second time by UI language.
            val entrance = mediaContentEntrance(state.content != null)
            // Content keeps the same bounds when Android bars appear, including transient swipes.
            BoxWithConstraints(Modifier.width(readerWidth).fillMaxSize()
                .windowInsetsPadding(viewportInsets)
                .then(if (state.content != null) entrance else Modifier)) {
            val viewportWidth = maxWidth
            val viewportHeight = maxHeight
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                androidx.compose.runtime.SideEffect { wideViewport = viewportWidth >= 720.dp }
                val displayWidth = if (paged && displayGroups.any { it.size > 1 }) viewportWidth / 2 else viewportWidth
                val density = LocalDensity.current
                val decodeWidth = with(density) { (if (novel) viewportWidth - settings.textMarginDp.dp * 2 else displayWidth).roundToPx() }
                val decodeHeight = with(density) { (if (novel) viewportHeight - settings.textMarginDp.dp * 2 else viewportHeight).roundToPx() }
                val currentImage = if (novel) novelPosition.anchor.trailingUnitIndex
                    ?.minus(state.content?.streams.orEmpty().size)
                    else readerUnitPosition(state, position.intValue)?.let { it.index.takeIf { _ -> it.kind == ReaderUnitKind.IMAGE } }
                if (active && currentImage != null && currentImage >= 0) ReaderPageLookahead(images, chapter.id,
                    state.content?.images.orEmpty().size, requestAt = { imageIndex ->
                        state.content?.images?.getOrNull(imageIndex)?.let { page ->
                            readerImageRequest(images, page.imageUrl, page.headers, attempts[imageIndex] ?: 0,
                                decodeWidth, decodeHeight, settings.fit == ReaderFit.PAGE || settings.crop == ReaderCrop.EDGE)
                        }
                    }, currentPage = currentImage, lookahead = imageSettings.settings.readerPrefetchPages)
                val content: @Composable (Int, Dp) -> Unit = { unit, unitWidth ->
                    ReaderUnit(state, unit, session, images, settings, unitWidth, viewportHeight,
                        fixedViewport = paged || horizontal, onTap = tap, onPluginDetails = onPluginDetails,
                        pageFade = imageSettings.settings.pageFade, attempt = { attempts[it] ?: 0 },
                        onReload = { attempts[it] = (attempts[it] ?: 0) + 1 }, zoomRevision = zoomRevision,
                        onZoomed = { image, zoomed -> if (zoomed) zoomedPages[image] = true else zoomedPages.remove(image) })
                }
                val displayContent: @Composable (Int) -> Unit = { displayIndex ->
                    val units = displayGroups.getOrNull(displayIndex).orEmpty()
                    val ordered = if (settings.direction == ReaderDirection.RIGHT_TO_LEFT) units.reversed() else units
                    Row(Modifier.fillMaxSize()) { ordered.forEach { unit ->
                        androidx.compose.runtime.key(unit) { content(unit, viewportWidth / units.size.coerceAtLeast(1)) }
                    } }
                }
                val scrollEnabled = active && zoomedPages.isEmpty()
                when {
                    chapterContent == null -> Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.Center) {
                        MediaLoadStateTransition(state, false, "reader-load-state") { displayed ->
                            if (displayed.error != null) EviloRetryState(stringResource(Res.string.source_content_failed),
                                stringResource(Res.string.source_load_failed_hint), onRetry, Modifier.padding(EviloSpacing.Large))
                        }
                    }
                    novel -> NovelReaderContent(chapterContent.text.orEmpty(), chapter.id, settings,
                        fontState.selectedFont.sha256, anchor = NovelReaderAnchor(resume?.textCharacter ?: 0,
                            resume?.imageIndex?.let { chapterContent.streams.size + it }),
                        requestedPage = novelSeek, active = active && experience.initialized,
                        userScrollEnabled = zoomedPages.isEmpty(),
                        onPosition = { next ->
                            novelPosition = next
                            if (novelSeek == next.pageIndex) novelSeek = null
                            if (active && work.isValid()) experienceStore.record(ReaderReadingProgress(work, chapter.id,
                                textCharacter = next.anchor.textCharacter,
                                imageIndex = next.anchor.trailingUnitIndex?.minus(chapterContent.streams.size)?.takeIf { it >= 0 },
                                updatedAtEpochMillis = Clock.System.now().toEpochMilliseconds()))
                        }, onTap = tap, modifier = Modifier.fillMaxSize(),
                        trailingUnitCount = chapterContent.streams.size + chapterContent.images.size,
                        trailingUnit = { trailingIndex -> BoxWithConstraints(Modifier.fillMaxSize()) {
                            ReaderUnit(state, state.readerTextBlocks.size + trailingIndex, session, images, settings, maxWidth, maxHeight,
                                fixedViewport = true, onTap = tap, onPluginDetails = onPluginDetails,
                                pageFade = imageSettings.settings.pageFade, attempt = { attempts[it] ?: 0 },
                                onReload = { attempts[it] = (attempts[it] ?: 0) + 1 }, zoomRevision = zoomRevision,
                                onZoomed = { image, zoomed -> if (zoomed) zoomedPages[image] = true else zoomedPages.remove(image) })
                        } })
                    unitCount == 0 -> Text(stringResource(Res.string.source_empty_content), Modifier.padding(EviloSpacing.Large))
                    paged && horizontal -> HorizontalPager(state = pager, modifier = Modifier.width(viewportWidth).fillMaxSize(),
                        reverseLayout = readerReverseLayout(settings), beyondViewportPageCount = 0,
                        userScrollEnabled = scrollEnabled, key = { displayGroups.getOrNull(it)?.firstOrNull() ?: it }) { displayContent(it) }
                    paged -> VerticalPager(state = pager, modifier = Modifier.width(viewportWidth).fillMaxSize(),
                        beyondViewportPageCount = 0, userScrollEnabled = scrollEnabled,
                        key = { displayGroups.getOrNull(it)?.firstOrNull() ?: it }) { displayContent(it) }
                    horizontal -> LazyRow(state = list, modifier = Modifier.width(viewportWidth).fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(settings.pageGapDp.dp),
                        reverseLayout = readerReverseLayout(settings), userScrollEnabled = scrollEnabled) {
                        items(unitCount, key = { it }) { content(it, viewportWidth) }
                    }
                    else -> LazyColumn(state = list, modifier = Modifier.width(viewportWidth).fillMaxSize(), userScrollEnabled = scrollEnabled,
                        verticalArrangement = Arrangement.spacedBy(settings.pageGapDp.dp),
                        contentPadding = PaddingValues(bottom = EviloSpacing.ExtraLarge)) {
                        items(unitCount, key = { it }) { content(it, viewportWidth) }
                    }
                }
                ReaderGuideOverlay(settings, guide.visible && guideEligible, Modifier.matchParentSize(),
                    pageNavigationAvailable = zoomedPages.isEmpty())
            }
            }
            if (state.access.isNotEmpty()) PluginAccessNotice(state, session.pluginConfiguration, onAccess,
                Modifier.align(Alignment.Center).widthIn(max = EviloLayout.PageStateMaxWidth).padding(EviloSpacing.Large),
                onInteraction = onAccessInteraction)
            if (experience.storageError && !experience.guide.needsGuide()) Surface(
                Modifier.align(Alignment.Center).widthIn(max = EviloLayout.PageStateMaxWidth),
                shape = MaterialTheme.shapes.medium, color = scheme.errorContainer) {
                Column(Modifier.padding(EviloSpacing.Medium)) {
                    Text(stringResource(Res.string.reader_resume_failed))
                    androidx.compose.material3.TextButton(onClick = experienceStore::retry) { Text(stringResource(Res.string.source_retry)) }
                }
            }
            AnimatedVisibility(chrome, Modifier.align(Alignment.TopCenter), enter = fadeIn(EviloMotion.componentSpec()),
                exit = fadeOut(EviloMotion.exitSpec())) {
                ReaderToolbar(state.selectedItem?.title.orEmpty(), chapter.title, !imeVisible, onBack, onClose, onSettings,
                    onChapters = { chapterPicker = true }, insets = controlsInsets)
            }
            AnimatedVisibility(chrome, Modifier.align(Alignment.BottomCenter), enter = fadeIn(EviloMotion.componentSpec()),
                exit = fadeOut(EviloMotion.exitSpec())) {
                // A reader-local gradient leaves the manga visible behind persistent controls.
                Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(
                    scheme.surfaceContainer.copy(alpha = 0f), scheme.surfaceContainer.copy(alpha = 0.9f))))) {
                    Column(Modifier.fillMaxWidth()
                        .windowInsetsPadding(controlsInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))) {
                        EviloBarTransition(!imeVisible, alignment = Alignment.Bottom) {
                            ReaderControls(state, position, unitCount, images, readerReverseLayout(settings),
                                active && chrome && !imeVisible, goTo, onChapter,
                                showPreview = !landscape && !novel && imageSettings.settings.showPreview, novel = novel,
                                attemptFor = { attempts[it] ?: 0 },
                                onReload = { attempts[it] = (attempts[it] ?: 0) + 1 })
                        }
                    }
                }
            }
            if (!chrome && !imeVisible) IconButton(onClick = { chrome = true }, modifier = Modifier.align(Alignment.BottomEnd)
                .windowInsetsPadding(viewportInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)).padding(EviloSpacing.Small)) {
                Icon(EviloIcons.Tune, stringResource(Res.string.reader_show_controls), tint = scheme.onBackground)
            }
            if (!chrome && !imeVisible && settings.showPageIndicator && unitCount > 0) Surface(Modifier.align(Alignment.BottomCenter)
                .windowInsetsPadding(viewportInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)).padding(EviloSpacing.Small),
                shape = MaterialTheme.shapes.small, color = scheme.surfaceContainer.copy(alpha = 0.72f)) {
                EviloAnimatedText(if (novel) stringResource(Res.string.reader_section_position, position.intValue + 1, unitCount)
                    else readerUnitLabel(state, position.intValue.coerceIn(0, unitCount - 1), unitCount),
                    Modifier.padding(horizontal = EviloSpacing.Small, vertical = EviloSpacing.ExtraSmall),
                    style = MaterialTheme.typography.labelMedium, identity = listOf(work, chapter.id))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReaderToolbar(title: String, chapter: String, visible: Boolean, onBack: () -> Unit, onClose: () -> Unit,
    onSettings: () -> Unit, onChapters: () -> Unit, insets: WindowInsets) {
    Surface(color = crow.evilo.ui.eviloAppBarColor(MaterialTheme.colorScheme),
        shadowElevation = if (visible) crow.evilo.ui.EviloElevation.AppBar else crow.evilo.ui.EviloElevation.Flat) {
        Column(Modifier.fillMaxWidth().windowInsetsPadding(insets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))) {
        EviloBarTransition(visible) {
        TopAppBar(title = {
            Column {
                EviloEllipsisText(title, maxLines = 1, style = MaterialTheme.typography.titleMedium)
                EviloEllipsisText(chapter, maxLines = 1, style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }, navigationIcon = { IconButton(onClick = onBack) { Icon(EviloIcons.Back, stringResource(Res.string.source_back)) } },
            actions = {
                IconButton(onClick = onChapters) { Icon(EviloIcons.Book, stringResource(Res.string.plan_chapter_picker)) }
                IconButton(onClick = onSettings) { Icon(EviloIcons.Settings, stringResource(Res.string.reader_settings)) }
                IconButton(onClick = onClose) { Icon(EviloIcons.Close, stringResource(Res.string.source_disconnect)) }
            }, colors = TopAppBarDefaults.topAppBarColors(containerColor = androidx.compose.ui.graphics.Color.Transparent,
                scrolledContainerColor = androidx.compose.ui.graphics.Color.Transparent),
            windowInsets = WindowInsets(0, 0, 0, 0))
        }
        }
    }
}

@Composable
private fun ReaderControls(state: MediaBrowserState, position: State<Int>, count: Int, images: SessionImages,
    reverse: Boolean, enabled: Boolean, onPage: (Int) -> Unit, onChapter: (Int) -> Unit,
    showPreview: Boolean, novel: Boolean, attemptFor: (Int) -> Int, onReload: (Int) -> Unit) {
    val chapter = state.chapterIndex ?: return
    val adjacent = remember(state.chapters, chapter) {
        chapterAdjacentIndex(state.chapters, chapter, -1) to chapterAdjacentIndex(state.chapters, chapter, 1)
    }
    val groupEntries = remember(state.chapters, chapter) {
        val projection = chapterGroups(state.chapters)
        val current = projection.entries.firstOrNull { it.sourceIndex == chapter }
        if (projection.groups.isEmpty()) projection.entries else projection.entries.filter { it.groupId == current?.groupId }
    }
    val groupPosition = groupEntries.indexOfFirst { it.sourceIndex == chapter }.coerceAtLeast(0)
    val labelIdentity = listOf(state.selectedItem?.id, state.chapters.getOrNull(chapter)?.id)
    var novelTarget by remember(state.chapterIndex, count, enabled) { mutableStateOf<Float?>(null) }
    val seekInteraction = remember(state.chapterIndex, count, enabled) { androidx.compose.foundation.interaction.MutableInteractionSource() }
    LaunchedEffect(seekInteraction) { seekInteraction.interactions.collect { event ->
        if (event is androidx.compose.foundation.interaction.DragInteraction.Cancel) novelTarget = null
    } }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(Modifier.widthIn(max = EviloLayout.ReaderMaxWidth).fillMaxWidth().padding(horizontal = EviloSpacing.Large),
            horizontalAlignment = Alignment.CenterHorizontally) {
            if (showPreview && count > 0) ReaderPageThumbnails(state, position.value, count, images, reverse, enabled,
                onPage, attemptFor, onReload)
            if (count > 1 && position.value == count - 1) EviloAnimatedText(
                stringResource(Res.string.reader_last_page),
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary,
                identity = labelIdentity)
            if (count > 0) EviloAnimatedText(if (novel) stringResource(Res.string.reader_section_position, position.value + 1, count)
                else readerUnitLabel(state, position.value.coerceIn(0, count - 1), count),
                Modifier.padding(top = EviloSpacing.Small), style = MaterialTheme.typography.labelMedium,
                identity = labelIdentity)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                ReaderChapterButton(onClick = { adjacent.first?.let(onChapter) }, enabled = enabled && adjacent.first != null && !state.busy) {
                    Icon(EviloIcons.PreviousChapter, stringResource(Res.string.source_previous_chapter))
                }
                Box(Modifier.weight(1f)) {
                    if (count > 1 && !novel) ReaderProgressScrubber(state, position, count, images, reverse, enabled, onPage, attemptFor)
                    else if (count > 1) androidx.compose.material3.Slider(value = novelTarget ?: position.value.toFloat(),
                        onValueChange = { novelTarget = it }, onValueChangeFinished = {
                            if (enabled) novelTarget?.let { onPage(kotlin.math.round(it).toInt().coerceIn(0, count - 1)) }
                            novelTarget = null
                        }, valueRange = 0f..(count - 1).toFloat(), enabled = enabled, interactionSource = seekInteraction)
                }
                ReaderChapterButton(onClick = { adjacent.second?.let(onChapter) }, enabled = enabled && adjacent.second != null && !state.busy) {
                    Icon(EviloIcons.NextChapter, stringResource(Res.string.source_next_chapter))
                }
            }
            EviloAnimatedText(stringResource(Res.string.reader_chapter_position, groupPosition + 1, groupEntries.size),
                style = MaterialTheme.typography.labelSmall, identity = labelIdentity)
        }
    }
}

@Composable
private fun ReaderChapterButton(onClick: () -> Unit, enabled: Boolean, content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(shape = CircleShape, color = scheme.surfaceContainerHigh.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, scheme.outline.copy(alpha = 0.45f))) {
        IconButton(onClick = onClick, enabled = enabled, content = content)
    }
}

@Composable
private fun ReaderUnit(state: MediaBrowserState, unit: Int, session: MediaSourceSession, images: SessionImages,
    settings: ReaderSettings, width: Dp, height: Dp, fixedViewport: Boolean, onTap: () -> Unit, onPluginDetails: (() -> Unit)?,
    pageFade: Boolean, attempt: (Int) -> Int, onReload: (Int) -> Unit, zoomRevision: Int,
    onZoomed: (Int, Boolean) -> Unit) {
    val content = state.content ?: return
    val address = remember(state.readerTextBlocks, content, unit) { readerUnitPosition(state, unit) } ?: return
    val latestTap by rememberUpdatedState(onTap)
    val tap = Modifier.pointerInput(Unit) { detectTapGestures(onTap = { latestTap() }) }
    when {
        address.kind == ReaderUnitKind.TEXT -> {
            val block = state.readerTextBlocks[address.index]
            val text = remember(content.text, block) { content.text.orEmpty().substring(block.start, block.endExclusive) }
            val modifier = if (fixedViewport) Modifier.width(width).height(height).verticalScroll(rememberScrollState()) else Modifier.fillMaxWidth()
            Text(text, modifier.then(tap).padding(horizontal = settings.textMarginDp.dp, vertical = EviloSpacing.Small),
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = settings.textSizeSp.sp,
                    lineHeight = (settings.textSizeSp * settings.textLineHeightPercent / 100f).sp), color = MaterialTheme.colorScheme.onBackground)
        }
        address.kind == ReaderUnitKind.STREAM -> {
            val stream = content.streams[address.index]
            val uri = LocalUriHandler.current
            val toasts = LocalEviloToastState.current
            val errorTitle = stringResource(Res.string.home_error)
            val modifier = if (fixedViewport) Modifier.width(width).height(height) else Modifier.fillMaxWidth()
            Column(modifier.then(tap).padding(EviloSpacing.Large), verticalArrangement = Arrangement.spacedBy(EviloSpacing.Small)) {
                Text(stringResource(Res.string.source_external_player_description), style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(onClick = {
                    try { uri.openUri(session.externalStreamUrl(stream)) }
                    catch (cancelled: CancellationException) { throw cancelled }
                    catch (failure: Exception) { toasts.show((failure.message ?: failure.toString()).take(2000), title = errorTitle, error = true) }
                }) { Text(stream.title) }
            }
        }
        else -> {
            val page = content.images[address.index]
            val wholePage = settings.fit == ReaderFit.PAGE || settings.crop == ReaderCrop.EDGE
            val chapter = state.chapters.getOrNull(state.chapterIndex ?: -1) ?: return
            val modifier = when {
                wholePage || fixedViewport -> Modifier.width(width).height(height)
                else -> Modifier.fillMaxWidth()
            }
            ReaderPageImage(page.imageUrl, page.headers, images,
                stringResource(Res.string.image_page_description, chapter.title, page.index + 1),
                modifier, width, height, wholePage, page.index + 1, onPluginDetails,
                chapter.title, attempt(address.index), onReload = { onReload(address.index) },
                onTap = onTap, pageFade = pageFade, crop = settings.crop,
                identity = listOf(chapter.id, address.index, settings.fit, settings.crop, settings.layout, settings.direction, width, height, attempt(address.index), zoomRevision),
                fixedViewport = fixedViewport, onZoomed = { onZoomed(address.index, it) })
        }
    }
}

@Composable
private fun ReaderPageImage(url: String?, headers: Map<String, String>, images: SessionImages, description: String,
    modifier: Modifier, width: Dp, height: Dp, wholePage: Boolean, pageNumber: Int, onPluginDetails: (() -> Unit)?,
    chapterTitle: String, attempt: Int, onReload: () -> Unit, onTap: () -> Unit, pageFade: Boolean,
    crop: ReaderCrop, identity: Any, fixedViewport: Boolean, onZoomed: (Boolean) -> Unit) {
    val active = LocalEviloPageActive.current
    var actions by remember(images, url, headers) { mutableStateOf(false) }
    var zoomed by remember(identity) { mutableStateOf(false) }
    val density = LocalDensity.current
    val widthPx = with(density) { width.roundToPx() }
    val heightPx = with(density) { height.roundToPx() }
    val request = remember(url, headers, images, attempt, widthPx, heightPx, wholePage) {
        readerImageRequest(images, url, headers, attempt, widthPx, heightPx, wholePage)
    }
    ReaderImageGestureSurface(identity, active, modifier, onTap, onLongPress = { actions = true },
        onZoomed = { zoomed = it; onZoomed(it) }) {
        val imageModifier = when {
            wholePage -> Modifier.fillMaxSize()
            fixedViewport -> Modifier.width(width).height(height).verticalScroll(rememberScrollState(), enabled = active && !zoomed)
            else -> Modifier.fillMaxWidth()
        }
        EviloAsyncImage(request, images.loader, description, imageModifier, naturalSize = !wholePage,
            contentScale = if (crop == ReaderCrop.EDGE && wholePage) ContentScale.Crop else ContentScale.Fit,
            presentation = ImagePresentation.PAGE, onRetry = onReload, address = url, pageNumber = pageNumber,
            onPluginDetails = onPluginDetails, pageFade = pageFade)
    }
    if (actions && active) ReaderImageActionsSheet(images, request, pageNumber, chapterTitle,
        onDismiss = { actions = false }, onReload = onReload)
}
