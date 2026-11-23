@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package crow.evilo.font

import crow.evilo.network.ktor.BoundedHttpTransport
import crow.evilo.storage.EviloPreferences
import crow.evilo.storage.EviloPreferencesRepository
import crow.evilo.storage.MemoryDataStore
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okio.ByteString.Companion.toByteString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FontSettingsStoreTest {
    private val font = FontCatalog.fonts.first { !it.isSystem }
    private fun fontBytes() = ByteArray(font.size.toInt()).apply { this[1] = 1 }

    @Test
    fun downloadDoesNotApplyAndSelectionAndFilesRestoreAfterReopen() = runTest {
        val bytes = fontBytes()
        val saved = MemoryDataStore(EviloPreferences())
        val preferences = EviloPreferencesRepository(saved)
        val files = TestFiles()
        var decoded = 0
        val loader = object : FontLoader {
            override suspend fun prepare(font: EviloFont, bytes: ByteArray) { decoded++ }
        }
        val http = BoundedHttpTransport(HttpClient(MockEngine { respond(ByteReadChannel(bytes)) }), requestTimeoutMillis = 0)
        val store = FontSettingsStore(preferences, files, loader, http, backgroundScope)
        try {
            store.initialize()
            store.dispatch(FontSettingsIntent.Download(font.id))
            runCurrent()
            assertTrue(font.id in store.state.value.readyIds)
            assertEquals(FontCatalog.SYSTEM_ID, store.state.value.selectedId)
            assertEquals(FontCatalog.SYSTEM_ID, saved.data.first().selectedFontId)
            assertEquals(bytes.toByteString().sha256().hex(), saved.data.first().downloadedFontDigests[font.id])
            store.dispatch(FontSettingsIntent.Apply(font.id))
            runCurrent()
            assertEquals(font.id, preferences.currentSettings().selectedFontId)
            store.close()
            val reopened = FontSettingsStore(preferences, files, loader, http, backgroundScope)
            try {
                reopened.initialize()
                assertEquals(font.id, reopened.state.value.selectedId)
                assertEquals(2, decoded)
                reopened.dispatch(FontSettingsIntent.Apply(FontCatalog.SYSTEM_ID))
                runCurrent()
                assertEquals(FontCatalog.SYSTEM_ID, preferences.currentSettings().selectedFontId)
                assertTrue(font.id in reopened.state.value.readyIds)
            } finally { reopened.close() }
        } finally { store.close(); http.close() }
    }

    @Test
    fun cancelledDownloadsPublishNoFileOrPreferenceAndKeepEarlierErrors() = runTest {
        var fail = true
        val http = BoundedHttpTransport(HttpClient(MockEngine {
            if (fail) respond("failure", HttpStatusCode.ServiceUnavailable) else awaitCancellation()
        }), requestTimeoutMillis = 0)
        val saved = MemoryDataStore(EviloPreferences())
        val files = TestFiles()
        val store = FontSettingsStore(EviloPreferencesRepository(saved), files, NoOpLoader, http, backgroundScope)
        try {
            store.initialize()
            store.dispatch(FontSettingsIntent.Download(font.id))
            runCurrent()
            val error = store.state.value.errors[font.id]
            assertTrue(error?.contains("503") == true)
            fail = false
            store.dispatch(FontSettingsIntent.Download(font.id))
            runCurrent()
            assertEquals(font.id, store.state.value.downloadingId)
            store.dispatch(FontSettingsIntent.CancelDownload(font.id))
            runCurrent()
            assertNull(store.state.value.downloadingId)
            assertEquals(error, store.state.value.errors[font.id])
            assertTrue(files.values.isEmpty())
            assertTrue(saved.data.first().downloadedFontDigests.isEmpty())
            assertFalse(font.id in store.state.value.readyIds)
        } finally { store.close(); http.close() }
    }

    @Test
    fun invalidOrMissingStoredFontFallsBackWithoutErasingItsPreferenceOrError() = runTest {
        val bytes = fontBytes()
        val saved = MemoryDataStore(EviloPreferences(selectedFontId = font.id,
            downloadedFontDigests = mapOf(font.id to bytes.toByteString().sha256().hex())))
        val files = TestFiles().apply { values[font.id] = bytes.copyOf().apply { this[10] = 1 } }
        val http = BoundedHttpTransport(HttpClient(MockEngine { error("Startup must not download fonts.") }), requestTimeoutMillis = 0)
        val store = FontSettingsStore(EviloPreferencesRepository(saved), files, NoOpLoader, http, backgroundScope)
        try {
            store.initialize()
            assertEquals(FontCatalog.SYSTEM_ID, store.state.value.selectedId)
            assertTrue(store.state.value.errors.getValue(font.id).contains("changed"))
            assertEquals(font.id, saved.data.first().selectedFontId)
            files.values.clear()
            store.dispatch(FontSettingsIntent.Refresh)
            runCurrent()
            assertTrue(store.state.value.errors.getValue(font.id).contains("missing"))
        } finally { store.close(); http.close() }
    }

    @Test
    fun fileWriteAndPlatformDecodeFailuresNeverMarkFontReady() = runTest {
        val bytes = fontBytes()
        val http = BoundedHttpTransport(HttpClient(MockEngine { respond(ByteReadChannel(bytes)) }), requestTimeoutMillis = 0)
        val files = TestFiles().apply { failWrites = true }
        val saved = MemoryDataStore(EviloPreferences())
        val store = FontSettingsStore(EviloPreferencesRepository(saved), files, NoOpLoader, http, backgroundScope)
        try {
            store.initialize()
            store.dispatch(FontSettingsIntent.Download(font.id))
            runCurrent()
            assertEquals("Disk full.", store.state.value.errors[font.id])
            assertFalse(font.id in store.state.value.readyIds)
            assertTrue(saved.data.first().downloadedFontDigests.isEmpty())
        } finally { store.close() }
        val failingLoader = object : FontLoader {
            override suspend fun prepare(font: EviloFont, bytes: ByteArray) { error("Font decoder rejected outlines.") }
        }
        val decode = FontSettingsStore(EviloPreferencesRepository(saved), files, failingLoader, http, backgroundScope)
        try {
            decode.initialize()
            decode.dispatch(FontSettingsIntent.Download(font.id))
            runCurrent()
            assertEquals("Font decoder rejected outlines.", decode.state.value.errors[font.id])
            assertTrue(files.values.isEmpty())
        } finally { decode.close(); http.close() }
    }

    private object NoOpLoader : FontLoader {
        override suspend fun prepare(font: EviloFont, bytes: ByteArray) = Unit
    }
    private class TestFiles : FontFiles {
        val values = mutableMapOf<String, ByteArray>()
        var failWrites = false
        override suspend fun read(font: EviloFont): ByteArray? = values[font.id]
        override suspend fun write(font: EviloFont, bytes: ByteArray) {
            check(!failWrites) { "Disk full." }
            values[font.id] = bytes
        }
    }
}
