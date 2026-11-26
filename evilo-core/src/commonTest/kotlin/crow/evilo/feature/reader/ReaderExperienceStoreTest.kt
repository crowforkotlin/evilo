@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package crow.evilo.feature.reader

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ReaderExperienceStoreTest {
    private class Repository : ReaderReadingProgressRepository, ReaderGuideRepository {
        override val readerPositions = MutableStateFlow<List<ReaderReadingProgress>>(emptyList())
        override val readerGuide = MutableStateFlow(ReaderGuideState())
        var fail = false
        var writes = 0
        override suspend fun saveReaderProgress(progress: ReaderReadingProgress) {
            if (fail) error("https://private.example/chapter?token=secret")
            writes++
            readerPositions.value = ReaderProgressLimits.save(readerPositions.value, progress)
        }
        override suspend fun completeReaderGuide(version: Int) {
            if (fail) error("https://private.example/chapter?token=secret")
            readerGuide.value = ReaderGuideState(version)
        }
    }
    private fun progress(character: Int) = ReaderReadingProgress(ReaderWorkKey("source", "plugin", "work"),
        "chapter", character, updatedAtEpochMillis = character.toLong())

    @Test
    fun movementCoalescesAndShutdownDrainsLastPendingPosition() = runTest {
        val repository = Repository()
        val store = ReaderExperienceStore(repository, this)
        store.initialize()
        store.record(progress(1))
        store.record(progress(2))
        runCurrent()
        assertEquals(0, repository.writes)
        advanceTimeBy(750)
        runCurrent()
        assertEquals(1, repository.writes)
        assertEquals(2, store.state.value.positions.single().textCharacter)
        store.record(progress(3))
        store.close()
        assertEquals(3, repository.readerPositions.value.single().textCharacter)
        assertFalse(store.state.value.saving)
    }

    @Test
    fun failedPersistenceDoesNotPublishSavedProgressOrCompletionAndRetryKeepsLatestQueue() = runTest {
        val repository = Repository()
        val store = ReaderExperienceStore(repository, this)
        try {
            store.initialize()
            repository.fail = true
            store.record(progress(1))
            advanceTimeBy(750)
            runCurrent()
            assertTrue(store.state.value.storageError)
            assertTrue(store.state.value.positions.isEmpty())
            assertFalse(store.state.value.error.orEmpty().contains("secret"))
            store.record(progress(2))
            repository.fail = false
            store.retry()
            runCurrent()
            assertEquals(2, store.state.value.positions.single().textCharacter)
            repository.fail = true
            store.completeGuide()
            runCurrent()
            assertTrue(store.state.value.guide.needsGuide())
            repository.fail = false
            store.retry()
            runCurrent()
            store.completeGuide()
            runCurrent()
            assertFalse(store.state.value.guide.needsGuide())
        } finally { repository.fail = false; store.close() }
    }

    @Test
    fun failedRestoreDoesNotWriteDefaults() = runTest {
        var writes = 0
        val repository = object : ReaderReadingProgressRepository, ReaderGuideRepository {
            override val readerPositions: Flow<List<ReaderReadingProgress>> = flow { error("Storage read failed") }
            override val readerGuide = MutableStateFlow(ReaderGuideState())
            override suspend fun saveReaderProgress(progress: ReaderReadingProgress) { writes++ }
            override suspend fun completeReaderGuide(version: Int) { writes++ }
        }
        val store = ReaderExperienceStore(repository, this)
        store.initialize()
        store.record(progress(1))
        store.completeGuide()
        runCurrent()
        assertEquals(0, writes)
        assertTrue(store.state.value.storageError)
        store.close()
    }
}
