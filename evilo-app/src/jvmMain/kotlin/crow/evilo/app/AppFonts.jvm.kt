package crow.evilo.app

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Typeface
import coil3.PlatformContext
import crow.evilo.font.EviloFont
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Data
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.impl.use
import okio.ByteString.Companion.toByteString

internal actual suspend fun createDownloadedFont(context: PlatformContext, font: EviloFont, bytes: ByteArray): AppFont =
    withContext(Dispatchers.Default) {
        Data.makeFromBytes(bytes).use { data ->
            val decoded = FontMgr.default.makeFromData(data) ?: error("The platform could not decode ${font.name}.")
            // Loaded typeface owns the outlines; never resolve an arbitrary installed family by name.
            try { AppFont(FontFamily(Typeface(decoded, "evilo.${font.id}.${bytes.toByteString().sha256().hex()}")), decoded::close) }
            catch (failure: Throwable) { decoded.close(); throw failure }
        }
    }
