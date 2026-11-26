package crow.evilo.feature.reader

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Displayed reading position belongs to the viewport; this state contains committed positions only. */
data class ReaderExperienceState(
    val initialized: Boolean = false,
    val positions: List<ReaderReadingProgress> = emptyList(),
    val guide: ReaderGuideState = ReaderGuideState(),
    val saving: Boolean = false,
    val storageError: Boolean = false,
    /** Host-owned diagnostic: no exception message, provider URL, or token is published. */
    val error: String? = null,
) {
    fun forWork(work: ReaderWorkKey): ReaderReadingProgress? = positions.firstOrNull { it.work == work }
}

/** One app-owned store. Debounce reading movement; explicit guide completion commits immediately. */
class ReaderExperienceStore(
    private val repository: ReaderReadingProgressRepository,
    parentScope: CoroutineScope,
) {
    private val guideRepository = repository as? ReaderGuideRepository
        ?: error("Reader guide persistence is unavailable.")
    private val lifetime = SupervisorJob(parentScope.coroutineContext[Job])
    private val scope = CoroutineScope(parentScope.coroutineContext + lifetime)
    private val mutex = Mutex()
    private val mutable = MutableStateFlow(ReaderExperienceState())
    val state = mutable.asStateFlow()
    private val pending = MutableStateFlow<Map<ReaderWorkKey, ReaderReadingProgress>>(emptyMap())
    private var debounce: Job? = null
    private var restored = false

    suspend fun initialize() = mutex.withLock {
        mutable.update { it.copy(saving = true) }
        try {
            val positions = ReaderProgressLimits.normalized(repository.readerPositions.first())
            val guide = guideRepository.readerGuide.first()
            restored = true
            mutable.update { it.copy(initialized = true, positions = positions, guide = guide,
                storageError = false, error = null) }
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) {
            mutable.update { it.copy(initialized = true, storageError = true, error = "Reader state could not be restored.") }
        } finally { mutable.update { it.copy(saving = false) } }
    }

    fun record(progress: ReaderReadingProgress) {
        if (!lifetime.isActive || !restored) return
        val next = progress.normalized()
        if (!next.isValid()) {
            mutable.update { it.copy(storageError = true, error = "Invalid reader position identifiers.") }
            return
        }
        pending.update { current ->
            // Bound the queue as well as persisted retention. A replacement of one work keeps its newest position.
            (current - next.work + (next.work to next)).entries.sortedByDescending { it.value.updatedAtEpochMillis }
                .take(ReaderProgressLimits.MAX_ENTRIES).associate { it.toPair() }
        }
        debounce?.cancel()
        debounce = scope.launch {
            delay(750)
            if (!mutable.value.storageError) drain()
        }
    }

    fun completeGuide(version: Int = READER_GUIDE_VERSION) {
        if (!lifetime.isActive || !restored || mutable.value.storageError) return
        scope.launch {
            mutex.withLock {
                mutable.update { it.copy(saving = true) }
                try {
                    require(version in 1..1000)
                    withContext(NonCancellable) {
                        guideRepository.completeReaderGuide(version)
                        mutable.update { it.copy(guide = ReaderGuideState(maxOf(it.guide.completedVersion, version)),
                            storageError = false, error = null) }
                    }
                } catch (cancelled: CancellationException) { throw cancelled }
                catch (_: Exception) {
                    mutable.update { it.copy(storageError = true, error = "Reader guide completion could not be saved.") }
                } finally { mutable.update { it.copy(saving = false) } }
            }
        }
    }

    /** Failed writes retain the latest queue; retry must be an explicit host/user action. */
    fun retry() {
        if (!lifetime.isActive) return
        scope.launch {
            initialize()
            if (restored && !mutable.value.storageError) drain()
        }
    }

    private suspend fun drain(): Boolean = mutex.withLock {
        if (!restored) return@withLock false
        mutable.update { it.copy(saving = true) }
        try {
            while (true) {
                val value = pending.value.values.firstOrNull() ?: break
                withContext(NonCancellable) {
                    repository.saveReaderProgress(value)
                    mutable.update { it.copy(positions = ReaderProgressLimits.save(it.positions, value)) }
                    pending.update { if (it[value.work] == value) it - value.work else it }
                }
            }
            mutable.update { it.copy(storageError = false, error = null) }
            true
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) {
            mutable.update { it.copy(storageError = true, error = "Reading position could not be saved.") }
            false
        } finally { mutable.update { it.copy(saving = false) } }
    }

    /** Shutdown drains the last displayed positions before DataStore closes; failure is not hidden. */
    suspend fun close() = withContext(NonCancellable) {
        lifetime.cancelAndJoin()
        if (pending.value.isNotEmpty() && !drain()) error("Reading position could not be saved at shutdown.")
        mutable.update { it.copy(saving = false) }
    }
}
