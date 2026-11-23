package crow.evilo.feature.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.request.maxBitmapSize
import coil3.size.Dimension
import coil3.size.Size
import crow.evilo.app.SessionImages
import crow.evilo.app.resources.*
import crow.evilo.ui.EviloAsyncImage
import crow.evilo.ui.EviloIcons
import crow.evilo.ui.EviloLayout
import crow.evilo.ui.EviloMotion
import crow.evilo.ui.EviloRetryState
import crow.evilo.ui.EviloSpacing
import crow.evilo.ui.ImagePresentation
import crow.evilo.ui.LocalEviloPageActive
import crow.evilo.ui.LocalEviloToastState
import crow.evilo.ui.eviloColorScheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** Only composed lazy items create approved image requests; no chapter-wide decoding or prefetch. */
@Composable
internal fun ReaderScreen(state: MediaBrowserState, session: MediaSourceSession, images: SessionImages,
    settings: ReaderSettings, onChapter: (Int) -> Unit, onBack: () -> Unit, onClose: () -> Unit,
    onSettings: () -> Unit, onPluginDetails: (() -> Unit)?, onRetry: () -> Unit) {
    val index = state.chapterIndex ?: return
    val chapter = state.chapters.getOrNull(index) ?: return
    val scheme = when (settings.background) {
        ReaderBackground.THEME -> MaterialTheme.colorScheme
        ReaderBackground.LIGHT -> eviloColorScheme(false)
        ReaderBackground.DARK -> eviloColorScheme(true)
    }
    MaterialTheme(colorScheme = scheme) {
        var chrome by rememberSaveable { mutableStateOf(true) }
        val active = LocalEviloPageActive.current
        val unitCount = readerUnitCount(state)
        val position = rememberSaveable { mutableIntStateOf(0) }
        val list = rememberLazyListState()
        val pager = rememberPagerState { unitCount }
        val scope = rememberCoroutineScope()
        val paged = settings.layout == ReaderLayout.PAGED
        val latestPaged by rememberUpdatedState(paged)
        val goTo: (Int) -> Unit = { target ->
            if (active && unitCount > 0) scope.launch {
                val page = target.coerceIn(0, unitCount - 1)
                if (latestPaged) pager.scrollToPage(page) else list.scrollToItem(page)
            }
        }
        // Read scrolling in this collector, not in the screen's composition or image items.
        LaunchedEffect(paged, settings.direction, unitCount) {
            if (unitCount > 0) {
                val retained = position.intValue.coerceIn(0, unitCount - 1)
                if (paged) pager.scrollToPage(retained) else list.scrollToItem(retained)
                snapshotFlow { if (paged) pager.currentPage else list.firstVisibleItemIndex }
                    .distinctUntilChanged().collect { position.intValue = it }
            }
        }
        BoxWithConstraints(Modifier.fillMaxSize().background(scheme.background).onPreviewKeyEvent { event ->
            if (!active || event.type != KeyEventType.KeyDown || unitCount == 0) false
            else {
                val delta = when (event.key) {
                    Key.DirectionDown, Key.PageDown -> 1
                    Key.DirectionUp, Key.PageUp -> -1
                    Key.DirectionRight -> if (settings.direction == ReaderDirection.RIGHT_TO_LEFT) -1 else 1
                    Key.DirectionLeft -> if (settings.direction == ReaderDirection.RIGHT_TO_LEFT) 1 else -1
                    else -> 0
                }
                if (delta == 0) false else { goTo(position.intValue + delta); true }
            }
        }, contentAlignment = Alignment.Center) {
            val viewportWidth = minOf(maxWidth, EviloLayout.ReaderMaxWidth)
            val viewportHeight = maxHeight
            val tap: () -> Unit = { if (active) chrome = !chrome }
            val horizontal = readerUsesHorizontalAxis(settings)
            // Reader direction is explicit and must not be reversed a second time by UI language.
            val entrance = mediaContentEntrance(state.content != null)
            Box(Modifier.width(viewportWidth).fillMaxSize().then(if (state.content != null) entrance else Modifier)) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                val content: @Composable (Int) -> Unit = { unit ->
                    ReaderUnit(state, unit, session, images, settings, viewportWidth, viewportHeight,
                        fixedViewport = paged || horizontal, onTap = tap, onPluginDetails = onPluginDetails)
                }
                when {
                    state.content == null -> Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.Center) {
                        MediaLoadStateTransition(state, false, "reader-load-state") { displayed ->
                            if (displayed.error != null) EviloRetryState(stringResource(Res.string.source_content_failed),
                                stringResource(Res.string.source_load_failed_hint), onRetry, Modifier.padding(EviloSpacing.Large))
                        }
                    }
                    unitCount == 0 -> Text(stringResource(Res.string.source_empty_content), Modifier.padding(EviloSpacing.Large))
                    paged && horizontal -> HorizontalPager(state = pager, modifier = Modifier.width(viewportWidth).fillMaxSize(),
                        reverseLayout = readerReverseLayout(settings), beyondViewportPageCount = 0,
                        userScrollEnabled = active, key = { it }) { content(it) }
                    paged -> VerticalPager(state = pager, modifier = Modifier.width(viewportWidth).fillMaxSize(),
                        beyondViewportPageCount = 0, userScrollEnabled = active, key = { it }) { content(it) }
                    horizontal -> LazyRow(state = list, modifier = Modifier.width(viewportWidth).fillMaxSize(),
                        reverseLayout = readerReverseLayout(settings), userScrollEnabled = active) {
                        items(unitCount, key = { it }) { content(it) }
                    }
                    else -> LazyColumn(state = list, modifier = Modifier.width(viewportWidth).fillMaxSize(), userScrollEnabled = active,
                        contentPadding = PaddingValues(bottom = EviloSpacing.ExtraLarge)) {
                        items(unitCount, key = { it }) { content(it) }
                    }
                }
            }
            }
            AnimatedVisibility(chrome, Modifier.align(Alignment.TopCenter), enter = fadeIn(EviloMotion.componentSpec()),
                exit = fadeOut(EviloMotion.exitSpec())) {
                ReaderToolbar(state.selectedItem?.title.orEmpty(), chapter.title, onBack, onClose, onSettings)
            }
            AnimatedVisibility(chrome, Modifier.align(Alignment.BottomCenter), enter = fadeIn(EviloMotion.componentSpec()),
                exit = fadeOut(EviloMotion.exitSpec())) {
                ReaderControls(state, position, unitCount, goTo, onChapter)
            }
            if (!chrome) IconButton(onClick = { chrome = true }, modifier = Modifier.align(Alignment.BottomEnd).padding(EviloSpacing.Small)) {
                Icon(EviloIcons.Tune, stringResource(Res.string.reader_show_controls), tint = scheme.onBackground)
            }
            if (!chrome && settings.showPageIndicator && unitCount > 0) Surface(Modifier.align(Alignment.BottomCenter).padding(EviloSpacing.Small),
                shape = MaterialTheme.shapes.small, color = scheme.surfaceContainer) {
                ReaderPosition(state, position, unitCount, Modifier.padding(horizontal = EviloSpacing.Small, vertical = EviloSpacing.ExtraSmall))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReaderToolbar(title: String, chapter: String, onBack: () -> Unit, onClose: () -> Unit, onSettings: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = crow.evilo.ui.EviloElevation.AppBar) {
        TopAppBar(title = {
            Column {
                Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                Text(chapter, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }, navigationIcon = { IconButton(onClick = onBack) { Icon(EviloIcons.Back, stringResource(Res.string.source_back)) } },
            actions = {
                IconButton(onClick = onSettings) { Icon(EviloIcons.Settings, stringResource(Res.string.reader_settings)) }
                IconButton(onClick = onClose) { Icon(EviloIcons.Close, stringResource(Res.string.source_disconnect)) }
            }, colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            windowInsets = TopAppBarDefaults.windowInsets)
    }
}

@Composable
private fun ReaderControls(state: MediaBrowserState, position: State<Int>, count: Int, onPage: (Int) -> Unit, onChapter: (Int) -> Unit) {
    val chapter = state.chapterIndex ?: return
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.widthIn(max = EviloLayout.ReaderMaxWidth).fillMaxWidth().padding(horizontal = EviloSpacing.Large)) {
            if (count > 0) {
                ReaderPosition(state, position, count, Modifier.align(Alignment.CenterHorizontally).padding(top = EviloSpacing.Small))
                if (count > 1) ReaderPageSlider(position, count, onPage)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onChapter(chapter - 1) }, enabled = chapter > 0 && !state.busy) {
                    Icon(EviloIcons.Back, stringResource(Res.string.source_previous_chapter))
                }
                if (count > 0) {
                    IconButton(onClick = { onPage(position.value - 1) }, enabled = position.value > 0) {
                        Icon(EviloIcons.Back, stringResource(Res.string.reader_previous_page))
                    }
                    Text(stringResource(Res.string.reader_chapter_position, chapter + 1, state.chapters.size), style = MaterialTheme.typography.labelSmall)
                    IconButton(onClick = { onPage(position.value + 1) }, enabled = position.value + 1 < count) {
                        Icon(EviloIcons.ChevronRight, stringResource(Res.string.reader_next_page))
                    }
                }
                IconButton(onClick = { onChapter(chapter + 1) }, enabled = chapter + 1 < state.chapters.size && !state.busy) {
                    Icon(EviloIcons.ChevronRight, stringResource(Res.string.source_next_chapter))
                }
            }
        }
    }
}

