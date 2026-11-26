package crow.evilo.feature.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import crow.evilo.app.resources.Res
import crow.evilo.app.resources.reader_chapter_group_all
import crow.evilo.app.resources.reader_chapter_group_ungrouped
import crow.evilo.ui.EviloIcons
import crow.evilo.ui.EviloLayout
import crow.evilo.ui.EviloSpacing
import org.jetbrains.compose.resources.stringResource

/** Shared by work details and the reader picker; an absent metadata group keeps legacy lists flat. */
@Composable
internal fun ChapterGroupSelector(
    groups: List<ChapterGroup>,
    selectedGroup: ChapterGroupId?,
    onSelect: (ChapterGroupId?) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    if (groups.isEmpty()) return
    val effectiveGroup = selectedGroup?.takeIf { selected -> groups.any { it.id == selected } }
    LazyRow(
        modifier = modifier.fillMaxWidth().selectableGroup(),
        contentPadding = PaddingValues(horizontal = EviloSpacing.Large),
        horizontalArrangement = Arrangement.spacedBy(EviloSpacing.Small),
    ) {
        item(key = "all") {
            FilterChip(
                selected = effectiveGroup == null,
                onClick = { onSelect(null) },
                label = { Text(stringResource(Res.string.reader_chapter_group_all)) },
                leadingIcon = if (effectiveGroup == null) { { Icon(EviloIcons.Check, null) } } else null,
                enabled = enabled,
                modifier = Modifier.heightIn(min = EviloLayout.MinimumTouchTarget),
            )
        }
        // Length-prefix the namespace: different namespace/value pairs cannot alias a lazy key.
        items(groups, key = { "${it.id.namespace.length}:${it.id.namespace}${it.id.value}" }) { group ->
            FilterChip(
                selected = group.id == effectiveGroup,
                onClick = { onSelect(group.id) },
                label = { Text(group.name ?: stringResource(Res.string.reader_chapter_group_ungrouped)) },
                leadingIcon = if (group.id == effectiveGroup) { { Icon(EviloIcons.Check, null) } } else null,
                enabled = enabled,
                modifier = Modifier.heightIn(min = EviloLayout.MinimumTouchTarget),
            )
        }
    }
}
