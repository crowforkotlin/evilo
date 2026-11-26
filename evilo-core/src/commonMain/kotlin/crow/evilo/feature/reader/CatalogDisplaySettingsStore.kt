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

data class CatalogDisplaySettingsState(
    val preferences: CatalogDisplayPreferences = CatalogDisplayPreferences(),
    val initialized: Boolean = false,
    val saving: Boolean = false,
    val error: String? = null,
)

sealed interface CatalogDisplaySettingsIntent {
    data object Reload : CatalogDisplaySettingsIntent
    data class UseGlobal(val installationKey: String, val enabled: Boolean) : CatalogDisplaySettingsIntent
    data class Update(val installationKey: String, val value: CatalogDisplaySettings) : CatalogDisplaySettingsIntent
}

class CatalogDisplaySettingsStore(
    private val repository: CatalogDisplaySettingsRepository,
    parentScope: CoroutineScope,
) : MviStore<CatalogDisplaySettingsState, CatalogDisplaySettingsIntent> {
    private val lifetime = SupervisorJob(parentScope.coroutineContext[Job])
    private val scope = CoroutineScope(parentScope.coroutineContext + lifetime)
    private val mutex = Mutex()
    private val mutable = MutableStateFlow(CatalogDisplaySettingsState())
    override val state = mutable.asStateFlow()

    suspend fun initialize() = mutex.withLock {
        try {
            val preferences = repository.catalogDisplayPreferences.first()
            mutable.update { it.copy(preferences = preferences, initialized = true, error = null) }
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (failure: Exception) { mutable.update { it.copy(initialized = true, error = detail(failure)) } }
    }

    override fun dispatch(intent: CatalogDisplaySettingsIntent) {
        if (!lifetime.isActive || mutable.value.saving) return
        if (intent == CatalogDisplaySettingsIntent.Reload) {
            scope.launch { initialize() }
            return
        }
        if (!mutable.value.initialized || mutable.value.error != null) return
        mutable.update { it.copy(saving = true) }
        scope.launch {
            mutex.withLock {
                try {
                    withContext(NonCancellable) {
                        val saved = repository.updateCatalogDisplayPreferences { current ->
                            when (intent) {
                                is CatalogDisplaySettingsIntent.UseGlobal -> {
                                    require(intent.installationKey.isNotBlank()) { "A source-qualified installation key is required." }
                                    val overrides = if (intent.enabled) current.overrides - intent.installationKey
                                        else current.overrides + (intent.installationKey to current.effective(intent.installationKey))
                                    current.copy(overrides = overrides)
                                }
                                is CatalogDisplaySettingsIntent.Update -> {
                                    require(intent.value.isValid()) { "Invalid catalog display settings." }
                                    if (current.usesGlobal(intent.installationKey)) current.copy(global = intent.value)
                                    else current.copy(overrides = current.overrides + (intent.installationKey to intent.value))
                                }
                                CatalogDisplaySettingsIntent.Reload -> current
                            }
                        }
                        mutable.update { it.copy(preferences = saved, error = null) }
                    }
                } catch (cancelled: CancellationException) { throw cancelled }
                catch (failure: Exception) { mutable.update { it.copy(error = detail(failure)) } }
                finally { mutable.update { it.copy(saving = false) } }
            }
        }
    }

    override suspend fun close() = withContext(NonCancellable) { lifetime.cancelAndJoin() }
    private fun detail(failure: Exception): String = (failure.message ?: failure.toString()).take(2000)
}