@Composable
private fun ReaderPageSlider(position: State<Int>, count: Int, onPage: (Int) -> Unit) {
    var target by remember { mutableStateOf<Int?>(null) }
    Slider(value = (target ?: position.value).toFloat(), onValueChange = { target = it.toInt() },
        onValueChangeFinished = { target?.let(onPage); target = null }, valueRange = 0f..(count - 1).toFloat())
}

@Composable
private fun ReaderPosition(state: MediaBrowserState, position: State<Int>, count: Int, modifier: Modifier = Modifier) {
    val imageOffset = state.readerTextBlocks.size + state.content?.streams.orEmpty().size
    val unit = position.value.coerceIn(0, count - 1)
    val label = if (unit >= imageOffset && !state.content?.images.isNullOrEmpty())
        stringResource(Res.string.reader_page_position, unit - imageOffset + 1, state.content!!.images.size)
    else stringResource(Res.string.reader_section_position, unit + 1, count)
    Text(label, modifier, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun ReaderUnit(state: MediaBrowserState, unit: Int, session: MediaSourceSession, images: SessionImages,
    settings: ReaderSettings, width: Dp, height: Dp, fixedViewport: Boolean, onTap: () -> Unit, onPluginDetails: (() -> Unit)?) {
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
            val wholePage = settings.fit == ReaderFit.PAGE
            val modifier = when {
                wholePage -> Modifier.width(width).height(height)
                fixedViewport -> Modifier.width(width).height(height).verticalScroll(rememberScrollState())
                else -> Modifier.fillMaxWidth()
            }
            ReaderPageImage(page.imageUrl, page.headers, images,
                stringResource(Res.string.image_page_description, state.chapters[state.chapterIndex!!].title, page.index + 1),
                modifier.then(tap), width, height, wholePage, page.index + 1, onPluginDetails)
        }
    }
}

