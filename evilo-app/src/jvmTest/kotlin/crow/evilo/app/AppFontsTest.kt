package crow.evilo.app

import androidx.compose.ui.text.font.FontFamily
import coil3.PlatformContext
import crow.evilo.font.FontCatalog
import java.nio.file.Files
import kotlinx.coroutines.test.runTest
import okio.Path.Companion.toPath
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull

class AppFontsTest {
    @Test
    fun fontFilesSurviveAStorageReopenAndIncompleteFilesAreNotReady() = runTest {
        val directory = Files.createTempDirectory("evilo-fonts-test").toFile()
        val font = FontCatalog.fonts.first { !it.isSystem }
        val bytes = ByteArray(font.size.toInt()).apply { this[1] = 1 }
        try {
            val files = FileSystemFontFiles(directory.absolutePath.toPath())
            assertNull(files.read(font))
            files.write(font, bytes)
            assertContentEquals(bytes, FileSystemFontFiles(directory.absolutePath.toPath()).read(font))
            assertFalse(directory.resolve("${font.id}.part").exists())
            directory.resolve("${font.id}-${font.sha256}.ttf").writeBytes(byteArrayOf(0, 1, 0, 0))
            assertFailsWith<IllegalStateException> { files.read(font) }
        } finally { directory.deleteRecursively() }
    }

    @Test
    fun defaultFamilyDoesNotNeedAFileAndNativeDecoderRejectsHeaderOnlyFonts() = runTest {
        val loader = AppFontLoader(PlatformContext.INSTANCE)
        try {
            assertEquals(FontFamily.Default, loader.family(FontCatalog.SYSTEM_ID))
            val font = FontCatalog.fonts.first { !it.isSystem }
            assertFailsWith<IllegalStateException> { loader.prepare(font, byteArrayOf(0, 1, 0, 0)) }
            assertEquals(FontFamily.Default, loader.family(font.id))
        } finally { loader.close() }
    }
}
