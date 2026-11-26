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
import kotlin.coroutines.ContinuationInterceptor
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okio.ByteString.Companion.toByteString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FontSettingsStoreTest {
    private val testSize = 64
    private val testUrl = "https://gitee.com/natsuki486/fonts/releases/download/v1.0.0/Test.ttf"

    private fun fontBytes() = ByteArray(testSize).apply { this[1] = 1 }
    private fun testCatalog() = FontCatalog.parseManifest(testManifest(), testLock())!!
    private fun testFont() = testCatalog().fonts.first { it.id == "test-font" }

    /**
     * MockEngine defaults to a real dispatcher, which leaves background downloads suspended
     * past runCurrent(). Pin it to the test scheduler so dispatch/runCurrent is deterministic.
     */
    private fun TestScope.http(engine: MockEngine): BoundedHttpTransport {
        engine.config.dispatcher = backgroundScope.coroutineContext[ContinuationInterceptor] as? CoroutineDispatcher
            ?: error("Test scope has no dispatcher")
        return BoundedHttpTransport(HttpClient(engine), requestTimeoutMillis = 0)
    }

    @Test
    fun manifestSyncAddsARemoteFontAndCachesBothDocuments() = runTest {
        val digest = fontBytes().toByteString().sha256().hex()
        val manifest = """
            {
              "schemaVersion": 2,
              "mirrors": ["https://gitee.com/natsuki486/fonts/releases/download/{tag}/{file}"],
              "fonts": [
                {
                  "id": "remote-font",
                  "files": [ { "fileName": "Remote.ttf", "tag": "v1.0.0" } ],
                  "i18n": { "en": { "name": "Remote", "author": "Author", "desc": "Remote font" } }
                }
              ]
            }
        """.trimIndent()
        val lock = """
            {
              "schemaVersion": 2,
              "files": { "remote-font/Remote.ttf": { "size": $testSize, "sha256": "$digest", "weight": 400 } }
            }
        """.trimIndent()
        val http = http(MockEngine { request ->
            val body = when {
                request.url.encodedPath.endsWith(".sig") -> "fixture-signature"
                request.url.encodedPath.endsWith("fonts.lock.json") -> lock
                else -> manifest
            }
            respond(ByteReadChannel(body.encodeToByteArray()))
        })
        val saved = MemoryDataStore(EviloPreferences())
        val store = FontSettingsStore(EviloPreferencesRepository(saved), TestFiles(), NoOpLoader, http, backgroundScope, testCatalog(), { _, _, signature -> signature == "fixture-signature" })
        try {
            store.initialize()
            store.startCatalogSync()
            runCurrent()
            assertTrue(store.state.value.catalog.any { it.id == "remote-font" },
                "catalog=${store.state.value.catalog.map { it.id }}")
            assertEquals(manifest, saved.data.first().fontManifest)
            assertEquals(lock, saved.data.first().fontLock)
        } finally { store.close(); http.close() }
    }

    @Test
    fun downloadDoesNotApplyAndSelectionAndFilesRestoreAfterReopen() = runTest {
        val font = testFont()
        val bytes = fontBytes()
        val saved = MemoryDataStore(EviloPreferences())
        val preferences = EviloPreferencesRepository(saved)
        val files = TestFiles()
        var decoded = 0
        val loader = object : FontLoader {
            override suspend fun prepare(font: EviloFont, bytes: ByteArray) { decoded++ }
        }
        val http = http(MockEngine { respond(ByteReadChannel(bytes)) })
        val store = FontSettingsStore(preferences, files, loader, http, backgroundScope, testCatalog())
        try {
            store.initialize()
            store.dispatch(FontSettingsIntent.Download(font.id))
            runCurrent()
            assertTrue(font.id in store.state.value.readyIds, "errors=${store.state.value.errors}")
            assertEquals(FontCatalog.SYSTEM_ID, store.state.value.selectedId)
            assertEquals(FontCatalog.SYSTEM_ID, saved.data.first().selectedFontId)
            assertEquals(bytes.toByteString().sha256().hex(), saved.data.first().downloadedFontDigests[font.id])
            store.dispatch(FontSettingsIntent.Apply(font.id))
            runCurrent()
            assertEquals(font.id, preferences.currentSettings().selectedFontId)
            store.close()
            val reopened = FontSettingsStore(preferences, files, loader, http, backgroundScope, testCatalog())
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
        val font = testFont()
        var fail = true
        val http = http(MockEngine {
            if (fail) respond("failure", HttpStatusCode.ServiceUnavailable) else awaitCancellation()
        })
        val saved = MemoryDataStore(EviloPreferences())
        val files = TestFiles()
        val store = FontSettingsStore(EviloPreferencesRepository(saved), files, NoOpLoader, http, backgroundScope, testCatalog())
        try {
            store.initialize()
            store.dispatch(FontSettingsIntent.Download(font.id))
            runCurrent()
            val error = store.state.value.errors[font.id]
            assertTrue(error?.contains("503") == true, "error=$error")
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
        val font = testFont()
        val bytes = fontBytes()
        val saved = MemoryDataStore(EviloPreferences(selectedFontId = font.id,
            downloadedFontDigests = mapOf(font.id to bytes.toByteString().sha256().hex())))
        val files = TestFiles().apply { values[font.sha256] = bytes.copyOf().apply { this[10] = 1 } }
        val http = http(MockEngine { error("No manifest in this test.") })
        val store = FontSettingsStore(EviloPreferencesRepository(saved), files, NoOpLoader, http, backgroundScope, testCatalog())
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
        val font = testFont()
        val bytes = fontBytes()
        val http = http(MockEngine { respond(ByteReadChannel(bytes)) })
        val files = TestFiles().apply { failWrites = true }
        val saved = MemoryDataStore(EviloPreferences())
        val store = FontSettingsStore(EviloPreferencesRepository(saved), files, NoOpLoader, http, backgroundScope, testCatalog())
        try {
            store.initialize()
            store.dispatch(FontSettingsIntent.Download(font.id))
            runCurrent()
            assertTrue(store.state.value.errors.getValue(font.id).contains("file write failed"), "errors=${store.state.value.errors}")
            assertFalse(font.id in store.state.value.readyIds)
            assertTrue(saved.data.first().downloadedFontDigests.isEmpty())
        } finally { store.close() }
        val failingLoader = object : FontLoader {
            override suspend fun prepare(font: EviloFont, bytes: ByteArray) { error("Font decoder rejected outlines.") }
        }
        val decode = FontSettingsStore(EviloPreferencesRepository(saved), files, failingLoader, http, backgroundScope, testCatalog())
        try {
            decode.initialize()
            decode.dispatch(FontSettingsIntent.Download(font.id))
            runCurrent()
            assertTrue(decode.state.value.errors.getValue(font.id).contains("platform decode failed"))
            assertTrue(files.values.isEmpty())
        } finally { decode.close(); http.close() }
    }

    @Test
    fun retryRegistersVerifiedSavedBytesAfterPreferenceFailureWithoutDownloadingAgain() = runTest {
        val font = testFont()
        val memory = MemoryDataStore(EviloPreferences())
        var rejectCommit = true
        val persistence = object : androidx.datastore.core.DataStore<EviloPreferences> {
            override val data = memory.data
            override suspend fun updateData(transform: suspend (EviloPreferences) -> EviloPreferences): EviloPreferences {
                if (rejectCommit) error("Private storage path must not reach diagnostics")
                return memory.updateData(transform)
            }
        }
        var requests = 0
        val http = http(MockEngine { requests++; respond(ByteReadChannel(fontBytes())) })
        val files = TestFiles()
        val store = FontSettingsStore(EviloPreferencesRepository(persistence), files, NoOpLoader, http, backgroundScope, testCatalog())
        try {
            store.initialize()
            store.dispatch(FontSettingsIntent.Download(font.id))
            runCurrent()
            assertEquals(1, requests)
            assertTrue(font.sha256 in files.values)
            assertFalse(font.id in store.state.value.readyIds)
            assertTrue(store.state.value.errors.getValue(font.id).contains("preferences commit failed"))
            assertFalse(store.state.value.errors.getValue(font.id).contains("Private storage path"))
            assertTrue(memory.data.first().downloadedFontDigests.isEmpty())
            rejectCommit = false
            store.dispatch(FontSettingsIntent.Download(font.id))
            runCurrent()
            assertEquals(1, requests)
            assertTrue(font.id in store.state.value.readyIds)
            assertEquals(font.sha256, memory.data.first().downloadedFontDigests[font.id])
            assertNull(store.state.value.errors[font.id])
            assertEquals(FontCatalog.SYSTEM_ID, store.state.value.selectedId)
        } finally { store.close(); http.close() }
    }

    @Test
    fun corruptSavedRevisionCannotAvoidTheMirrorAndChecksumChecks() = runTest {
        val font = testFont()
        val files = TestFiles().apply { values[font.sha256] = fontBytes().apply { this[10] = 1 } }
        var requests = 0
        val http = http(MockEngine { requests++; respond(ByteReadChannel(fontBytes())) })
        val store = FontSettingsStore(EviloPreferencesRepository(MemoryDataStore(EviloPreferences())), files, NoOpLoader,
            http, backgroundScope, testCatalog())
        try {
            store.initialize()
            store.dispatch(FontSettingsIntent.Download(font.id))
            runCurrent()
            assertEquals(1, requests)
            assertTrue(font.id in store.state.value.readyIds)
            assertEquals(font.sha256, files.values.getValue(font.sha256).toByteString().sha256().hex())
        } finally { store.close(); http.close() }
    }

    @Test
    fun changedDigestPreservesAppliedRevisionUntilExplicitApplyIncludingReopen() = runTest {
        val old = testFont()
        val updatedBytes = fontBytes().apply { this[10] = 7 }
        val updated = old.copy(files = old.files.map { it.copy(sha256 = updatedBytes.toByteString().sha256().hex(), weight = 500) })
        val files = TestFiles().apply { values[old.sha256] = fontBytes() }
        val saved = MemoryDataStore(EviloPreferences(selectedFontId = old.id,
            selectedFontMetadata = FontCatalog.encodeStoredFont(old),
            downloadedFontDigests = mapOf(old.id to old.sha256),
            downloadedFontMetadata = mapOf(old.id to FontCatalog.encodeStoredFont(old))))
        val preferences = EviloPreferencesRepository(saved)
        val http = http(MockEngine { respond(ByteReadChannel(updatedBytes)) })
        val updatedCatalog = FontCatalog.Snapshot(listOf(FontCatalog.find("system")!!, updated), FontCatalog.RELEASE_URL)
        val store = FontSettingsStore(preferences, files, NoOpLoader, http, backgroundScope, updatedCatalog)
        try {
            store.initialize()
            assertEquals(old, store.state.value.selectedFont)
            assertTrue(old.id in store.state.value.updateIds)
            store.dispatch(FontSettingsIntent.Download(old.id))
            runCurrent()
            assertEquals(old, store.state.value.selectedFont)
            assertEquals(updated, store.state.value.readyFonts[old.id])
            assertFalse(old.id in store.state.value.updateIds)
            assertTrue(old.sha256 in files.values)
            val reopened = FontSettingsStore(preferences, files, NoOpLoader, http, backgroundScope, updatedCatalog)
            try {
                reopened.initialize()
                assertEquals(old, reopened.state.value.selectedFont)
                reopened.dispatch(FontSettingsIntent.Apply(old.id))
                runCurrent()
                assertEquals(updated, reopened.state.value.selectedFont)
                assertEquals(FontCatalog.encodeStoredFont(updated), saved.data.first().selectedFontMetadata)
            } finally { reopened.close() }
        } finally { store.close(); http.close() }
    }

    @Test
    fun removedAndMetadataOnlyChangedFontsKeepTheirVerifiedDownloadedRevision() = runTest {
        val font = testFont()
        val saved = MemoryDataStore(EviloPreferences(selectedFontId = font.id,
            selectedFontMetadata = FontCatalog.encodeStoredFont(font),
            downloadedFontDigests = mapOf(font.id to font.sha256),
            downloadedFontMetadata = mapOf(font.id to FontCatalog.encodeStoredFont(font))))
        val files = TestFiles().apply { values[font.sha256] = fontBytes() }
        val http = http(MockEngine { error("No request expected") })
        val metadataOnly = FontCatalog.Snapshot(listOf(FontCatalog.find("system")!!, font.copy(name = "Renamed",
            files = font.files.map { it.copy(urls = listOf(testUrl.replace("v1.0.0", "v2.0.0"))) })), FontCatalog.RELEASE_URL)
        val store = FontSettingsStore(EviloPreferencesRepository(saved), files, NoOpLoader, http, backgroundScope, metadataOnly)
        try {
            store.initialize()
            assertEquals(font, store.state.value.selectedFont)
            assertTrue(store.state.value.updateIds.isEmpty())
        } finally { store.close() }
        val removed = FontSettingsStore(EviloPreferencesRepository(saved), files, NoOpLoader, http, backgroundScope,
            FontCatalog.Snapshot(listOf(FontCatalog.find("system")!!), FontCatalog.RELEASE_URL))
        try {
            removed.initialize()
            assertEquals(font, removed.state.value.selectedFont)
            assertTrue(font.id in removed.state.value.unavailableIds)
            assertTrue(removed.state.value.catalog.any { it.id == font.id })
        } finally { removed.close(); http.close() }
    }

    @Test
    fun rejectedSignatureRetainsPreviousCatalogAndExposesRetryError() = runTest {
        val saved = MemoryDataStore(EviloPreferences())
        val http = http(MockEngine { request ->
            respond(if (request.url.encodedPath.endsWith(".sig")) "not-a-signature" else testManifest())
        })
        val store = FontSettingsStore(EviloPreferencesRepository(saved), TestFiles(), NoOpLoader, http, backgroundScope, testCatalog())
        try {
            store.initialize()
            val before = store.state.value.catalog
            store.startCatalogSync()
            runCurrent()
            assertEquals(before, store.state.value.catalog)
            assertTrue(store.state.value.catalogError?.contains("signature") == true)
            assertFalse(store.state.value.refreshing)
            assertEquals("", saved.data.first().fontManifest)
            assertEquals("", saved.data.first().fontLock)
        } finally { store.close(); http.close() }
    }

    @Test
    fun refreshDuringDownloadKeepsFrozenDigestAndMarksDownloadedOldRevisionAsUpdatable() = runTest {
        val old = testFont()
        val changedBytes = fontBytes().apply { this[10] = 9 }
        val changedLock = testLock().replace(old.sha256, changedBytes.toByteString().sha256().hex())
        val releaseDownload = kotlinx.coroutines.CompletableDeferred<Unit>()
        val http = http(MockEngine { request ->
            when {
                request.url.encodedPath.endsWith("Test.ttf") -> {
                    releaseDownload.await()
                    respond(ByteReadChannel(fontBytes()))
                }
                request.url.encodedPath.endsWith(".sig") -> respond("fixture")
                request.url.encodedPath.endsWith("fonts.lock.json") -> respond(changedLock)
                else -> respond(testManifest())
            }
        })
        val saved = MemoryDataStore(EviloPreferences())
        val store = FontSettingsStore(EviloPreferencesRepository(saved), TestFiles(), NoOpLoader, http,
            backgroundScope, testCatalog(), { _, _, signature -> signature == "fixture" })
        try {
            store.initialize()
            store.dispatch(FontSettingsIntent.Download(old.id))
            runCurrent()
            store.startCatalogSync()
            runCurrent()
            assertEquals(changedBytes.toByteString().sha256().hex(), store.state.value.catalog.first { it.id == old.id }.sha256)
            releaseDownload.complete(Unit)
            runCurrent()
            assertEquals(old.sha256, store.state.value.readyFonts.getValue(old.id).sha256)
            assertEquals(old.sha256, saved.data.first().downloadedFontDigests[old.id])
            assertTrue(old.id in store.state.value.updateIds)
        } finally { store.close(); http.close() }
    }

    @Test
    fun catalogCommitFailureDoesNotPublishTheFetchedPair() = runTest {
        val memory = MemoryDataStore(EviloPreferences())
        val failing = object : androidx.datastore.core.DataStore<EviloPreferences> {
            override val data = memory.data
            override suspend fun updateData(transform: suspend (EviloPreferences) -> EviloPreferences): EviloPreferences {
                error("Disk full.")
            }
        }
        val remoteManifest = testManifest().replace("test-font", "remote-font")
        val remoteLock = testLock().replace("test-font", "remote-font")
        val http = http(MockEngine { request -> respond(when {
            request.url.encodedPath.endsWith(".sig") -> "fixture"
            request.url.encodedPath.endsWith("fonts.lock.json") -> remoteLock
            else -> remoteManifest
        }) })
        val store = FontSettingsStore(EviloPreferencesRepository(failing), TestFiles(), NoOpLoader, http,
            backgroundScope, testCatalog(), { _, _, signature -> signature == "fixture" })
        try {
            store.initialize()
            store.startCatalogSync()
            runCurrent()
            assertEquals("Disk full.", store.state.value.catalogError)
            assertTrue(store.state.value.catalog.any { it.id == "test-font" })
            assertFalse(store.state.value.catalog.any { it.id == "remote-font" })
            assertEquals("", memory.data.first().fontManifest)
        } finally { store.close(); http.close() }
    }

    @Test
    fun fontPairStorageIsAtomicAndPreservesCatalogSettingsAndFieldNumbers() = runTest {
        val initial = EviloPreferences(fontManifest = "old", fontLock = "old-lock",
            catalogDisplayOverrides = mapOf("source:plugin" to crow.evilo.feature.reader.CatalogDisplaySettings()))
        val saved = MemoryDataStore(initial)
        val preferences = EviloPreferencesRepository(saved)
        preferences.saveFontCatalog(testManifest(), testLock(), "manifest-sig", "lock-sig")
        val value = saved.data.first()
        assertEquals(testManifest(), value.fontManifest)
        assertEquals(testLock(), value.fontLock)
        assertEquals("manifest-sig", value.fontManifestSignature)
        assertEquals("lock-sig", value.fontLockSignature)
        assertEquals(initial.catalogDisplaySettings, value.catalogDisplaySettings)
        assertEquals(initial.catalogDisplayOverrides, value.catalogDisplayOverrides)
        val decoded = crow.evilo.storage.EviloPreferencesCodec.decode(crow.evilo.storage.EviloPreferencesCodec.encode(value))
        assertEquals(value, decoded)
    }

    private fun testManifest() = """
        {
          "schemaVersion": 2,
          "mirrors": ["https://gitee.com/natsuki486/fonts/releases/download/{tag}/{file}"],
          "fonts": [
            {
              "id": "test-font",
              "files": [ { "fileName": "Test.ttf", "tag": "v1.0.0" } ],
              "i18n": { "en": { "name": "Test", "author": "Author", "desc": "Fixture font" } }
            }
          ]
        }
    """.trimIndent()

    private fun testLock(): String {
        val digest = fontBytes().toByteString().sha256().hex()
        return """
            {
              "schemaVersion": 2,
              "files": { "test-font/Test.ttf": { "size": $testSize, "sha256": "$digest", "weight": 400 } }
            }
        """.trimIndent()
    }

    private object NoOpLoader : FontLoader {
        override suspend fun prepare(font: EviloFont, bytes: ByteArray) = Unit
    }
    private class TestFiles : FontFiles {
        val values = mutableMapOf<String, ByteArray>()
        var failWrites = false
        override suspend fun read(font: EviloFont): ByteArray? = values[font.sha256]
        override suspend fun write(font: EviloFont, bytes: ByteArray) {
            check(!failWrites) { "Disk full." }
            values[font.sha256] = bytes
        }
    }
}
