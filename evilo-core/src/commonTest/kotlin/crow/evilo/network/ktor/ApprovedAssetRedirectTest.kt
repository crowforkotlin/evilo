package crow.evilo.network.ktor

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.*

class ApprovedAssetRedirectTest {
    @Test fun absoluteRedirectReplacesRatherThanMergesSignedQueries() {
        assertEquals("https://raw.giteeusercontent.com/natsuki486/fonts/raw/main/fonts.json?signature=new",
            resolveApprovedAssetRedirect("https://raw.giteeusercontent.com/natsuki486/fonts/raw/main/fonts.json?signature=old",
                "https://raw.giteeusercontent.com/natsuki486/fonts/raw/main/fonts.json?signature=new"))
        assertEquals("https://gitee.com/natsuki486/fonts/raw/main/fonts.json",
            resolveApprovedAssetRedirect("https://raw.giteeusercontent.com/natsuki486/fonts/raw/main/fonts.json?signature=old",
                "https://gitee.com/natsuki486/fonts/raw/main/fonts.json"))
    }
    @Test fun relativeAndQueryOnlyRedirectsDoNotCarryOldTokens() {
        val current = "https://foruda.gitee.com/attach_file/1795402133914134597/chillroundm.ttf?token=old"
        assertEquals("https://foruda.gitee.com/attach_file/1795402133914134597/chillroundm.ttf?token=new",
            resolveApprovedAssetRedirect(current, "?token=new"))
        assertEquals("https://foruda.gitee.com/attach_file/1795402133914134597/chillroundm.ttf",
            resolveApprovedAssetRedirect(current, "./chillroundm.ttf"))
        assertEquals("https://gitee.com/natsuki486/fonts/raw/main/fonts.json",
            resolveApprovedAssetRedirect(current, "//gitee.com/natsuki486/fonts/raw/main/fonts.json"))
    }
    @Test fun relativeDotSegmentsStayAtTheOriginAndReplaceTheQuery() {
        val current = "https://gitee.com/natsuki486/fonts/raw/main/fonts.json?signature=old"
        assertEquals("https://gitee.com/natsuki486/fonts/raw/main/fonts.lock.json?signature=new",
            resolveApprovedAssetRedirect(current, "./fonts.lock.json?signature=new"))
        assertEquals("https://gitee.com/natsuki486/fonts/raw/fonts.json",
            resolveApprovedAssetRedirect(current, "../fonts.json"))
        assertEquals("https://gitee.com/",
            resolveApprovedAssetRedirect(current, "../../../../../../"))
    }
    @Test fun malformedLocationsAreRejectedBeforeTransport() {
        val current = "https://gitee.com/natsuki486/fonts/raw/main/fonts.json"
        for (location in listOf("", " /fonts.json", "/fonts.json\n", "/fonts.json#fragment", "/fonts\\json", "x".repeat(4097))) {
            assertFailsWith<IllegalArgumentException> { resolveApprovedAssetRedirect(current, location) }
        }
    }
    @Test fun observedGiteeAttachmentChainUsesExactlyApprovedHopsWithoutCookies() = runTest {
        val urls = listOf(
            "https://gitee.com/natsuki486/fonts/releases/download/v1.0.0/ChillRoundM.ttf",
            "https://gitee.com/natsuki486/fonts/attach_files/3796681/download/ChillRoundM.ttf",
            "https://foruda.gitee.com/attach_file/1795402133914134597/chillroundm.ttf?token=opaque",
        )
        var hop = 0
        val transport = BoundedHttpTransport(HttpClient(MockEngine { request ->
            assertEquals(urls[hop], request.url.toString())
            assertFalse(request.headers.contains("Cookie"))
            assertFalse(request.headers.contains("Authorization"))
            assertEquals("evilo", request.headers["User-Agent"])
            if (hop++ < 2) respond("", HttpStatusCode.Found, headersOf("Location", urls[hop])) else respond("font")
        }) { followRedirects = false }, requestTimeoutMillis = 0)
        try {
            val bytes = transport.download(urls.first(), 4, { it in urls }) { }
            assertEquals("font", bytes.decodeToString())
            assertEquals(3, hop)
        } finally { transport.close() }
    }
}
