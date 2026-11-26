package crow.evilo.ui

import crow.evilo.network.ktor.HttpTransferProgress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class EviloImagePresentationTest {
    @Test
    fun unknownAndZeroReceivedStayIndeterminate() {
        assertNull(retainedImageTransferFraction(null, null))
        assertNull(retainedImageTransferFraction(null, HttpTransferProgress(4, null)))
        assertNull(retainedImageTransferFraction(null, HttpTransferProgress(0, 100)))
        assertNull(retainedImageTransferFraction(null, HttpTransferProgress(4, 0)))
    }

    @Test
    fun firstMeasurementStartsAtReceivedFractionAndDecodeDoesNotResetIt() {
        val first = retainedImageTransferFraction(null, HttpTransferProgress(37, 100))
        assertEquals(0.37f, first)
        assertEquals(first, retainedImageTransferFraction(first, HttpTransferProgress()))
        assertEquals(first, retainedImageTransferFraction(first, HttpTransferProgress(50, null)))
        assertEquals(first, retainedImageTransferFraction(first, HttpTransferProgress(20, 100)))
        assertEquals(1f, retainedImageTransferFraction(first, HttpTransferProgress(100, 100)))
        assertEquals(1f, retainedImageTransferFraction(1f, null))
    }

    @Test
    fun positiveByteMeasurementsNeverFlashZeroAndOnlyCompletedTransferShows100() {
        assertEquals(1, imageTransferPercent(0.0001f))
        assertEquals(37, imageTransferPercent(0.37f))
        assertEquals(99, imageTransferPercent(0.9999f))
        assertEquals(100, imageTransferPercent(1f))
    }
}
