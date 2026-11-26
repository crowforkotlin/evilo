package crow.evilo.feature.reader

import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import coil3.request.maxBitmapSize
import coil3.size.Size
import crow.evilo.app.SessionImages
import crow.evilo.model.MediaItem
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

/** Only explicitly enabled, bounded cover lookahead; never paginate or fetch work details. */
@Composable
internal fun MediaCatalogCoverPreload(images: SessionImages, items: List<MediaItem>, grid: LazyGridState,
    count: Int, active: Boolean) {
    LaunchedEffect(images, items, grid, count, active) {
        if (!active || count == 0 || items.isEmpty()) return@LaunchedEffect
        val limit = count.coerceIn(0, 4)
        snapshotFlow {
            val last = grid.layoutInfo.visibleItemsInfo.maxOfOrNull { it.index } ?: -1
            if (last < 0) emptyList() else items.drop(last + 1).take(limit)
        }.distinctUntilChanged().collectLatest { next ->
            // Sequential lookahead bounds network/decode concurrency to one request.
            next.forEach { item ->
                images.request(item.coverUrl, emptyMap())?.newBuilder()
                    ?.size(Size(512, 768))?.maxBitmapSize(Size(512, 768))?.build()?.let { request ->
                        images.loader.execute(request)
                    }
            }
        }
    }
}
