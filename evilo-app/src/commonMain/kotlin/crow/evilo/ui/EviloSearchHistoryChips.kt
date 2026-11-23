package crow.evilo.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.InputChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import crow.evilo.app.resources.*
import org.jetbrains.compose.resources.stringResource

/** Shared presentation; callers own the persistent scope and submit behavior. */
@Composable
fun EviloSearchHistoryChips(
    history: List<String>,
    onPick: (String) -> Unit,
    onRemove: (String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    termModifier: @Composable (String) -> Modifier = { Modifier },
) {
    if (history.isEmpty()) return
    var expanded by rememberSaveable { mutableStateOf(false) }
    val expandable = history.size > 3
    val arrowRotation by animateFloatAsState(if (expanded && expandable) 180f else 0f,
        EviloMotion.componentSpec(), label = "search-history-arrow")
    Column(modifier.animateContentSize(EviloMotion.componentSpec())) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { expanded = !expanded }, enabled = expandable) {
                Text(stringResource(Res.string.search_history_title), style = MaterialTheme.typography.labelLarge)
                if (expandable) Icon(EviloIcons.Down,
                    stringResource(if (expanded) Res.string.search_history_collapse else Res.string.search_history_expand),
                    Modifier.graphicsLayer { rotationZ = arrowRotation })
            }
            TextButton(onClick = onClear) { Text(stringResource(Res.string.search_history_clear)) }
        }
        HistoryRow(history.take(3), onPick, onRemove, termModifier)
        AnimatedVisibility(expanded && expandable,
            enter = fadeIn(EviloMotion.componentSpec()), exit = fadeOut(EviloMotion.exitSpec())) {
            HistoryRow(history.drop(3), onPick, onRemove, termModifier)
        }
    }
}

@Composable
private fun HistoryRow(
    history: List<String>,
    onPick: (String) -> Unit,
    onRemove: (String) -> Unit,
    termModifier: @Composable (String) -> Modifier,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(EviloSpacing.Small)) {
        history.forEach { term ->
            key(term) {
                InputChip(selected = false, onClick = { onPick(term) },
                    label = { Text(term, modifier = termModifier(term), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    trailingIcon = {
                        IconButton(onClick = { onRemove(term) }) {
                            Icon(EviloIcons.Close, stringResource(Res.string.search_history_remove, term),
                                Modifier.size(EviloLayout.InlineIconSize))
                        }
                    })
            }
        }
    }
}
