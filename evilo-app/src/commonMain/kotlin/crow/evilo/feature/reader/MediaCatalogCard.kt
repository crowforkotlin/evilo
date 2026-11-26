package crow.evilo.feature.reader

import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import crow.evilo.app.SessionImages
import crow.evilo.app.resources.Res
import crow.evilo.app.resources.media_catalog_full_authors
import crow.evilo.app.resources.media_catalog_full_title
import crow.evilo.model.MediaItem
import crow.evilo.model.MediaKind
import crow.evilo.ui.EviloLayout
import crow.evilo.ui.EviloEllipsisText
import crow.evilo.ui.EviloSpacing
import crow.evilo.ui.LocalEviloPageActive
import org.jetbrains.compose.resources.stringResource

/** Only the image owns a rounded clip; the combined activation includes unpainted metadata. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MediaCatalogCard(item: MediaItem, images: SessionImages, transitions: SharedTransitionScope,
    shareCovers: Boolean, listLayout: Boolean, onItem: () -> Unit, onTitle: () -> Unit, onAuthors: () -> Unit,
    onPluginDetails: (() -> Unit)?, modifier: Modifier = Modifier) {
    val active = LocalEviloPageActive.current
    val video = item.id.kind == MediaKind.FILM || item.id.kind == MediaKind.ANIME
    val authors = item.authors.joinToString(", ")
    val titleLabel = stringResource(Res.string.media_catalog_full_title)
    val authorLabel = stringResource(Res.string.media_catalog_full_authors)
    val activation = modifier.fillMaxWidth().combinedClickable(enabled = active,
        interactionSource = remember { MutableInteractionSource() }, indication = null,
        onClick = { if (active) onItem() }).semantics(mergeDescendants = false) {
        customActions = buildList {
            if (item.title.isNotBlank()) add(CustomAccessibilityAction(titleLabel) {
                if (active) onTitle()
                active
            })
            if (authors.isNotBlank()) add(CustomAccessibilityAction(authorLabel) {
                if (active) onAuthors()
                active
            })
        }
    }
    val metadata: @Composable (Modifier) -> Unit = { contentModifier ->
        Column(contentModifier.padding(bottom = EviloSpacing.ExtraSmall),
            verticalArrangement = Arrangement.spacedBy(EviloLayout.CatalogTitleAuthorGap),
            horizontalAlignment = Alignment.CenterHorizontally) {
            CatalogText(item.title, MaterialTheme.typography.titleSmall, 2, author = false, onClick = onItem)
            CatalogText(authors, MaterialTheme.typography.bodySmall, 1, author = true, onClick = onItem)
        }
    }
    if (listLayout) {
        Row(activation, horizontalArrangement = Arrangement.spacedBy(EviloLayout.CatalogCoverTitleGap),
            verticalAlignment = Alignment.CenterVertically) {
            MediaCover(item, images, transitions, shareCovers,
                Modifier.width(if (video) EviloLayout.CatalogListVideoCoverWidth else EviloLayout.CatalogListCoverWidth)
                    .aspectRatio(if (video) 16f / 9f else 0.8f), onPluginDetails)
            metadata(Modifier.weight(1f))
        }
    } else {
        Column(activation, verticalArrangement = Arrangement.spacedBy(EviloLayout.CatalogCoverTitleGap)) {
            MediaCover(item, images, transitions, shareCovers,
                Modifier.fillMaxWidth().aspectRatio(if (video) 16f / 9f else 0.8f), onPluginDetails)
            metadata(Modifier.fillMaxWidth())
        }
    }
}

@Composable
internal fun CatalogText(text: String, style: TextStyle, lines: Int, author: Boolean,
    modifier: Modifier = Modifier, onClick: () -> Unit) {
    val slotHeight = with(LocalDensity.current) { style.lineHeight.toDp() * lines }
    Box(modifier.fillMaxWidth().heightIn(min = slotHeight), contentAlignment = Alignment.Center) {
        EviloEllipsisText(text, Modifier.fillMaxWidth(), style = style.copy(lineHeightStyle = LineHeightStyle(
            alignment = LineHeightStyle.Alignment.Center, trim = LineHeightStyle.Trim.None,
            mode = LineHeightStyle.Mode.Minimum)),
            color = if (author) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            maxLines = lines, textAlign = TextAlign.Center, onClick = onClick)
    }
}
