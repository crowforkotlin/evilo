package crow.evilo.search

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Persists explicit user queries, never inferred URLs, plugin values or credentials. */
class SearchHistoryStore(
    private val repository: SearchHistoryRepository,
    parentScope: CoroutineScope,
) {
    private val lifetime = SupervisorJob(parentScope.coroutineContext[Job])
    private val scope = CoroutineScope(parentScope.coroutineContext + lifetime)
    private val operations = Mutex()
    private val mutableEntries = MutableStateFlow<Map<SearchHistoryScope, List<String>>>(emptyMap())
    private val mutableInitialized = MutableStateFlow(false)
    private val mutableError = MutableStateFlow<String?>(null)
    val entries = mutableEntries.asStateFlow()
    val initialized = mutableInitialized.asStateFlow()
    val error = mutableError.asStateFlow()
    private val mutations = Channel<(List<SearchHistory>) -> List<SearchHistory>>(64)

    private val worker = scope.launch {
        for (update in mutations) operations.withLock {
            try {
                currentCoroutineContext().ensureActive()
                withContext(NonCancellable) {
                    val saved = repository.updateSearchHistories { SearchHistoryLimits.normalized(update(it)) }
                    publish(saved)
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: Exception) { mutableError.value = detail(failure) }
        }
    }

    suspend fun initialize() = operations.withLock {
        try { publish(repository.searchHistories.first()) }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (failure: Exception) { mutableError.value = detail(failure) }
    }

    fun queries(scope: SearchHistoryScope): List<String> = entries.value[scope].orEmpty()
    fun queries(scope: String): List<String> = SearchHistoryScope.fromKey(scope)?.let(::queries).orEmpty()

    fun record(scope: SearchHistoryScope, query: String) {
        if (!scope.isValid()) return
        val term = SearchHistoryLimits.query(query) ?: return
        enqueue { current ->
            val previous = current.firstOrNull { it.scope == scope }?.queries.orEmpty()
            val next = listOf(term) + previous.filterNot { it.equals(term, ignoreCase = true) }
            listOf(SearchHistory(scope, next.take(SearchHistoryLimits.QUERIES_PER_SCOPE))) + current.filterNot { it.scope == scope }
        }
    }

    fun record(scope: String, query: String) { SearchHistoryScope.fromKey(scope)?.let { record(it, query) } }

    fun remove(scope: SearchHistoryScope, query: String) = enqueue { current ->
        current.map { history ->
            if (history.scope == scope) history.copy(queries = history.queries.filterNot { it.equals(query, ignoreCase = true) }) else history
        }.filter { it.queries.isNotEmpty() }
    }

    fun remove(scope: String, query: String) { SearchHistoryScope.fromKey(scope)?.let { remove(it, query) } }
    fun clear(scope: SearchHistoryScope) = enqueue { current -> current.filterNot { it.scope == scope } }
    fun clear(scope: String) { SearchHistoryScope.fromKey(scope)?.let(::clear) }
    fun clearAll() = enqueue { emptyList() }

    private fun enqueue(update: (List<SearchHistory>) -> List<SearchHistory>) {
        if (lifetime.isActive && mutations.trySend(update).isFailure) {
            mutableError.value = "Search history is busy. Retry the operation."
        }
    }

    private fun publish(saved: List<SearchHistory>) {
        mutableEntries.value = SearchHistoryLimits.normalized(saved).associate { it.scope to it.queries }
        mutableInitialized.value = true
        mutableError.value = null
    }

    suspend fun close() = withContext(NonCancellable) {
        // Stop accepting queries, then persist every mutation already accepted by the channel.
        mutations.close()
        worker.join()
        lifetime.cancelAndJoin()
    }

    private fun detail(failure: Exception): String = (failure.message ?: failure.toString()).take(4000)
}
