package crow.evilo.ui

import crow.evilo.feature.reader.ImageFailure
import crow.evilo.feature.reader.ImageFailureKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CoverRetrySequenceTest {
    @Test
    fun automaticRetriesStopAfterTwoAttempts() {
        val sequence = CoverRetrySequence()
        assertEquals(750L, sequence.nextDelay())
        assertEquals(1_500L, sequence.nextDelay())
        repeat(100) { assertNull(sequence.nextDelay()) }
    }

    @Test
    fun manualRetryCancelsAnyRemainingAutomaticSequence() {
        val sequence = CoverRetrySequence()
        sequence.stop()
        assertNull(sequence.nextDelay())
    }

    @Test
    fun onlyTransientTypedFailuresAutomaticallyRetry() {
        assertTrue(ImageFailure(ImageFailureKind.NETWORK).canAutoRetry())
        for (status in listOf(408, 500, 503, 599)) {
            assertTrue(ImageFailure(ImageFailureKind.HTTP, httpStatus = status).canAutoRetry())
        }
        for (status in listOf(301, 400, 401, 403, 404, 429)) {
            assertFalse(ImageFailure(ImageFailureKind.HTTP, httpStatus = status).canAutoRetry())
        }
        assertFalse(ImageFailure(ImageFailureKind.HTTP, httpStatus = 503, redirectRejected = true).canAutoRetry())
        for (kind in ImageFailureKind.entries.filter { it !in listOf(ImageFailureKind.NETWORK, ImageFailureKind.HTTP) }) {
            assertFalse(ImageFailure(kind).canAutoRetry())
        }
    }
}
