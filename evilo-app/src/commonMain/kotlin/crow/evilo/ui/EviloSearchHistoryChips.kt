package crow.evilo.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextOverflow
import crow.evilo.app.resources.*
import org.jetbrains.compose.resources.stringResource

private data class HistoryPresentation(val terms: List<String>, val expanded: Boolean) {
    val expandable: Boolean get() = terms.size > 3
    val shown: List<String> get() = if (expanded) terms else terms.take(3)
}

/** Keep removed labels mounted at their previous positions until their exit completes. */
internal fun historyWithExitingTerms(history: List<String>, previous: List<String>): List<String> {
    val live = history.distinct()
    val result = live.toMutableList()
    previous.distinct().forEachIndexed { index, term ->
        if (term !in live) result.add(index.coerceAtMost(result.size), term)
    }
    return result
}

/** Capsule accents stay colorful even when the surrounding theme is monochrome. */
internal data class HistoryCapsuleColors(val container: Color, val content: Color)

private val lightHistoryColors = listOf(
    HistoryCapsuleColors(Color(0xFFD8EDE6), Color(0xFF234D40)),
    HistoryCapsuleColors(Color(0xFFDCE9F8), Color(0xFF29496B)),
    HistoryCapsuleColors(Color(0xFFE8E0F4), Color(0xFF51416D)),
    HistoryCapsuleColors(Color(0xFFF4DFE6), Color(0xFF6A3D4D)),
    HistoryCapsuleColors(Color(0xFFF3E6CF), Color(0xFF635029)),
    HistoryCapsuleColors(Color(0xFFD8EDF0), Color(0xFF28545D)),
)
private val darkHistoryColors = listOf(
    HistoryCapsuleColors(Color(0xFF294A40), Color(0xFFC3EBDD)),
    HistoryCapsuleColors(Color(0xFF2C425D), Color(0xFFCCE1FC)),
    HistoryCapsuleColors(Color(0xFF483A60), Color(0xFFE3D4F9)),
    HistoryCapsuleColors(Color(0xFF573744), Color(0xFFF7D3E0)),
    HistoryCapsuleColors(Color(0xFF50452D), Color(0xFFF3E3BB)),
    HistoryCapsuleColors(Color(0xFF284950), Color(0xFFC7EDF3)),
)

/** A term keeps its palette slot when neighboring terms are removed or reordered. */
internal fun historyContainerRole(term: String): Int = (term.hashCode() and Int.MAX_VALUE) % lightHistoryColors.size

internal fun historyCapsuleColors(term: String, dark: Boolean): HistoryCapsuleColors =
    (if (dark) darkHistoryColors else lightHistoryColors)[historyContainerRole(term)]

/** Independent pick/delete regions inside each chip retain the caller's persistent history scope. */
@Composable
fun EviloSearchHistoryChips(
    history: List<String>,
    onPick: (String) -> Unit,
    onRemove: (String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    termModifier: @Composable (String) -> Modifier = { Modifier },
    enabled: Boolean = true,
) {
    val active = enabled && LocalEviloPageActive.current
    val transfer = LocalEviloSearchTransfer.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    val requested = HistoryPresentation(history.distinct(), expanded)
    var displayed by remember { mutableStateOf(requested) }
    val opacity = remember { Animatable(1f) }
    LaunchedEffect(requested) {
        if (displayed != requested) {
            transfer?.cancel()
            // One fade owns the whole history. Change its layout only while invisible;
            // chip visibility, placement and parent height do not animate independently.
            if (displayed.terms.isNotEmpty()) opacity.animateTo(0f, EviloMotion.componentSpec())
            else opacity.snapTo(0f)
            displayed = requested
        }
        // A replacement can interrupt a fade-in; always restore its current content.
        if (opacity.value != 1f) {
            if (displayed.terms.isNotEmpty()) opacity.animateTo(1f, EviloMotion.componentSpec())
            else opacity.snapTo(1f)
        }
    }
    if (displayed.terms.isEmpty()) return
    val inputEnabled = active && displayed == requested && opacity.value == 1f
    val latestInputEnabled by rememberUpdatedState(inputEnabled)
    Column(modifier.graphicsLayer { alpha = opacity.value }
        .then(if (inputEnabled) Modifier else Modifier.clearAndSetSemantics { })) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { if (latestInputEnabled) expanded = !expanded },
                enabled = inputEnabled && displayed.expandable) {
                Text(stringResource(Res.string.search_history_title), style = MaterialTheme.typography.labelLarge)
                if (displayed.expandable) Icon(EviloIcons.Down,
                    stringResource(if (displayed.expanded) Res.string.search_history_collapse else Res.string.search_history_expand),
                    Modifier.graphicsLayer { rotationZ = if (displayed.expanded) 180f else 0f })
            }
            TextButton(onClick = { if (latestInputEnabled) { transfer?.cancel(); onClear() } },
                enabled = inputEnabled) {
                Text(stringResource(Res.string.search_history_clear))
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(EviloSpacing.ExtraSmall),
            verticalArrangement = Arrangement.spacedBy(EviloSpacing.ExtraSmall)) {
            displayed.shown.forEach { term ->
                key(term) {
                    HistoryLabel(term, onPick, onRemove, termModifier(term), enabled = inputEnabled)
                }
            }
        }
    }
}

