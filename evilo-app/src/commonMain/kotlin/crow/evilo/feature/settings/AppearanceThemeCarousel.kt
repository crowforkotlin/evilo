package crow.evilo.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.zIndex
import crow.evilo.app.resources.*
import crow.evilo.appearance.AppearanceSettings
import crow.evilo.appearance.ThemePreset
import crow.evilo.ui.EviloIcons
import crow.evilo.ui.EviloMotion
import crow.evilo.ui.EviloSpacing
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs

@Composable
internal fun AppearanceThemeCarousel(
    settings: AppearanceSettings,
    enabled: Boolean,
    onSelect: (ThemePreset, Offset?) -> Unit,
    onFullscreen: (ThemePreset) -> Unit,
) {
    val presets = ThemePreset.entries
    val pager = rememberPagerState(initialPage = presets.indexOf(settings.preset)) { presets.size }
    val scope = rememberCoroutineScope()
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1f else -1f
    LaunchedEffect(settings.preset) {
        val selectedPage = presets.indexOf(settings.preset)
        if (pager.currentPage != selectedPage) pager.animateScrollToPage(selectedPage, animationSpec = EviloMotion.spatialSpec())
    }
    Column(Modifier.fillMaxWidth().padding(vertical = EviloSpacing.Medium),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(EviloSpacing.Small)) {
        BoxWithConstraints(Modifier.widthIn(max = 420.dp).fillMaxWidth(), propagateMinConstraints = true) {
            val cardWidth = minOf(160.dp, maxWidth * 0.55f)
            val inset = ((maxWidth - cardWidth) / 2).coerceAtLeast(0.dp)
            HorizontalPager(
                state = pager,
                modifier = Modifier.fillMaxWidth().selectableGroup(),
                pageSize = PageSize.Fixed(cardWidth),
                contentPadding = PaddingValues(start = inset, end = inset,
                    top = EviloSpacing.Small, bottom = EviloSpacing.Section),
                pageSpacing = EviloSpacing.Small,
                beyondViewportPageCount = 1,
                snapPosition = SnapPosition.Center,
                flingBehavior = PagerDefaults.flingBehavior(pager, snapAnimationSpec = EviloMotion.spatialSpec()),
                userScrollEnabled = enabled,
                key = { presets[it].name },
            ) { page ->
                val signedDistance = (pager.currentPage - page) + pager.currentPageOffsetFraction
                val distance = abs(signedDistance).coerceIn(0f, 1f)
                val scale = 1f - distance * 0.16f
                Box(Modifier.width(cardWidth).zIndex(1f - distance).graphicsLayer {
                    transformOrigin = TransformOrigin(0.5f, 0f)
                    scaleX = scale
                    scaleY = scale
                    alpha = 1f - distance * 0.28f
                    translationX = signedDistance.coerceIn(-1f, 1f) * cardWidth.toPx() * 0.3f * direction
                    translationY = distance * EviloSpacing.ExtraLarge.toPx()
                }) {
                    AppearanceThemeCard(
                        settings = settings.copy(preset = presets[page]),
                        title = presetTitle(presets[page]),
                        selected = settings.preset == presets[page],
                        enabled = enabled,
                        modifier = Modifier.fillMaxWidth(),
                        onSelect = { origin ->
                            if (!pager.isScrollInProgress) onSelect(presets[page], origin)
                        },
                        onFullscreen = if (page == pager.currentPage) ({
                            if (!pager.isScrollInProgress) onFullscreen(presets[page])
                        }) else null,
                    )
                }
            }
        }
        val previous = stringResource(Res.string.appearance_previous_theme)
        val next = stringResource(Res.string.appearance_next_theme)
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(EviloSpacing.Small)) {
            IconButton(
                onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage - 1, animationSpec = EviloMotion.spatialSpec()) } },
                enabled = enabled && !pager.isScrollInProgress && pager.currentPage > 0,
            ) { Icon(EviloIcons.ChevronRight, previous, Modifier.rotate(if (direction > 0f) 180f else 0f)) }
            Row(Modifier.clearAndSetSemantics {}, verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(EviloSpacing.Small)) {
                presets.indices.forEach { index ->
                    Box(Modifier.size(if (pager.currentPage == index) 8.dp else 6.dp).background(
                        if (pager.currentPage == index) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant, CircleShape))
                }
            }
            IconButton(
                onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage + 1, animationSpec = EviloMotion.spatialSpec()) } },
                enabled = enabled && !pager.isScrollInProgress && pager.currentPage < presets.lastIndex,
            ) { Icon(EviloIcons.ChevronRight, next, Modifier.rotate(if (direction > 0f) 0f else 180f)) }
        }
        val position = stringResource(Res.string.appearance_theme_position, pager.currentPage + 1, presets.size)
        Text(position,
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
