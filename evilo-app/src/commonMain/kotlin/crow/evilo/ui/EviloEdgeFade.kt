package crow.evilo.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp

/** Fade the rendered content, not an opaque overlay that changes the theme behind it. */
internal fun Modifier.eviloVerticalEdgeFade(
    top: Boolean = true,
    bottom: Boolean = true,
    length: Dp = EviloSpacing.ExtraLarge,
): Modifier {
    if ((!top && !bottom) || length.value <= 0f) return this
    return graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithCache {
        val edge = (length.toPx() / size.height.coerceAtLeast(1f)).coerceIn(0f, 0.49f)
        val mask = Brush.verticalGradient(
            0f to if (top) Color.Transparent else Color.Black,
            edge to Color.Black,
            (1f - edge) to Color.Black,
            1f to if (bottom) Color.Transparent else Color.Black,
        )
        onDrawWithContent {
            drawContent()
            drawRect(mask, blendMode = BlendMode.DstIn)
        }
    }
}