@Composable
private fun ReaderPageImage(url: String?, headers: Map<String, String>, images: SessionImages, description: String,
    modifier: Modifier, width: Dp, height: Dp, wholePage: Boolean, pageNumber: Int, onPluginDetails: (() -> Unit)?) {
    var attempt by remember(url, headers, images) { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val widthPx = with(density) { width.roundToPx().coerceIn(1, 2048) }
    val heightPx = with(density) { height.roundToPx().coerceIn(1, 2048) }
    val request = remember(url, headers, images, attempt, widthPx, heightPx, wholePage) {
        // Explicit bounded decode size replaces the previous full-resolution Size.ORIGINAL path.
        val decodeWidth = if (wholePage) widthPx else minOf(widthPx, 1024)
        images.request(url, headers, attempt)?.newBuilder()?.size(
            if (wholePage) Size(widthPx, heightPx) else Size(Dimension(decodeWidth), Dimension.Undefined))
            ?.maxBitmapSize(Size(2048, 4096))?.build()
    }
    EviloAsyncImage(request, images.loader, description, modifier, naturalSize = !wholePage, contentScale = ContentScale.Fit,
        presentation = ImagePresentation.PAGE, onRetry = { attempt++ }, address = url, pageNumber = pageNumber, onPluginDetails = onPluginDetails)
}
