package crow.evilo.font

/** Host-owned font assets, separate from plugin network permissions. */
data class EviloFont(
    val id: String,
    val name: String,
    val author: String = "",
    val description: String = "",
    val fileName: String? = null,
    val size: Long = 0,
    val weight: Int = 400,
) {
    val isSystem: Boolean get() = id == FontCatalog.SYSTEM_ID
    val downloadUrl: String? get() = fileName?.let { "${FontCatalog.RELEASE_DOWNLOAD}/$it" }
}

object FontCatalog {
    const val SYSTEM_ID = "system"
    const val MAX_FONT_BYTES = 16 * 1024 * 1024
    const val RELEASE_URL = "https://gitee.com/natsuki486/fonts/releases/tag/v1.0.0"
    const val RELEASE_DOWNLOAD = "https://gitee.com/natsuki486/fonts/releases/download/v1.0.0"

    // Asset names come from the supplied release. Sizes come from its final HTTP
    // Content-Length headers; descriptions/authors come from the read-only MangaX catalog.
    // That release supplies no checksums: downloaded digests detect local changes, not publisher identity.
    val fonts = listOf(
        EviloFont(SYSTEM_ID, "SYSTEM DEFAULT"),
        EviloFont("hanchan-half-round", "寒蝉半圆体 · ChillRoundM", "寒蝉字库",
            "Rounded stroke ends and narrow characters for body text.", "ChillRoundM.ttf", 6_515_060),
        EviloFont("hanchan-full-round", "寒蝉全圆体 · ChillRoundF", "寒蝉字库",
            "Rounded strokes and corners with a softer appearance.", "ChillRoundF.ttf", 9_611_828),
        EviloFont("lxgw-wenkai", "霞鹜文楷 · LXGW WenKai Lite", "LXGW",
            "Handwritten, regular-script letterforms.", "LXGWWenKaiLite-Medium.ttf", 13_801_408, 500),
    )

    fun find(id: String): EviloFont? = fonts.firstOrNull { it.id == id }

    /** Exact release/attachment paths only; temporary CDN queries are never persisted. */
    fun approvesDownloadUrl(url: String): Boolean {
        val parsed = crow.evilo.network.ktor.PluginUrlPolicy.check(url)
        if (parsed.protocol.name != "https" || parsed.port != 443 || parsed.user != null || parsed.password != null ||
            parsed.fragment.isNotEmpty()) return false
        return when (parsed.host) {
            "gitee.com" -> fonts.any { it.downloadUrl == url } || ATTACHMENT_PATH.matches(parsed.encodedPath)
            "foruda.gitee.com" -> CDN_PATH.matches(parsed.encodedPath)
            else -> false
        }
    }

    private val ATTACHMENT_PATH = Regex("/natsuki486/fonts/attach_files/[0-9]+/download/(ChillRoundM\\.ttf|ChillRoundF\\.ttf|LXGWWenKaiLite-Medium\\.ttf)")
    private val CDN_PATH = Regex("/attach_file/[0-9]+/(chillroundm\\.ttf|chillroundf\\.ttf|lxgwwenkailite-medium\\.ttf)")
}

interface FontFiles {
    suspend fun read(font: EviloFont): ByteArray?
    /** Publish only a complete file. Interrupted network responses never reach this method. */
    suspend fun write(font: EviloFont, bytes: ByteArray)
}

interface FontLoader {
    /** Decode actual outlines before making a font available to the UI. */
    suspend fun prepare(font: EviloFont, bytes: ByteArray)
}