@Composable
private fun HistoryLabel(term: String, onPick: (String) -> Unit, onRemove: (String) -> Unit,
    termModifier: Modifier, enabled: Boolean) {
    val transfer = LocalEviloSearchTransfer.current
    val latestEnabled by rememberUpdatedState(enabled)
    val latestPick by rememberUpdatedState(onPick)
    val latestRemove by rememberUpdatedState(onRemove)
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val colors = historyCapsuleColors(term, LocalEviloDarkTheme.current)
    val container = colors.container
    val content = colors.content
    val removeLabel = stringResource(Res.string.search_history_remove, term)
    val pickLabel = stringResource(Res.string.plan_visual_history_search, term)
    val remove: () -> Unit = {
        if (latestEnabled) { transfer?.cancel(); latestRemove(term) }
    }
    val style = MaterialTheme.typography.labelMedium
    val glyphSize = with(LocalDensity.current) { style.fontSize.toDp() }
    val closeTarget = glyphSize + EviloSpacing.ExtraSmall * 2
    // Input is temporarily disabled during the fade, not visually dimmed a second time.
    val ink = content
    val configuration = LocalViewConfiguration.current
    val compactConfiguration = remember(configuration) {
        object : ViewConfiguration by configuration {
            // Keep adjacent pick/delete bounds disjoint instead of automatically
            // expanding their deliberately compact widths into neighboring controls.
            override val minimumTouchTargetSize = DpSize(0.dp, EviloLayout.MinimumTouchTarget)
        }
    }
    CompositionLocalProvider(LocalViewConfiguration provides compactConfiguration) {
    // Painted and laid-out capsule widths match; FlowRow supplies the visible 4dp gap.
    // Both actions retain 48dp height, but their widths follow the text and Close glyph.
    Row(Modifier.width(IntrinsicSize.Max).drawBehind {
            val padding = EviloSpacing.ExtraSmall.toPx()
            val height = maxOf(layout?.size?.height?.toFloat() ?: 0f, glyphSize.toPx()) + padding * 2
            drawRoundRect(container, topLeft = Offset(0f, (size.height - height) / 2f),
                size = Size(size.width, height), cornerRadius = CornerRadius(height / 2f))
        }, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)
            .heightIn(min = EviloLayout.MinimumTouchTarget)
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = pickLabel) {
                if (latestEnabled) {
                    val complete = { if (latestEnabled) latestPick(term) }
                    if (transfer == null) complete()
                    else transfer.pick(term, coordinates, layout, content, complete)
                }
            }.semantics {
                customActions = listOf(CustomAccessibilityAction(removeLabel) { remove(); latestEnabled })
            }.padding(EviloSpacing.ExtraSmall), contentAlignment = Alignment.CenterEnd) {
            // Stable text has no replacement animation; the flying label is only a drawing copy.
            Text(term, modifier = termModifier.onGloballyPositioned { coordinates = it },
                onTextLayout = { layout = it }, style = style,
                maxLines = 1, overflow = TextOverflow.Ellipsis, color = ink)
        }
        Box(Modifier.width(closeTarget).heightIn(min = EviloLayout.MinimumTouchTarget)
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = removeLabel, onClick = remove)
            .padding(horizontal = EviloSpacing.ExtraSmall), contentAlignment = Alignment.Center) {
            Icon(EviloIcons.Close, removeLabel, Modifier.size(glyphSize), tint = ink)
        }
    }
    }
}
