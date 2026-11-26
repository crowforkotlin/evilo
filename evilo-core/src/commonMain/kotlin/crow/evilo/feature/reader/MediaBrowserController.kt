package crow.evilo.feature.reader

import crow.evilo.architecture.LatestOperation
import crow.evilo.architecture.MviStore
import crow.evilo.model.MediaChapter
import crow.evilo.model.MediaItem
import crow.evilo.model.MediaKind
import crow.evilo.plugin.api.PluginAccessActionKind
import crow.evilo.plugin.api.PluginAccessState
import crow.evilo.plugin.api.PluginAccessStatus
import crow.evilo.plugin.api.PluginCredentialReference
import crow.evilo.plugin.api.PluginFilterScope
import crow.evilo.plugin.api.PluginFilterValue
import crow.evilo.plugin.api.PluginOperation
import crow.evilo.plugin.api.PluginOperationKind
import crow.evilo.plugin.api.resolvePluginFilters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

class MediaBrowserController(private val session: MediaSourceSession, kind: MediaKind, parentScope: CoroutineScope,
    private val preparationDispatcher: CoroutineDispatcher = Dispatchers.Default) :
    MviStore<MediaBrowserState, MediaBrowserIntent> {
    private val mutableState = MutableStateFlow(MediaBrowserState(kind))
    override val state = mutableState.asStateFlow()
    private val operations = LatestOperation(parentScope)
    private var closed = false
    private val credentials = mutableMapOf<String, PluginCredentialReference>()
    private var credentialRevision = 0L

    /** A successful grant means host session authorization, not provider login verification. */
    fun grantCredential(actionId: String, accountId: String, secret: String) {
        if (closed) return
        val configurable = session as? ConfigurableMediaSourceSession ?: error("Session access is unavailable.")
        val requirement = configurable.configuration.actions.firstOrNull { it.id == actionId }?.requirementId
            ?: error("Unknown access action.")
        val reference = configurable.grantCredential(actionId, accountId, secret)
        credentials.put(requirement, reference)?.let(configurable::revokeCredential)
        credentialRevision++
        val ready = PluginAccessState(requirement, PluginAccessStatus.READY, actionId = actionId)
        publishCredentialState(requirement, ready)
    }

    /** Revoke only this requirement's session grant; no account/token values are exposed to Compose. */
    fun revokeCredential(requirementId: String) {
        if (closed) return
        val configurable = session as? ConfigurableMediaSourceSession ?: error("Session access is unavailable.")
        val requirement = configurable.configuration.access.firstOrNull { it.id == requirementId }
            ?: error("Unknown access requirement.")
        credentials[requirementId]?.let { reference ->
            configurable.revokeCredential(reference)
            credentials.remove(requirementId)
        }
        credentialRevision++
        val action = configurable.configuration.actions.firstOrNull { it.id == requirement.actionId }
        publishCredentialState(requirementId, PluginAccessState(requirementId,
            if (action?.kind == PluginAccessActionKind.SESSION_TOKEN) PluginAccessStatus.MISSING else PluginAccessStatus.UNSUPPORTED,
            actionId = requirement.actionId))
    }

    private fun publishCredentialState(requirement: String, access: PluginAccessState) {
        fun List<PluginAccessState>.updated() = filterNot { it.requirementId == requirement } + access
        mutableState.update { current -> current.copy(access = current.access.updated(),
            authorizedRequirements = credentials.keys.toSet(),
            catalogue = current.catalogue.copy(access = current.catalogue.access.updated()),
            searchResults = current.searchResults.copy(access = current.searchResults.access.updated())) }
    }

    private fun operation(kind: PluginOperationKind, item: MediaItem? = null, chapter: MediaChapter? = null,
        query: String = "", page: Int = 1, providerFilters: Map<String, PluginFilterValue>? = null): PluginOperation =
        PluginOperation(kind, state.value.kind, query, page, item, chapter,
            filters = providerFilters ?: resolvePluginFilters(session.pluginConfiguration, state.value.filters, PluginFilterScope.PROVIDER),
            credentialRefs = credentials.toMap())

    /** Apply access reports only to the exact grants used by the operation that produced them. */
    private fun publishAccess(reported: List<PluginAccessState>, request: PluginOperation, revision: Long) {
        if (revision != credentialRevision) return
        val configurable = session as? ConfigurableMediaSourceSession
        reported.filter { it.status == PluginAccessStatus.EXPIRED }.forEach { access ->
            val reference = request.credentialRefs[access.requirementId]
            if (reference != null && credentials[access.requirementId] == reference) {
                configurable?.revokeCredential(reference)
                credentials.remove(access.requirementId)
                publishCredentialState(access.requirementId, access)
            }
        }
        val ready = credentials.keys.filter { id -> reported.none { it.requirementId == id } }.map { id ->
            PluginAccessState(id, PluginAccessStatus.READY,
                actionId = session.pluginConfiguration.access.firstOrNull { it.id == id }?.actionId)
        }
        mutableState.update { it.copy(access = reported + ready, authorizedRequirements = credentials.keys.toSet()) }
    }

    override fun dispatch(intent: MediaBrowserIntent) {
        if (closed) return
        when (intent) {
            is MediaBrowserIntent.Search -> searchCatalogue(intent.query)
            MediaBrowserIntent.OpenSearch -> openSearch()
            is MediaBrowserIntent.EditSearch -> if (state.value.page == MediaBrowserPage.SEARCH)
                mutableState.update { it.copy(searchDraft = intent.query.take(200)) }
            is MediaBrowserIntent.SubmitSearch -> submitSearch(intent.query)
            MediaBrowserIntent.RefreshList -> refreshList()
            is MediaBrowserIntent.ApplyFilters -> applyFilters(intent.values)
            MediaBrowserIntent.LoadMore -> loadMore()
            is MediaBrowserIntent.OpenItem -> openItem(intent.item)
            is MediaBrowserIntent.OpenChapter -> openChapter(intent.index)
            MediaBrowserIntent.Retry -> retry()
            MediaBrowserIntent.Back -> back()
        }
    }

    private fun retainList(state: MediaBrowserState): MediaBrowserState = when (state.page) {
        MediaBrowserPage.CATALOG -> state.copy(catalogue = state.listSnapshot())
        MediaBrowserPage.SEARCH -> state.copy(searchResults = state.listSnapshot())
        else -> state
    }

    private fun listRequest(query: String, filters: Map<String, PluginFilterValue>, page: Int) = MediaListRequest(
        MediaListIdentity(query, resolvePluginFilters(session.pluginConfiguration, filters,
            PluginFilterScope.PROVIDER).immutableValues()), page)

    private fun requestList(request: MediaListRequest, begin: (MediaBrowserState) -> MediaBrowserState = { it }) {
        replace(begin = { retainList(begin(it).copy(query = request.identity.query, listRequest = request)) }) {
            fetchSearch(request)
        }
    }

    private fun searchCatalogue(query: String) {
        val normalized = query.trim().take(200)
        val current = state.value
        val catalogue = if (current.page == MediaBrowserPage.CATALOG) current.listSnapshot() else current.catalogue
        requestList(listRequest(normalized, catalogue.filters, 1), begin = {
            retainList(it).showList(MediaBrowserPage.CATALOG, catalogue)
        })
    }

    private fun openSearch() {
        if (state.value.page != MediaBrowserPage.CATALOG) return
        replace(busy = false, clearError = false, begin = { current ->
            retainList(current).showList(MediaBrowserPage.SEARCH, current.searchResults)
        }) {}
    }

    private fun submitSearch(query: String) {
        if (state.value.page != MediaBrowserPage.SEARCH) return
        val normalized = query.trim().take(200)
        val current = state.value
        mutableState.update { it.copy(searchDraft = normalized) }
        // Refresh/Retry have separate intents: confirming the same committed identity never replaces it.
        if (current.searchSubmitted && normalized == current.query) return
        requestList(listRequest(normalized, current.filters, 1), begin = {
            it.copy(searchSubmitted = true, searchDraft = normalized)
        })
    }

    private fun refreshList() {
        val current = state.value
        if (current.page !in listPages || current.busy || current.page == MediaBrowserPage.SEARCH && !current.searchSubmitted) return
        requestList(listRequest(current.query, current.filters, 1))
    }

    private fun applyFilters(values: Map<String, PluginFilterValue>) {
        val current = state.value
        if (current.page !in listPages) return
        val resolved = resolvePluginFilters(session.pluginConfiguration, values).immutableValues()
        if (resolved == current.filters) return
        val before = resolvePluginFilters(session.pluginConfiguration, current.filters, PluginFilterScope.PROVIDER)
        val after = resolvePluginFilters(session.pluginConfiguration, resolved, PluginFilterScope.PROVIDER)
        if (before == after || current.page == MediaBrowserPage.SEARCH && !current.searchSubmitted) {
            mutableState.update { retainList(it.copy(filters = resolved)) }
        } else requestList(listRequest(current.query, resolved, 1), begin = { it.copy(filters = resolved) })
    }

    private fun loadMore() {
        val current = state.value
        if (current.page !in listPages || current.busy || current.error != null ||
            current.page == MediaBrowserPage.SEARCH && !current.searchSubmitted || !current.hasNextPage ||
            current.searchPage <= 0 || current.searchPage == Int.MAX_VALUE) return
        val request = listRequest(current.query, current.filters, current.searchPage + 1)
        if (current.itemsIdentity != request.identity) return
        requestList(request)
    }

    private fun openItem(item: MediaItem) {
        val current = state.value
        val origin = when (current.page) {
            MediaBrowserPage.SEARCH -> MediaBrowserPage.SEARCH
            MediaBrowserPage.DETAILS, MediaBrowserPage.READER -> current.listOrigin
            MediaBrowserPage.CATALOG -> MediaBrowserPage.CATALOG
        }
        replace(begin = { retainList(it).copy(page = MediaBrowserPage.DETAILS, listOrigin = origin,
            selectedItem = item, chapters = emptyList(), chapterIndex = null, requestedChapterIndex = null, content = null,
            readerTextBlocks = emptyList(), detailsLoaded = false, access = emptyList()) }) {
            val request = operation(PluginOperationKind.DETAILS, item = item)
            val revision = credentialRevision
            val result = session.source.execute(request)
            currentCoroutineContext().ensureActive()
            publishAccess(result.access, request, revision)
            val details = result.details ?: if (result.access.any { it.status != PluginAccessStatus.READY })
                error("This work requires account access.") else error("The provider returned no work details.")
            mutableState.update { it.copy(selectedItem = details, detailsLoaded = true) }
            fetchChapters(details)
        }
    }

    private suspend fun fetchChapters(item: MediaItem) {
        val request = operation(PluginOperationKind.CHAPTERS, item = item)
        val revision = credentialRevision
        val result = session.source.execute(request)
        currentCoroutineContext().ensureActive()
        publishAccess(result.access, request, revision)
        mutableState.update { it.copy(chapters = result.chapters) }
        if (result.access.any { it.status != PluginAccessStatus.READY } && result.chapters.isEmpty())
            error("Chapter access needs attention.")
    }

    private fun openChapter(index: Int) {
        val current = state.value
        if (current.busy && current.page == MediaBrowserPage.READER) return
        val chapter = current.chapters.getOrNull(index) ?: return
        val retainContent = current.page == MediaBrowserPage.READER && current.content != null
        replace(begin = { it.copy(page = MediaBrowserPage.READER, requestedChapterIndex = index,
            chapterIndex = if (retainContent) it.chapterIndex else index,
            content = if (retainContent) it.content else null,
            readerTextBlocks = if (retainContent) it.readerTextBlocks else emptyList()) }) {
            val request = operation(PluginOperationKind.CONTENT, item = current.selectedItem, chapter = chapter)
            val revision = credentialRevision
            val result = session.source.execute(request)
            currentCoroutineContext().ensureActive()
            publishAccess(result.access, request, revision)
            val content = result.content ?: if (result.access.any { it.status != PluginAccessStatus.READY })
                error("This chapter requires account access.") else error("The provider returned no chapter content.")
            val blocks = withContext(preparationDispatcher) { readerTextBlocks(content.text.orEmpty()) }
            currentCoroutineContext().ensureActive()
            mutableState.update { it.copy(chapterIndex = index, requestedChapterIndex = null,
                content = content, readerTextBlocks = blocks) }
        }
    }

    private fun retry() {
        val current = state.value
        if (current.busy) return
        when (current.page) {
            MediaBrowserPage.CATALOG, MediaBrowserPage.SEARCH -> {
                if (current.page == MediaBrowserPage.SEARCH && !current.searchSubmitted) return
                requestList(current.listRequest ?: listRequest(current.query, current.filters, 1))
            }
            MediaBrowserPage.DETAILS -> current.selectedItem?.let { item ->
                if (current.detailsLoaded) replace { fetchChapters(item) } else openItem(item)
            }
            MediaBrowserPage.READER -> (current.requestedChapterIndex ?: current.chapterIndex)?.let(::openChapter)
        }
    }

    private fun back() {
        if (state.value.page == MediaBrowserPage.CATALOG) return
        replace(busy = false, clearError = false, begin = { retainList(it).backDestination() ?: it }) {}
    }

    override suspend fun close() = withContext(NonCancellable) {
        if (closed) return@withContext
        closed = true
        operations.close()
        credentials.clear()
        session.close()
    }

    private suspend fun fetchSearch(request: MediaListRequest) {
        val operation = operation(PluginOperationKind.SEARCH, query = request.identity.query, page = request.page,
            providerFilters = request.identity.providerFilters)
        val revision = credentialRevision
        val result = session.source.execute(operation)
        currentCoroutineContext().ensureActive()
        publishAccess(result.access, operation, revision)
        // Access-only failures must not overwrite the successful visible list or its source page.
        if (result.access.any { it.status != PluginAccessStatus.READY } && result.items.isEmpty())
            error("Catalogue access needs attention.")
        mutableState.update { current ->
            if (current.listRequest != request) current else retainList(current.copy(searchPage = request.page,
                items = (if (request.page == 1) result.items else current.items + result.items).distinctBy { it.id },
                hasNextPage = result.hasNextPage, itemsIdentity = request.identity))
        }
    }

    private fun replace(busy: Boolean = true, clearError: Boolean = true,
        begin: (MediaBrowserState) -> MediaBrowserState = { it }, block: suspend () -> Unit) {
        if (closed) return
        operations.launch(
            onStart = { mutableState.update { current ->
                val next = begin(current)
                retainList(next.copy(busy = busy, error = if (clearError) null else next.error))
            } },
            onFailure = { failure -> mutableState.update { retainList(it.copy(error = (failure.message ?: failure.toString()).take(4000))) } },
            onFinish = { mutableState.update { retainList(it.copy(busy = false)) } },
            block = block,
        )
    }

    private fun Map<String, PluginFilterValue>.immutableValues() = mapValues { (_, value) ->
        value.copy(choiceIds = value.choiceIds.toList())
    }.toMap()

    private companion object {
        val listPages = setOf(MediaBrowserPage.CATALOG, MediaBrowserPage.SEARCH)
    }
}
