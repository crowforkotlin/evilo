package crow.evilo.app

import android.content.ClipData
import android.content.ContentValues
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Build
import android.provider.MediaStore
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal actual suspend fun validateOriginalImage(bytes: ByteArray) = withContext(Dispatchers.Default) {
    validatePluginImage(bytes)
    val options = BitmapFactory.Options()
    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: error("The original image could not be decoded.")
    bitmap.recycle()
}
@Composable
internal actual fun rememberImageExportService(): ImageExportService {
    val context = LocalContext.current
    return remember(context) {
        object : ImageExportService {
            private val temporary = mutableListOf<java.io.File>()
            override val capabilities = ImageExportCapabilities(Build.VERSION.SDK_INT >= 29, true)
            override suspend fun export(image: OriginalImage, filename: String, action: ImageExportAction): ImageExportResult {
                try {
                    if (action == ImageExportAction.SAVE) {
                        if (Build.VERSION.SDK_INT < 29) return ImageExportResult.UNSUPPORTED
                        return withContext(Dispatchers.IO) {
                            val values = ContentValues().apply {
                                put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                                put(MediaStore.Images.Media.MIME_TYPE, image.metadata.mimeType)
                                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Evilo")
                                put(MediaStore.Images.Media.IS_PENDING, 1)
                            }
                            val resolver = context.contentResolver
                            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                                ?: return@withContext ImageExportResult.FAILED
                            try {
                                resolver.openOutputStream(uri)?.use { it.write(image.bytes) } ?: error("No export destination.")
                                resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
                                ImageExportResult.COMPLETED
                            } catch (failure: Exception) { resolver.delete(uri, null, null); throw failure }
                        }
                    }
                    val file = withContext(Dispatchers.IO) {
                        val directory = context.cacheDir.resolve("image-exports").apply { mkdirs() }
                        // Retain only bounded recent shares; the receiving application reads after chooser entry.
                        directory.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 3_600_000 }?.forEach { it.delete() }
                        if ((directory.listFiles()?.sumOf { it.length() } ?: 0) + image.bytes.size > 32L * 1024 * 1024) {
                            return@withContext null
                        }
                        val target = directory.resolve("${java.util.UUID.randomUUID()}-$filename")
                        target.writeBytes(image.bytes)
                        temporary += target
                        target
                    } ?: return ImageExportResult.FAILED
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.evilo.imageprovider", file)
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = image.metadata.mimeType
                        putExtra(Intent.EXTRA_STREAM, uri)
                        clipData = ClipData.newRawUri("Image", uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    withContext(Dispatchers.Main) { context.startActivity(Intent.createChooser(intent, null)) }
                    return ImageExportResult.PRESENTED
                } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                catch (_: Exception) { return ImageExportResult.FAILED }
            }
            override fun close() { temporary.forEach { it.delete() }; temporary.clear() }
        }
    }
}
