package crow.evilo.feature.reader

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme

/** The first intersecting work, not the loaded source page or the full-width footer. */
internal fun mediaCatalogItemPosition(grid: LazyGridState, itemCount: Int): Int {
    if (itemCount == 0) return 0
    val layout = grid.layoutInfo
    val first = layout.visibleItemsInfo.asSequence().filter {
        it.index in 0 until itemCount && it.row >= 0 &&
            it.offset.y + it.size.height > layout.viewportStartOffset &&
            it.offset.y < layout.viewportEndOffset
    }.minOfOrNull { it.index }
    return ((first ?: grid.firstVisibleItemIndex).coerceIn(0, itemCount - 1) + 1)
}

/**
 * A transparent, non-interactive rail; it does not intercept list swipes or cover taps.
 * Both card layouts use LazyVerticalGrid. Count work rows separately from its full-span
 * footer, and use pixel offsets within the first row rather than item-index percentages.
 */
@Composable
internal fun MediaCatalogScrollbar(grid: LazyGridState, itemCount: Int, columns: Int,
    contentIdentity: Any?, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val estimate = remember(grid, columns, contentIdentity) { MediaCatalogScrollEstimate() }
    Canvas(modifier) {
        if (itemCount == 0 || (!grid.canScrollBackward && !grid.canScrollForward)) return@Canvas
        val metrics = estimate.update(grid, itemCount, columns, 48.dp.toPx()) ?: return@Canvas
        val trackHeight = size.height
        if (trackHeight <= 0f) return@Canvas
        val x = size.width - 3.dp.toPx()
        val minimumThumb = 28.dp.toPx().coerceAtMost(trackHeight)
        val maximumThumb = 96.dp.toPx().coerceAtMost(trackHeight)
        val thumbHeight = (trackHeight * metrics.visibleFraction).coerceIn(minimumThumb, maximumThumb)
        val thumbTop = (trackHeight - thumbHeight) * metrics.scrollFraction
        val outline = colors.surface.copy(alpha = 0.9f)
        val tickColor = colors.onSurface.copy(alpha = 0.45f)
        val tickStep = 12.dp.toPx()
        val tickCount = (trackHeight / tickStep).toInt()
        for (tick in 0..tickCount) {
            val y = (tick * tickStep).coerceIn(1.dp.toPx(), (trackHeight - 1.dp.toPx()).coerceAtLeast(1.dp.toPx()))
            val length = (if (tick % 5 == 0) 9.dp else 5.dp).toPx()
            val start = Offset(x - length, y)
            val end = Offset(x, y)
            drawLine(outline, start, end, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
            drawLine(tickColor, start, end, strokeWidth = 1.dp.toPx(), cap = StrokeCap.Round)
        }
        val width = 3.dp.toPx()
        drawRoundRect(outline, Offset(x - width / 2f - 1.dp.toPx(), thumbTop),
            Size(width + 2.dp.toPx(), thumbHeight), CornerRadius(3.dp.toPx()))
        drawRoundRect(colors.onSurface.copy(alpha = 0.85f), Offset(x - width / 2f, thumbTop),
            Size(width, thumbHeight), CornerRadius(width / 2f))
    }
}

private data class MediaCatalogScrollMetrics(val scrollFraction: Float, val visibleFraction: Float)

/** Unseen row heights are estimates; retain the last work measurement when only the footer is visible. */
private class MediaCatalogScrollEstimate {
    private var workHeight = 0.0
    private var footerHeight = 0.0

    fun update(grid: LazyGridState, itemCount: Int, columns: Int, fallbackFooterHeight: Float): MediaCatalogScrollMetrics? {
        val layout = grid.layoutInfo
        val visible = layout.visibleItemsInfo.filter { it.row >= 0 }
        val workRows = visible.filter { it.index in 0 until itemCount }.groupBy { it.index / columns.coerceAtLeast(1) }
        if (workRows.isNotEmpty()) workHeight = workRows.values.map { row -> row.maxOf { it.size.height }.toDouble() }.average()
        visible.firstOrNull { it.index == itemCount }?.let { footerHeight = it.size.height.toDouble() }
        if (workHeight <= 0.0 || layout.viewportSize.height <= 0) return null
        val rowCount = (itemCount.toLong() + columns.coerceAtLeast(1) - 1) / columns.coerceAtLeast(1)
        val spacing = layout.mainAxisItemSpacing.toDouble()
        // There is one gap before the footer, even for a partially filled final work row.
        val footer = footerHeight.takeIf { it > 0.0 } ?: fallbackFooterHeight.toDouble()
        val contentHeight = layout.beforeContentPadding + rowCount * (workHeight + spacing) +
            footer + layout.afterContentPadding
        val viewportHeight = layout.viewportSize.height.toDouble()
        val scrollRange = (contentHeight - viewportHeight).coerceAtLeast(1.0)
        val first = visible.minByOrNull { it.index } ?: return null
        val row = if (first.index >= itemCount) rowCount else (first.index / columns.coerceAtLeast(1)).toLong()
        val offset = layout.beforeContentPadding + row * (workHeight + spacing) -
            first.offset.y + layout.viewportStartOffset
        val fraction = when {
            !grid.canScrollBackward -> 0.0
            !grid.canScrollForward -> 1.0
            else -> (offset / scrollRange).coerceIn(0.0, 1.0)
        }
        return MediaCatalogScrollMetrics(fraction.toFloat(), (viewportHeight / contentHeight).coerceIn(0.0, 1.0).toFloat())
    }
}
