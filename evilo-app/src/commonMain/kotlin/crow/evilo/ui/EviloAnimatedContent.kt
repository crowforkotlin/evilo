package crow.evilo.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Transparent replacement motion; the owning action keeps its touch target and current semantics. */
@Composable
internal fun EviloAnimatedIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    label: String = "icon-replacement",
) {
    EviloReplacementTransition(
        targetState = imageVector,
        modifier = modifier.clearAndSetSemantics {
            if (contentDescription != null) this.contentDescription = contentDescription
        },
        scaleIcon = true,
        label = label,
    ) { Icon(it, null, tint = tint) }
}

/** Replaces only the text, not its surrounding surface or layout padding. */
@Composable
internal fun EviloAnimatedText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
    textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    label: String = "text-replacement",
) {
    EviloReplacementTransition(
        targetState = text,
        modifier = modifier.clearAndSetSemantics { this.text = AnnotatedString(text) },
        scaleIcon = false,
        label = label,
    ) {
        Text(it, color = color, style = style, textAlign = textAlign, maxLines = maxLines, overflow = overflow)
    }
}

@Composable
private fun <T> EviloReplacementTransition(
    targetState: T,
    modifier: Modifier,
    scaleIcon: Boolean,
    label: String,
    content: @Composable (T) -> Unit,
) {
    val active = LocalEviloPageActive.current
    val distance = with(LocalDensity.current) { (if (scaleIcon) 6.dp else 4.dp).roundToPx() }
    AnimatedContent(
        targetState = targetState,
        modifier = modifier.clipToBounds(),
        contentAlignment = Alignment.Center,
        label = label,
        transitionSpec = {
            val transform = if (!active) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                val enter = fadeIn(EviloMotion.replacementSpec()) +
                    slideInVertically(EviloMotion.replacementSpec()) { distance }
                val exit = fadeOut(EviloMotion.replacementSpec()) +
                    slideOutVertically(EviloMotion.replacementSpec()) { -distance } +
                    ExitTransition.KeepUntilTransitionsFinished
                if (scaleIcon) {
                    (enter + scaleIn(EviloMotion.replacementSpec(), initialScale = 0.82f)) togetherWith
                        (exit + scaleOut(EviloMotion.replacementSpec(), targetScale = 0.82f))
                } else enter togetherWith exit
            }
            transform.using(if (active) SizeTransform { _, _ -> EviloMotion.replacementSpec() } else null)
        },
    ) { content(it) }
}
