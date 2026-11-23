package crow.evilo.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import crow.evilo.app.resources.*
import crow.evilo.appearance.AppearanceSettings
import crow.evilo.appearance.ThemePreset
import crow.evilo.ui.EviloIcons
import crow.evilo.ui.EviloLayout
import crow.evilo.ui.EviloRadius
import crow.evilo.ui.EviloSpacing
import crow.evilo.ui.eviloColorScheme
import crow.evilo.ui.platformDynamicColorScheme
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun AppearanceThemeCard(
    settings: AppearanceSettings,
    title: String,
    selected: Boolean,
    enabled: Boolean,
    onSelect: (Offset?) -> Unit,
    modifier: Modifier = Modifier.width(160.dp),
    onFullscreen: (() -> Unit)? = null,
) {
    var origin by remember { mutableStateOf<Offset?>(null) }
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(EviloSpacing.Small),
    ) {
        val cardShape = MaterialTheme.shapes.large
        Box(Modifier.fillMaxWidth().border(
            BorderStroke(if (selected) 3.dp else EviloLayout.BorderWidth,
                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
            cardShape,
        ).clip(cardShape)) {
            Surface(
                modifier = Modifier.fillMaxWidth().onGloballyPositioned { origin = it.boundsInRoot().center }
                    .selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = { onSelect(origin) })
                    .semantics { contentDescription = title },
                shape = cardShape,
            ) {
                Box(Modifier.padding(4.dp)) {
                    AppearanceThemePreview(settings, Modifier.fillMaxWidth())
                    if (selected) Surface(
                        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ) {
                        Icon(EviloIcons.Check, null, Modifier.padding(4.dp).size(18.dp))
                    }
                }
            }
            if (onFullscreen != null) Surface(
                onClick = onFullscreen,
                enabled = enabled,
                modifier = Modifier.align(Alignment.BottomEnd).size(EviloLayout.MinimumTouchTarget),
                shape = RoundedCornerShape(topStart = EviloRadius.Large, topEnd = 0.dp,
                    bottomEnd = EviloRadius.Large, bottomStart = 0.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(EviloLayout.BorderWidth, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(AppearanceFullscreenIcon, stringResource(Res.string.appearance_view_all_themes), Modifier.size(22.dp))
                }
            }
        }
        Text(title, Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelLarge, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun AppearanceThemePreview(settings: AppearanceSettings, modifier: Modifier = Modifier) {
    val dark = settings.usesDarkTheme(isSystemInDarkTheme())
    val dynamic = if (settings.preset == ThemePreset.DYNAMIC) platformDynamicColorScheme(dark) else null
    val colors = remember(dark, settings, dynamic) { dynamic ?: eviloColorScheme(dark, settings) }
    MaterialTheme(colorScheme = colors) {
        Surface(modifier.clearAndSetSemantics {}, shape = MaterialTheme.shapes.medium, color = colors.background) {
            Column(Modifier.height(224.dp)) {
                Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(Res.string.home_browse), Modifier.weight(1f),
                        color = colors.onSurface, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 1)
                    Icon(EviloIcons.Search, null, Modifier.size(14.dp), tint = colors.onSurfaceVariant)
                }
                Surface(Modifier.padding(horizontal = 8.dp), shape = CircleShape, color = colors.surfaceContainerHigh) {
                    Row(Modifier.fillMaxWidth().padding(6.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(EviloIcons.Search, null, Modifier.size(12.dp), tint = colors.onSurfaceVariant)
                        Text(stringResource(Res.string.source_search), color = colors.onSurfaceVariant,
                            fontSize = 9.sp, lineHeight = 12.sp, maxLines = 1)
                    }
                }
                Row(Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PreviewMediaTile(Modifier.weight(1f), false)
                    PreviewMediaTile(Modifier.weight(1f), true)
                }
                Surface(Modifier.padding(horizontal = 8.dp), shape = CircleShape, color = colors.primaryContainer) {
                    Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(EviloIcons.Add, null, Modifier.size(12.dp), tint = colors.onPrimaryContainer)
                        Text(stringResource(Res.string.home_manage_sources), color = colors.onPrimaryContainer,
                            fontSize = 9.sp, lineHeight = 12.sp, maxLines = 1)
                    }
                }
                Spacer(Modifier.weight(1f))
                Surface(color = colors.surfaceContainer) {
                    Row(Modifier.fillMaxWidth().padding(6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Surface(shape = CircleShape, color = colors.secondaryContainer) {
                                Icon(EviloIcons.Browse, null, Modifier.padding(horizontal = 10.dp, vertical = 2.dp).size(14.dp),
                                    tint = colors.onSecondaryContainer)
                            }
                            Text(stringResource(Res.string.home_browse), color = colors.onSurface,
                                fontSize = 8.sp, lineHeight = 10.sp, maxLines = 1)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(EviloIcons.More, null, Modifier.padding(vertical = 2.dp).size(14.dp), tint = colors.onSurfaceVariant)
                            Text(stringResource(Res.string.home_more), color = colors.onSurfaceVariant,
                                fontSize = 8.sp, lineHeight = 10.sp, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

private val AppearanceFullscreenIcon = ImageVector.Builder("ThemeFullscreen", 24.dp, 24.dp, 24f, 24f)
    .addPath(
        PathParser().parsePathString("M8,3H3V8 M16,3H21V8 M3,16V21H8 M21,16V21H16").toNodes(),
        fill = null,
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
    ).build()

@Composable
private fun PreviewMediaTile(modifier: Modifier, alternate: Boolean) {
    val colors = MaterialTheme.colorScheme
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Surface(shape = MaterialTheme.shapes.small,
            color = if (alternate) colors.tertiaryContainer else colors.secondaryContainer) {
            Box(Modifier.fillMaxWidth().height(64.dp), contentAlignment = Alignment.Center) {
                Icon(if (alternate) EviloIcons.Novel else EviloIcons.Book, null, Modifier.size(28.dp),
                    tint = if (alternate) colors.onTertiaryContainer else colors.onSecondaryContainer)
            }
        }
        Text(stringResource(if (alternate) Res.string.kind_novel else Res.string.kind_manga), color = colors.onSurface,
            fontSize = 9.sp, lineHeight = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
