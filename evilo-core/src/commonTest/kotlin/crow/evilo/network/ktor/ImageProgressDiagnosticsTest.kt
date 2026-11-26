package crow.evilo.network.ktor

import crow.evilo.plugin.api.SourceRequest
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.*

class ImageProgressDiagnosticsTest {
    @Test fun progressUsesReceivedBytesAndDeclaredTotalOnly() = runTest {
        val transport = BoundedHttpTransport(HttpClient(MockEngine { respond("1234", headers = headersOf("Content-Length", "4")) }), requestTimeoutMillis = 0)
        try {
            val progress = mutableListOf<HttpTransferProgress>()
            transport.fetch(SourceRequest(url = "https://example.invalid/image"), 4, progress::add)
            assertEquals(HttpTransferProgress(0, 4), progress.first())
            assertEquals(HttpTransferProgress(4, 4), progress.last())
            assertTrue(progress.zipWithNext().all { (a, b) -> b.receivedBytes >= a.receivedBytes })
        } finally { transport.close() }
    }
    @Test fun unknownTotalRemainsIndeterminate() = runTest {
        val transport = BoundedHttpTransport(HttpClient(MockEngine { respond("1234") }), requestTimeoutMillis = 0)
        try {
            val progress = mutableListOf<HttpTransferProgress>()
            transport.fetch(SourceRequest(url = "https://example.invalid/image"), 4, progress::add)
            assertEquals(4L, progress.last().receivedBytes)
            assertTrue(progress.all { it.totalBytes == null })
        } finally { transport.close() }
    }
    @Test fun fontPolicyFailureKeepsOperationAndHopWithoutSecrets() = runTest {
        val transport = BoundedHttpTransport(HttpClient(MockEngine { error("No request may be sent.") }), requestTimeoutMillis = 0)
        try {
            val failure = assertFailsWith<FontDownloadException> {
                transport.download("https://example.invalid/fonts/file?token=secret", 4, { false }, FontDownloadOperation.MANIFEST_SIGNATURE) { }
            }
            assertEquals(FontDownloadOperation.MANIFEST_SIGNATURE, failure.operation)
            assertEquals(0, failure.hop)
            assertEquals("https://example.invalid:443", failure.origin)
            assertFalse(failure.message.orEmpty().contains("secret"))
            assertFalse(failure.message.orEmpty().contains("/fonts"))
        } finally { transport.close() }
    }
}
