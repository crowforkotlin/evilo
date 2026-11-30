package crow.evilo.feature.reader

import crow.evilo.architecture.LatestOperation
import crow.evilo.architecture.MviStore
import crow.evilo.architecture.closeResources
import crow.evilo.model.MediaChapter
import crow.evilo.model.MediaId
import crow.evilo.model.MediaItem
import crow.evilo.model.MediaKind
import crow.evilo.plugin.api.PluginAccessActionKind
import crow.evilo.plugin.api.PluginAccessState
import crow.evilo.plugin.api.PluginAccessStatus
import crow.evilo.plugin.api.PluginCredentialReference
import crow.evilo.plugin.api.PluginFilterOptionQuery
import crow.evilo.plugin.api.PluginFilterOptions
import crow.evilo.plugin.api.PluginFilterScope
import crow.evilo.plugin.api.PluginFilterSurface
import crow.evilo.plugin.api.PluginFilterValue
import crow.evilo.plugin.api.PluginInteractionEffect
import crow.evilo.plugin.api.PluginInteractionLocation
import crow.evilo.plugin.api.PluginInteractionRequest
import crow.evilo.plugin.api.PluginInteractionSubmission
import crow.evilo.plugin.api.PluginOperation
import crow.evilo.plugin.api.PluginOperationKind
import crow.evilo.plugin.api.forFilterSurface
import crow.evilo.plugin.api.resolvePluginFilterOptionDraft
import crow.evilo.plugin.api.resolvePluginFilters
import crow.evilo.plugin.api.validatePluginFilterOptionsResult
import crow.evilo.plugin.api.validatePluginFormSubmission
import crow.evilo.plugin.api.validatePluginInteractionRequest
import crow.evilo.plugin.api.validatePluginInteractionResult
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
    private val interactionOperations = LatestOperation(parentScope)
    private val mutableInteraction = MutableStateFlow(PluginInteractionState())
    val interaction = mutableInteraction.asStateFlow()
    private var interactionRequest: PluginInteractionRequest? = null
    private var interactionOrigin: InteractionOrigin? = null
    private var interactionContext = ""
    private var interactionPageRevision = 0L
    private var closed = false
    private val credentials = mutableMapOf<String, PluginCredentialReference>()
    private var credentialRevision = 0L

    /** A successful grant means host session authorization, not provider login verification. */
    fun grantCredential(actionId: String, accountId: String, secret: String) {
        if (closed || interactionRequest != null) return
        val configurable = session as? ConfigurableMediaSourceSession ?: error("Session access is unavailable.")
        val requirement = configurable.configuration.actions.firstOrNull { it.id == actionId }?.requirementId
            ?: error("Unknown access action.")
        val reference = configurable.grantCredential(actionId, accountId, secret)
        val replaced = credentials.put(requirement, reference)
        credentialRevision++
        if (replaced != null) {
            configurable.revokeCredential(replaced)
            discardAccountResults()
        } else {
            operations.cancel()
            invalidateLists()
            mutableState.update { it.copy(busy = false) }
        }
        val ready = PluginAccessState(requirement, PluginAccessStatus.READY, actionId = actionId)
        publishCredentialState(requirement, ready)
    }

    /** Revoke only this requirement's session grant; no account/token values are exposed to Compose. */
    fun revokeCredential(requirementId: String) {
        if (closed || interactionRequest != null) return
        val configurable = session as? ConfigurableMediaSourceSession ?: error("Session access is unavailable.")
        val requirement = configurable.configuration.access.firstOrNull { it.id == requirementId }
            ?: error("Unknown access requirement.")
        val reference = credentials[requirementId] ?: return
        configurable.revokeCredential(reference)
        credentials.remove(requirementId)
        credentialRevision++
        discardAccountResults()
        val action = configurable.configuration.actions.firstOrNull { it.id == requirement.actionId }
        publishCredentialState(requirementId, PluginAccessState(requirementId,
            if (action?.kind == PluginAccessActionKind.SESSION_TOKEN) PluginAccessStatus.MISSING else PluginAccessStatus.UNSUPPORTED,
            actionId = requirement.actionId))
        loadInvalidatedList()
    }

    private fun publishCredentialState(requirement: String, access: PluginAccessState) {
        fun List<PluginAccessState>.updated() = filterNot { it.requirementId == requirement } + access
        mutableState.update { current -> current.copy(access = current.access.updated(),
            authorizedRequirements = credentials.keys.toSet(),
            accessBeforeReader = if (current.page == MediaBrowserPage.READER) current.accessBeforeReader.updated() else emptyList(),
            catalogue = current.catalogue.copy(access = current.catalogue.access.updated()),
            searchResults = current.searchResults.copy(access = current.searchResults.access.updated())) }
    }

    private fun filterSurface(page: MediaBrowserPage): PluginFilterSurface? =
        page.filterSurface()?.takeIf { session.pluginConfiguration.scopedGroups.isNotEmpty() }

    private fun operation(kind: PluginOperationKind, item: MediaItem? = null, chapter: MediaChapter? = null,
        query: String = "", page: Int = 1, providerFilters: Map<String, PluginFilterValue>? = null,
        filterSurface: PluginFilterSurface? = filterSurface(state.value.listOrigin)): PluginOperation =
        PluginOperation(kind, state.value.kind, query, page, item, chapter,
            filters = providerFilters ?: resolvePluginFilters(session.pluginConfiguration.forFilterSurface(filterSurface),
                state.value.filters, PluginFilterScope.PROVIDER),
            credentialRefs = credentials.toMap(), filterSurface = filterSurface)

    suspend fun queryFilterOptions(surface: PluginFilterSurface, query: PluginFilterOptionQuery,
        draft: Map<String, PluginFilterValue>): PluginFilterOptions {
        check(!closed && surface == filterSurface(state.value.page)) { "This filter surface is no longer open." }
        val configuration = session.pluginConfiguration.forFilterSurface(surface)
        val filters = resolvePluginFilterOptionDraft(configuration, query, draft)
        val revision = credentialRevision
        val response = session.source.execute(PluginOperation(PluginOperationKind.FILTER_OPTIONS, state.value.kind,
            filters = filters, credentialRefs = credentials.toMap(), filterSurface = surface, filterOptionQuery = query))
        currentCoroutineContext().ensureActive()
        check(!closed && surface == filterSurface(state.value.page) && revision == credentialRevision) { "The filter context changed." }
        return requireNotNull(response.filterOptions).also {
            validatePluginFilterOptionsResult(query, filters[query.fieldId]?.choiceIds.orEmpty(), it)
        }
    }

    /** Returns false when media from this request must not be published. */
    private fun publishAccess(reported: List<PluginAccessState>, request: PluginOperation, revision: Long): Boolean {
        if (revision != credentialRevision) return false
        val configurable = session as? ConfigurableMediaSourceSession
        val expired = reported.filter { access ->
            val reference = request.credentialRefs[access.requirementId]
            access.status == PluginAccessStatus.EXPIRED && reference != null && credentials[access.requirementId] == reference
        }
        if (expired.isNotEmpty()) {
            expired.forEach { access -> credentials.remove(access.requirementId)?.let { configurable?.revokeCredential(it) } }
            credentialRevision++
            discardAccountResults()
            // The originating work or chapter was discarded. Keep only the session-wide expiry notices.
            expired.forEach { publishCredentialState(it.requirementId, it) }
            return false
        }
        val ready = credentials.keys.filter { id -> reported.none { it.requirementId == id } }.map { id ->
            PluginAccessState(id, PluginAccessStatus.READY,
                actionId = session.pluginConfiguration.access.firstOrNull { it.id == id }?.actionId)
        }
        mutableState.update { retainList(it.copy(access = reported + ready, authorizedRequirements = credentials.keys.toSet())) }
        return true
    }

    private fun discardAccountResults() {
        operations.cancel()
        closeInteraction()
        invalidateLists(accountChanged = true)
    }

    private fun invalidateLists(accountChanged: Boolean = false) {
        fun MediaListSnapshot.invalidated() = copy(searchPage = 0, items = emptyList(), hasNextPage = false,
            error = null, listRequest = null, itemsIdentity = null, needsReload = true,
            filters = if (accountChanged) emptyMap() else filters,
            access = if (accountChanged) emptyList() else access)
        mutableState.update { value ->
            val current = retainList(value)
            val catalog = current.catalogue.invalidated()
            val search = current.searchResults.invalidated()
            val origin = current.page.takeIf { it in listPages } ?: current.listOrigin
            val invalidated = current.copy(catalogue = catalog, searchResults = search,
                accountGeneration = if (accountChanged) current.accountGeneration + 1 else current.accountGeneration)
            if (accountChanged || current.page in listPages)
                invalidated.showList(origin, if (origin == MediaBrowserPage.SEARCH) search else catalog)
            else invalidated
        }
    }

    private fun loadInvalidatedList() {
        if (state.value.listNeedsReload) refreshList()
    }

    override fun dispatch(intent: MediaBrowserIntent) {
        if (closed) return
        if (interactionRequest != null) {
            when (intent) {
                is MediaBrowserIntent.SubmitInteraction -> submitInteraction(intent)
                MediaBrowserIntent.RetryInteractionOpen -> retryInteractionOpen()
                MediaBrowserIntent.CloseInteraction, MediaBrowserIntent.Back -> {
                    val screen = mutableInteraction.value.screen
                    if (screen == null || !screen.busy || screen.page == null) closeInteraction()
                }
                else -> Unit
            }
            return
        }
        when (intent) {
            is MediaBrowserIntent.OpenInteraction -> openInteraction(intent)
            is MediaBrowserIntent.SubmitInteraction, MediaBrowserIntent.CloseInteraction, MediaBrowserIntent.RetryInteractionOpen -> Unit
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

    private fun openInteraction(intent: MediaBrowserIntent.OpenInteraction) {
        val current = state.value
        if (current.busy) return
        val configuration = session.pluginConfiguration
        val entry = configuration.entries.singleOrNull { it.id == intent.entryId && intent.location in it.locations } ?: return
        val allowed = when (intent.location) {
            PluginInteractionLocation.CATALOG -> intent.requirementId == null && current.page == MediaBrowserPage.CATALOG
            PluginInteractionLocation.SEARCH -> intent.requirementId == null && current.page == MediaBrowserPage.SEARCH
            PluginInteractionLocation.WORK_DETAILS -> intent.requirementId == null && current.page == MediaBrowserPage.DETAILS && current.selectedItem != null
            PluginInteractionLocation.ACCESS -> configuration.access.any {
                it.id == intent.requirementId && it.interactionEntryId == entry.id
            } && current.access.any { it.requirementId == intent.requirementId && it.status !in setOf(PluginAccessStatus.READY, PluginAccessStatus.UNSUPPORTED) }
        }
        if (!allowed) return
        val origin = current.interactionOrigin()
        val request = PluginInteractionRequest(entry.id, intent.location, intent.requirementId,
            workId = origin.workId, chapterId = origin.chapterId)
        validatePluginInteractionRequest(configuration, request)
        interactionRequest = request
        interactionOrigin = origin
        mutableInteraction.value = PluginInteractionState(screen = PluginInteractionScreenState(entry))
        executeInteraction(request)
    }

    private fun submitInteraction(intent: MediaBrowserIntent.SubmitInteraction) {
        val request = interactionRequest ?: return
        val screen = mutableInteraction.value.screen ?: return
        val page = screen.page ?: return
        if (screen.busy || screen.pageRevision != intent.pageRevision) return
        val values = intent.values.mapValues { (_, value) -> value.copy(choiceIds = value.choiceIds.toList()) }
        try {
            validatePluginFormSubmission(page, intent.actionId, values)
        } catch (_: IllegalArgumentException) {
            mutableInteraction.update { it.copy(screen = screen.copy(failure = PluginInteractionFailure.INVALID_INPUT)) }
            return
        }
        executeInteraction(request.copy(submission = PluginInteractionSubmission(page.id, intent.actionId, values, interactionContext)))
    }

    private fun retryInteractionOpen() {
        val screen = mutableInteraction.value.screen ?: return
        if (!screen.busy && screen.page == null && screen.failure == PluginInteractionFailure.REQUEST)
            interactionRequest?.let(::executeInteraction)
    }

    private fun executeInteraction(request: PluginInteractionRequest) {
        val origin = interactionOrigin ?: return
        val revision = credentialRevision
        interactionOperations.launch(
            onStart = { mutableInteraction.update { it.copy(screen = it.screen?.copy(busy = true, failure = null)) } },
            onFailure = { mutableInteraction.update { it.copy(screen = it.screen?.copy(failure = PluginInteractionFailure.REQUEST)) } },
            onFinish = { mutableInteraction.update { it.copy(screen = it.screen?.copy(busy = false)) } },
        ) {
            val result = session.source.execute(PluginOperation(PluginOperationKind.INTERACTION, state.value.kind,
                credentialRefs = credentials.toMap(), interaction = request))
            currentCoroutineContext().ensureActive()
            if (origin != state.value.interactionOrigin() || revision != credentialRevision) {
                closeInteraction()
                return@launch
            }
            val returned = requireNotNull(result.interaction)
            validatePluginInteractionResult(returned)
            val page = returned.page
            if (page != null) {
                interactionContext = page.context
                val pageRevision = ++interactionPageRevision
                mutableInteraction.update { it.copy(screen = it.screen?.copy(page = page.copy(context = ""), pageRevision = pageRevision)) }
            } else {
                val completion = checkNotNull(returned.completion)
                check(request.submission != null || completion.effect == PluginInteractionEffect.NONE)
                clearInteractionContext()
                mutableInteraction.value = PluginInteractionState(completionMessage = completion.message)
                when (completion.effect) {
                    PluginInteractionEffect.NONE -> Unit
                    PluginInteractionEffect.REFRESH_LIST -> {
                        invalidateLists()
                        loadInvalidatedList()
                    }
                    PluginInteractionEffect.RETRY_ORIGIN -> when (request.location) {
                        PluginInteractionLocation.ACCESS -> retry()
                        PluginInteractionLocation.WORK_DETAILS -> { state.value.selectedItem?.let(::openItem); Unit }
                        PluginInteractionLocation.CATALOG, PluginInteractionLocation.SEARCH -> refreshList()
                    }
                }
            }
        }
    }

    fun clearInteractionMessage() {
        mutableInteraction.update { it.copy(completionMessage = null) }
    }

    fun dismissDisconnectedInteraction() {
        closeInteraction()
    }

    private fun closeInteraction() {
        interactionOperations.cancel()
        clearInteractionContext()
        mutableInteraction.value = PluginInteractionState()
    }

    private fun clearInteractionContext() {
        interactionRequest = null
        interactionOrigin = null
        interactionContext = ""
    }

    private data class InteractionOrigin(val page: MediaBrowserPage, val workId: MediaId?, val chapterId: String?)

    private fun MediaBrowserState.interactionOrigin(): InteractionOrigin = InteractionOrigin(page, selectedItem?.id,
        if (page == MediaBrowserPage.READER) (requestedChapterIndex ?: chapterIndex)?.let { chapters.getOrNull(it)?.id } else null)

    private fun retainList(state: MediaBrowserState): MediaBrowserState = when (state.page) {
        MediaBrowserPage.CATALOG -> state.copy(catalogue = state.listSnapshot())
        MediaBrowserPage.SEARCH -> state.copy(searchResults = state.listSnapshot())
        else -> state
    }

    private fun listRequest(query: String, filters: Map<String, PluginFilterValue>, page: Int,
        destination: MediaBrowserPage = state.value.page): MediaListRequest {
        val surface = filterSurface(destination)
        val provider = resolvePluginFilters(session.pluginConfiguration.forFilterSurface(surface), filters,
            PluginFilterScope.PROVIDER).immutableValues()
        return MediaListRequest(MediaListIdentity(query, provider, surface), page)
    }

    private fun requestList(request: MediaListRequest, begin: (MediaBrowserState) -> MediaBrowserState = { it }) {
        replace(begin = { begin(it).copy(query = request.identity.query, listRequest = request, listNeedsReload = false) }) {
            fetchSearch(request)
        }
    }

    private fun searchCatalogue(query: String) {
        val normalized = query.trim().take(200)
        val current = state.value
        val catalogue = if (current.page == MediaBrowserPage.CATALOG) current.listSnapshot() else current.catalogue
        requestList(listRequest(normalized, catalogue.filters, 1, MediaBrowserPage.CATALOG), begin = {
            retainList(it).showList(MediaBrowserPage.CATALOG, catalogue)
        })
    }

    private fun openSearch() {
        if (state.value.page != MediaBrowserPage.CATALOG) return
        replace(busy = false, clearError = false, begin = { current ->
            retainList(current).showList(MediaBrowserPage.SEARCH, current.searchResults)
        }) {}
        loadInvalidatedList()
    }

    private fun submitSearch(query: String) {
        if (state.value.page != MediaBrowserPage.SEARCH) return
        val normalized = query.trim().take(200)
        val current = state.value
        mutableState.update { it.copy(searchDraft = normalized) }
        // Refresh/Retry have separate intents: confirming the same committed identity never replaces it.
        if (current.searchSubmitted && normalized == current.query && !current.listNeedsReload) return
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
        val configuration = session.pluginConfiguration.forFilterSurface(filterSurface(current.page))
        val resolved = resolvePluginFilters(configuration, values).immutableValues()
        if (resolved == current.filters) return
        val before = resolvePluginFilters(configuration, current.filters, PluginFilterScope.PROVIDER)
        val after = resolvePluginFilters(configuration, resolved, PluginFilterScope.PROVIDER)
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
            readerTextBlocks = emptyList(), detailsLoaded = false, access = emptyList(), accessBeforeReader = emptyList()) }) {
            val request = operation(PluginOperationKind.DETAILS, item = item)
            val revision = credentialRevision
            val result = session.source.execute(request)
            currentCoroutineContext().ensureActive()
            if (!publishAccess(result.access, request, revision)) return@replace
            val details = result.details ?: if (result.access.any { it.status != PluginAccessStatus.READY })
                error("This work requires an action from the plugin.") else error("The provider returned no work details.")
            mutableState.update { it.copy(selectedItem = details, detailsLoaded = true) }
            fetchChapters(details)
        }
    }

    private suspend fun fetchChapters(item: MediaItem) {
        val request = operation(PluginOperationKind.CHAPTERS, item = item)
        val revision = credentialRevision
        val result = session.source.execute(request)
        currentCoroutineContext().ensureActive()
        if (!publishAccess(result.access, request, revision)) return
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
            readerTextBlocks = if (retainContent) it.readerTextBlocks else emptyList(), access = emptyList(),
            accessBeforeReader = if (it.page == MediaBrowserPage.READER) it.accessBeforeReader else it.access) }) {
            val request = operation(PluginOperationKind.CONTENT, item = current.selectedItem, chapter = chapter)
            val revision = credentialRevision
            val result = session.source.execute(request)
            currentCoroutineContext().ensureActive()
            if (!publishAccess(result.access, request, revision)) return@replace
            val content = result.content ?: if (result.access.any { it.status != PluginAccessStatus.READY })
                error("This chapter requires an action from the plugin.") else error("The provider returned no chapter content.")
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
        loadInvalidatedList()
    }

    override suspend fun close() = withContext(NonCancellable) {
        if (closed) return@withContext
        closed = true
        closeInteraction()
        interactionOperations.close()
        operations.close()
        val configurable = session as? ConfigurableMediaSourceSession
        val references = credentials.values.toList()
        credentials.clear()
        val revoke = references.map { reference -> suspend {
            // If the owning installation was closed first, its credential store is already gone.
            try { configurable?.revokeCredential(reference) } catch (_: PluginSessionClosedException) { }
            Unit
        } }
        closeResources(*revoke.toTypedArray(), { session.close() })
    }

    private suspend fun fetchSearch(request: MediaListRequest) {
        val operation = operation(PluginOperationKind.SEARCH, query = request.identity.query, page = request.page,
            providerFilters = request.identity.providerFilters, filterSurface = request.identity.filterSurface)
        val revision = credentialRevision
        val result = session.source.execute(operation)
        currentCoroutineContext().ensureActive()
        if (!publishAccess(result.access, operation, revision)) return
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
