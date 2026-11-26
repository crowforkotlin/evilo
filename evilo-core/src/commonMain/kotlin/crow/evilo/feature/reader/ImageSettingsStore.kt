@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
package crow.evilo.feature.reader

import crow.evilo.architecture.MviStore
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber

@Serializable
data class ImageSettings(
    @ProtoNumber(1) val readerPrefetchPages: Int = 0,
    @ProtoNumber(2) val showPreview: Boolean = true,
    @ProtoNumber(3) val pageFade: Boolean = true,
    @ProtoNumber(4) val memoryCacheMiB: Int = 32,
) {
    fun isValid() = readerPrefetchPages in listOf(0, 2, 4) && memoryCacheMiB in listOf(16, 32, 64)
}
interface ImageSettingsRepository {
    val imageSettings: Flow<ImageSettings>
    suspend fun setImageSettings(settings: ImageSettings)
}
data class ImageSettingsState(val settings: ImageSettings = ImageSettings(), val initialized: Boolean = false,
    val saving: Boolean = false, val storageError: Boolean = false)
sealed interface ImageSettingsIntent {
    data object Reload : ImageSettingsIntent
    data class Prefetch(val pages: Int) : ImageSettingsIntent
    data class Preview(val enabled: Boolean) : ImageSettingsIntent
    data class Fade(val enabled: Boolean) : ImageSettingsIntent
    data class CacheBudget(val mebibytes: Int) : ImageSettingsIntent
}
class ImageSettingsStore(private val repository: ImageSettingsRepository, parentScope: CoroutineScope) : MviStore<ImageSettingsState, ImageSettingsIntent> {
    private val lifetime = SupervisorJob(parentScope.coroutineContext[Job])
    private val scope = CoroutineScope(parentScope.coroutineContext + lifetime)
    private val mutex = Mutex()
    private val mutable = MutableStateFlow(ImageSettingsState())
    override val state = mutable.asStateFlow()
    suspend fun initialize() = mutex.withLock {
        try {
            val saved = repository.imageSettings.first()
            require(saved.isValid())
            mutable.value = ImageSettingsState(saved, initialized = true)
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { mutable.update { it.copy(initialized = true, storageError = true) } }
    }
    override fun dispatch(intent: ImageSettingsIntent) {
        if (!lifetime.isActive || mutable.value.saving) return
        if (intent == ImageSettingsIntent.Reload) { scope.launch { initialize() }; return }
        if (!mutable.value.initialized || mutable.value.storageError) return
        val next = when (intent) {
            is ImageSettingsIntent.Prefetch -> mutable.value.settings.copy(readerPrefetchPages = intent.pages)
            is ImageSettingsIntent.Preview -> mutable.value.settings.copy(showPreview = intent.enabled)
            is ImageSettingsIntent.Fade -> mutable.value.settings.copy(pageFade = intent.enabled)
            is ImageSettingsIntent.CacheBudget -> mutable.value.settings.copy(memoryCacheMiB = intent.mebibytes)
            ImageSettingsIntent.Reload -> return
        }
        if (!next.isValid()) return
        mutable.update { it.copy(saving = true) }
        scope.launch {
            mutex.withLock {
                try { withContext(NonCancellable) {
                    repository.setImageSettings(next)
                    mutable.update { it.copy(settings = next, storageError = false) }
                } } catch (cancelled: CancellationException) { throw cancelled }
                catch (_: Exception) { mutable.update { it.copy(storageError = true) } }
                finally { mutable.update { it.copy(saving = false) } }
            }
        }
    }
    override suspend fun close() { lifetime.cancelAndJoin() }
}
