package crow.evilo.app

import android.graphics.Typeface
import androidx.compose.ui.text.font.FontFamily
import coil3.PlatformContext
import crow.evilo.font.EviloFont
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

internal actual suspend fun createDownloadedFont(context: PlatformContext, font: EviloFont, bytes: ByteArray): AppFont =
    withContext(Dispatchers.IO) {
        // Android parses a real file; this temporary decoder input is not the persistent font asset.
        val input = File.createTempFile("evilo-font-", ".ttf", context.cacheDir)
        try {
            input.writeBytes(bytes)
            AppFont(FontFamily(Typeface.createFromFile(input)))
        } finally { input.delete() }
    }
