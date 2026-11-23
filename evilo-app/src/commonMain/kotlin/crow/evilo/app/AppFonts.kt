package crow.evilo.app

import androidx.compose.ui.text.font.FontFamily
import coil3.PlatformContext
import crow.evilo.font.EviloFont
import crow.evilo.font.FontCatalog
import crow.evilo.font.FontFiles
import crow.evilo.font.FontLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.withLock
import okio.FileSystem
import okio.Path
import okio.ByteString.Companion.toByteString

internal class AppFont(val family: FontFamily, val close: () -> Unit = {})

internal expect suspend fun createDownloadedFont(context: PlatformContext, font: EviloFont, bytes: ByteArray): AppFont

internal class AppFontLoader(private val context: PlatformContext) : FontLoader {
    private val families = MutableStateFlow<Map<String, AppFont>>(emptyMap())
    private val preparation = kotlinx.coroutines.sync.Mutex()
    private val digests = mutableMapOf<String, String>()
    private val retired = mutableListOf<AppFont>()
    override suspend fun prepare(font: EviloFont, bytes: ByteArray) = preparation.withLock {
        val digest = bytes.toByteString().sha256().hex()
        if (digests[font.id] != digest) {
            // Keep an acquired native typeface owned even if cancellation arrives at a dispatcher handoff.
            withContext(kotlinx.coroutines.NonCancellable) {
                val family = createDownloadedFont(context, font, bytes)
                // Outgoing Compose content can still hold the previous family until environment disposal.
                families.value[font.id]?.let { retired += it }
                families.update { it + (font.id to family) }
                digests[font.id] = digest
            }
        }
    }
    fun family(id: String): FontFamily = families.value[id]?.family ?: FontFamily.Default
    suspend fun close() = preparation.withLock {
        val owned = families.value.values.toList() + retired
        families.value = emptyMap()
        digests.clear()
        retired.clear()
        crow.evilo.architecture.closeResources(*owned.map { font -> suspend { font.close() } }.toTypedArray())
    }
}

internal class FileSystemFontFiles(private val directory: Path) : FontFiles {
    override suspend fun read(font: EviloFont): ByteArray? = withContext(Dispatchers.Default) {
        val path = path(font)
        if (!FileSystem.SYSTEM.exists(path)) return@withContext null
        check(FileSystem.SYSTEM.metadata(path).size == font.size) { "Stored font size does not match the catalog." }
        FileSystem.SYSTEM.read(path) {
            val buffer = okio.Buffer()
            while (buffer.size <= FontCatalog.MAX_FONT_BYTES) {
                if (read(buffer, minOf(8192L, FontCatalog.MAX_FONT_BYTES + 1L - buffer.size)) == -1L) break
            }
            check(buffer.size == font.size) { "Stored font size does not match the catalog." }
            buffer.readByteArray()
        }
    }
    override suspend fun write(font: EviloFont, bytes: ByteArray) = withContext(Dispatchers.Default) {
        check(bytes.size <= FontCatalog.MAX_FONT_BYTES && bytes.size.toLong() == font.size) { "Invalid font file size." }
        FileSystem.SYSTEM.createDirectories(directory)
        val target = path(font)
        val part = directory / "${font.id}.part"
        try {
            FileSystem.SYSTEM.write(part) { write(bytes) }
            FileSystem.SYSTEM.atomicMove(part, target)
        } finally {
            FileSystem.SYSTEM.delete(part, mustExist = false)
        }
    }
    private fun path(font: EviloFont): Path {
        require(FontCatalog.find(font.id) == font && !font.isSystem) { "Unknown font file." }
        return directory / "${font.id}.ttf"
    }
}

internal class PreviewFontFiles : FontFiles {
    override suspend fun read(font: EviloFont): ByteArray? = null
    override suspend fun write(font: EviloFont, bytes: ByteArray) { error("Font downloads are unavailable in previews.") }
}
