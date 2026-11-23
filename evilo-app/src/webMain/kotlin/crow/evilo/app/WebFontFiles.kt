package crow.evilo.app

import androidx.datastore.core.okio.OkioSerializer
import androidx.datastore.core.okio.WebOpfsStorage
import crow.evilo.font.EviloFont
import crow.evilo.font.FontCatalog
import crow.evilo.font.FontFiles
import okio.Buffer
import okio.BufferedSink
import okio.BufferedSource

/** Raw font bytes in OPFS, not settings or localStorage. Connections close even on quota/write failures. */
internal class WebFontFiles : FontFiles {
    override suspend fun read(font: EviloFont): ByteArray? {
        val connection = storage(font).createConnection()
        try { return connection.readScope { readData().takeIf { it.isNotEmpty() } } }
        finally { connection.close() }
    }
    override suspend fun write(font: EviloFont, bytes: ByteArray) {
        check(bytes.size.toLong() == font.size) { "Invalid font file size." }
        val connection = storage(font).createConnection()
        try { connection.writeScope { writeData(bytes) } }
        finally { connection.close() }
    }
    private fun storage(font: EviloFont): WebOpfsStorage<ByteArray> {
        require(FontCatalog.find(font.id) == font && !font.isSystem) { "Unknown font file." }
        return WebOpfsStorage(FontBytesSerializer, "evilo.font.${font.id}.ttf")
    }
}

private object FontBytesSerializer : OkioSerializer<ByteArray> {
    override val defaultValue: ByteArray get() = byteArrayOf()
    override suspend fun readFrom(source: BufferedSource): ByteArray {
        val buffer = Buffer()
        while (buffer.size <= FontCatalog.MAX_FONT_BYTES) {
            if (source.read(buffer, minOf(8192L, FontCatalog.MAX_FONT_BYTES + 1L - buffer.size)) == -1L) break
        }
        check(buffer.size <= FontCatalog.MAX_FONT_BYTES) { "Stored font exceeds its byte limit." }
        return buffer.readByteArray()
    }
    override suspend fun writeTo(t: ByteArray, sink: BufferedSink) {
        check(t.size <= FontCatalog.MAX_FONT_BYTES) { "Font exceeds its byte limit." }
        sink.write(t)
    }
}
