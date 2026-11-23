package crow.evilo.font

import crow.evilo.architecture.MviStore
import crow.evilo.network.ktor.BoundedHttpTransport
import crow.evilo.storage.EviloPreferencesRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okio.ByteString.Companion.toByteString

data class FontSettingsState(
    val catalog: List<EviloFont> = FontCatalog.fonts,
    val initialized: Boolean = false,
    val selectedId: String = FontCatalog.SYSTEM_ID,
    val readyIds: Set<String> = setOf(FontCatalog.SYSTEM_ID),
    val downloadingId: String? = null,
    val progress: Float = 0f,
    val applyingId: String? = null,
    val errors: Map<String, String> = emptyMap(),
    val storageError: String? = null,
)

sealed interface FontSettingsIntent {
    data object Refresh : FontSettingsIntent
    data class Download(val id: String) : FontSettingsIntent
    data class CancelDownload(val id: String) : FontSettingsIntent
    data class Apply(val id: String) : FontSettingsIntent
}

/** One bounded download at a time. Downloading never changes the selected font. */
class FontSettingsStore(
    private val preferences: EviloPreferencesRepository,
    private val files: FontFiles,
    private val loader: FontLoader,
    private val transport: BoundedHttpTransport,
    parentScope: CoroutineScope,
) : MviStore<FontSettingsState, FontSettingsIntent> {
    private val lifetime = SupervisorJob(parentScope.coroutineContext[Job])
    private val scope = CoroutineScope(parentScope.coroutineContext + lifetime)
    private val mutable = MutableStateFlow(FontSettingsState())
    override val state = mutable.asStateFlow()
    private val operations = Mutex()
    private var download: Job? = null
    private var downloadId: String? = null

    suspend fun initialize() = operations.withLock { restore() }

    private suspend fun restore() {
        try {
            val saved = preferences.currentSettings()
            val ready = mutableSetOf(FontCatalog.SYSTEM_ID)
            val failures = mutable.value.errors.toMutableMap()
            for (font in FontCatalog.fonts.filterNot { it.isSystem }) {
                val digest = saved.downloadedFontDigests[font.id] ?: continue
                try {
                    val bytes = files.read(font) ?: error("Downloaded font file is missing. Download it again.")
                    verify(font, bytes)
                    check(bytes.toByteString().sha256().hex() == digest) { "Downloaded font file changed. Download it again." }
                    loader.prepare(font, bytes)
                    ready += font.id
                    failures.remove(font.id)
                } catch (cancelled: CancellationException) { throw cancelled }
                catch (failure: Exception) { failures[font.id] = detail(failure) }
            }
            val selected = saved.selectedFontId.takeIf { it in ready } ?: FontCatalog.SYSTEM_ID
            if (FontCatalog.find(saved.selectedFontId) == null)
                failures[saved.selectedFontId] = "The saved font is no longer in the catalog. Using SYSTEM DEFAULT."
            mutable.update { it.copy(initialized = true, selectedId = selected, readyIds = ready, errors = failures, storageError = null) }
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (failure: Exception) {
            mutable.update { it.copy(initialized = true, storageError = detail(failure)) }
        }
    }

    override fun dispatch(intent: FontSettingsIntent) {
        if (!lifetime.isActive) return
        when (intent) {
            FontSettingsIntent.Refresh -> scope.launch { operations.withLock { restore() } }
            is FontSettingsIntent.CancelDownload -> if (downloadId == intent.id) download?.cancel()
            is FontSettingsIntent.Apply -> scope.launch {
                operations.withLock {
                    val font = FontCatalog.find(intent.id) ?: return@withLock
                    if (font.id !in mutable.value.readyIds) return@withLock
                    mutable.update { it.copy(applyingId = font.id) }
                    try {
                        currentCoroutineContext().ensureActive()
                        // Once DataStore starts a commit, keep selection and persisted preference together.
                        withContext(NonCancellable) {
                            preferences.selectFont(font.id)
                            mutable.update { it.copy(selectedId = font.id, errors = it.errors - font.id, storageError = null) }
                        }
                    } catch (cancelled: CancellationException) { throw cancelled }
                    catch (failure: Exception) { mutable.update { it.copy(errors = it.errors + (font.id to detail(failure))) } }
                    finally { mutable.update { it.copy(applyingId = null) } }
                }
            }
            is FontSettingsIntent.Download -> {
                val font = FontCatalog.find(intent.id) ?: return
                if (font.isSystem || download != null || font.id in mutable.value.readyIds) return
                downloadId = font.id
                mutable.update { it.copy(downloadingId = font.id, progress = 0f) }
                download = scope.launch(start = kotlinx.coroutines.CoroutineStart.LAZY) {
                    try {
                        // Whole redirect chain and semaphore waiting share this wall-clock deadline.
                        val bytes = withTimeout(120_000) {
                            transport.download(font.downloadUrl!!, FontCatalog.MAX_FONT_BYTES, FontCatalog::approvesDownloadUrl) { received ->
                                mutable.update { it.copy(progress = (received.toFloat() / font.size).coerceIn(0f, 1f)) }
                            }
                        }
                        verify(font, bytes)
                        loader.prepare(font, bytes)
                        currentCoroutineContext().ensureActive()
                        operations.withLock {
                            // File first, metadata second: a failed write never marks the font as ready.
                            withContext(NonCancellable) {
                                files.write(font, bytes)
                                preferences.recordDownloadedFont(font.id, bytes.toByteString().sha256().hex())
                                mutable.update { it.copy(readyIds = it.readyIds + font.id, errors = it.errors - font.id) }
                            }
                        }
                    } catch (cancelled: kotlinx.coroutines.TimeoutCancellationException) {
                        mutable.update { it.copy(errors = it.errors + (font.id to "Font download timed out after 120 seconds.")) }
                    } catch (cancelled: CancellationException) { throw cancelled }
                    catch (failure: Exception) { mutable.update { it.copy(errors = it.errors + (font.id to detail(failure))) } }
                    finally {
                        mutable.update { it.copy(downloadingId = null, progress = 0f) }
                        downloadId = null
                        download = null
                    }
                }
                download?.start()
            }
        }
    }

    override suspend fun close() { lifetime.cancelAndJoin() }

    private fun verify(font: EviloFont, bytes: ByteArray) {
        check(bytes.size.toLong() == font.size) { "Font size mismatch: expected ${font.size}, received ${bytes.size} bytes." }
        val tag = bytes.take(4).map { it.toInt() and 255 }
        check(tag == listOf(0, 1, 0, 0) || bytes.copyOfRange(0, 4).decodeToString() in listOf("OTTO", "true", "ttcf")) {
            "The response is not a TrueType or OpenType font."
        }
    }

    private fun detail(failure: Exception): String = (failure.message ?: failure.toString()).take(4000)
}
