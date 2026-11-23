package crow.evilo.feature.reader

import crow.evilo.architecture.MviStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class ReaderSettingsState(
    val settings: ReaderSettings = ReaderSettings(),
    val initialized: Boolean = false,
    val saving: Boolean = false,
    val storageError: Boolean = false,
    val error: String? = null,
)

sealed interface ReaderSettingsIntent {
    data object Reload : ReaderSettingsIntent
    data class Layout(val value: ReaderLayout) : ReaderSettingsIntent
    data class Direction(val value: ReaderDirection) : ReaderSettingsIntent
    data class Fit(val value: ReaderFit) : ReaderSettingsIntent
    data class Background(val value: ReaderBackground) : ReaderSettingsIntent
    data class PageIndicator(val value: Boolean) : ReaderSettingsIntent
    data class TextSize(val value: Int) : ReaderSettingsIntent
    data class TextLineHeight(val value: Int) : ReaderSettingsIntent
    data class TextMargin(val value: Int) : ReaderSettingsIntent
}

/** Publish settings only after the host preference transaction commits. */
class ReaderSettingsStore(
    private val repository: ReaderSettingsRepository,
    parentScope: CoroutineScope,
) : MviStore<ReaderSettingsState, ReaderSettingsIntent> {
    private val lifetime = SupervisorJob(parentScope.coroutineContext[Job])
    private val scope = CoroutineScope(parentScope.coroutineContext + lifetime)
    private val mutex = Mutex()
    private val mutable = MutableStateFlow(ReaderSettingsState())
    override val state = mutable.asStateFlow()

    suspend fun initialize() = mutex.withLock {
        try {
            val restored = repository.readerSettings.first().normalized()
            mutable.update { it.copy(settings = restored, initialized = true, storageError = false, error = null) }
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (failure: Exception) { mutable.update { it.copy(initialized = true, storageError = true, error = detail(failure)) } }
    }

    override fun dispatch(intent: ReaderSettingsIntent) {
        if (!lifetime.isActive || mutable.value.saving) return
        if (intent == ReaderSettingsIntent.Reload) {
            scope.launch { initialize() }
            return
        }
        if (!mutable.value.initialized || mutable.value.storageError) return
        mutable.update { it.copy(saving = true) }
        scope.launch {
            mutex.withLock {
                try {
                    val next = when (intent) {
                        is ReaderSettingsIntent.Layout -> mutable.value.settings.copy(layout = intent.value)
                        is ReaderSettingsIntent.Direction -> mutable.value.settings.copy(direction = intent.value)
                        is ReaderSettingsIntent.Fit -> mutable.value.settings.copy(fit = intent.value)
                        is ReaderSettingsIntent.Background -> mutable.value.settings.copy(background = intent.value)
                        is ReaderSettingsIntent.PageIndicator -> mutable.value.settings.copy(showPageIndicator = intent.value)
                        is ReaderSettingsIntent.TextSize -> mutable.value.settings.copy(textSizeSp = intent.value)
                        is ReaderSettingsIntent.TextLineHeight -> mutable.value.settings.copy(textLineHeightPercent = intent.value)
                        is ReaderSettingsIntent.TextMargin -> mutable.value.settings.copy(textMarginDp = intent.value)
                        ReaderSettingsIntent.Reload -> return@withLock
                    }.normalized()
                    // An in-flight DataStore commit and the published setting must agree at shutdown.
                    withContext(NonCancellable) {
                        repository.setReaderSettings(next)
                        mutable.update { it.copy(settings = next, storageError = false, error = null) }
                    }
                } catch (cancelled: CancellationException) { throw cancelled }
                catch (failure: Exception) { mutable.update { it.copy(storageError = true, error = detail(failure)) } }
                finally { mutable.update { it.copy(saving = false) } }
            }
        }
    }

    override suspend fun close() = withContext(NonCancellable) {
        lifetime.cancelAndJoin()
        mutable.update { it.copy(saving = false) }
    }

    private fun detail(failure: Exception): String = (failure.message ?: failure.toString()).take(4000)
}
