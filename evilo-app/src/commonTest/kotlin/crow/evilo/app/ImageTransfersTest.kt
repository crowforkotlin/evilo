package crow.evilo.app

import crow.evilo.network.ktor.HttpTransferProgress
import kotlinx.coroutines.*
import kotlinx.coroutines.test.runTest
import kotlin.test.*

class ImageTransfersTest {
    private fun pngHeader() = ByteArray(24).apply {
        byteArrayOf(0x89.toByte(), 0x50, 0x4e, 0x47, 13, 10, 26, 10).copyInto(this)
        "IHDR".encodeToByteArray().copyInto(this, 12)
        this[19] = 1
        this[23] = 1
    }
    @Test fun thumbnailAndPageJoinRawTransferUntilDecodeLeaseReleases() = runTest {
        val transfers = ImageTransfers()
        val started = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        val calls = crow.evilo.storage.StoreLock()
        var count = 0
        var release: (() -> Unit)? = null
        suspend fun fetch(progress: (HttpTransferProgress) -> Unit): ByteArray {
            calls.withLock { count++ }
            started.complete(Unit)
            finish.await()
            return pngHeader().also { progress(HttpTransferProgress(it.size.toLong())) }
        }
        try {
            val first = async { transfers.obtain("session:image:0", "https://example.invalid/image", false,
                retainUntilDecoded = { release = it }, fetch = ::fetch) }
            started.await()
            finish.complete(Unit)
            first.await()
            val thumbnail = transfers.obtain("session:image:0", "https://example.invalid/image", false, fetch = ::fetch)
            assertEquals(1, calls.withLock { count })
            assertEquals(24L, thumbnail.metadata.byteSize)
            release?.invoke()
        } finally { transfers.close() }
    }
}
