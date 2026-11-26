package crow.evilo.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import crow.evilo.app.resources.*
import crow.evilo.appearance.AppearanceSettings
import crow.evilo.appearance.CustomThemeColors
import crow.evilo.ui.EviloIcons
import crow.evilo.ui.EviloAnimatedText
import crow.evilo.ui.EviloLayout
import crow.evilo.ui.EviloSpacing
import crow.evilo.ui.themeForeground
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

@Composable
internal fun AppearanceCustomColorsEditor(
    settings: AppearanceSettings,
    savedColors: CustomThemeColors,
    enabled: Boolean,
    canApply: Boolean,
    onColorChange: (Int, Int) -> Unit,
    onReset: () -> Unit,
    onApply: (Offset?) -> Unit,
) {
    var slot by rememberSaveable { mutableStateOf(0) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var origin by remember { mutableStateOf<Offset?>(null) }
    val colors = settings.customColors
    val values = listOf(colors.primary, colors.secondary, colors.tertiary)
    val labels = listOf(stringResource(Res.string.appearance_primary), stringResource(Res.string.appearance_secondary),
        stringResource(Res.string.appearance_tertiary))
    Column(Modifier.fillMaxWidth().padding(EviloSpacing.Large),
        verticalArrangement = Arrangement.spacedBy(EviloSpacing.Medium)) {
        Text(stringResource(Res.string.appearance_custom_hint), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(EviloSpacing.Small)) {
            Text(stringResource(Res.string.appearance_live_preview), style = MaterialTheme.typography.labelLarge)
            AppearanceThemePreview(settings, Modifier.width(160.dp))
        }
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(EviloSpacing.Small)) {
            values.forEachIndexed { index, color ->
                val selected = slot == index
                Surface(
                    modifier = Modifier.weight(1f).selectable(selected, enabled = enabled, role = Role.RadioButton,
                        onClick = { slot = index; editing = true }),
                    shape = MaterialTheme.shapes.medium,
                    color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(EviloLayout.BorderWidth,
                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(Modifier.padding(EviloSpacing.Small), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(EviloSpacing.Small)) {
                        val swatch = Color(0xFF000000L or color.toLong())
                        Surface(shape = CircleShape, color = swatch,
                            border = BorderStroke(EviloLayout.BorderWidth, MaterialTheme.colorScheme.outline)) {
                            Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                                if (selected) Icon(EviloIcons.Check, null, Modifier.size(18.dp), tint = themeForeground(swatch))
                            }
                        }
                        Text(labels[index], style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center,
                            minLines = 2, color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
                                else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
        if (editing) {
            EviloAnimatedText(stringResource(Res.string.appearance_editing_color, labels[slot]), style = MaterialTheme.typography.titleSmall)
            key(slot) { AppearanceHsvPicker(values[slot], enabled) { onColorChange(slot, it) } }
        } else TextButton(onClick = { editing = true }, enabled = enabled) {
            Text(stringResource(Res.string.appearance_edit_colors))
        }
        Button(
            modifier = Modifier.fillMaxWidth().onGloballyPositioned { origin = it.boundsInRoot().center },
            onClick = { onApply(origin) },
            enabled = enabled && canApply,
        ) {
            Text(stringResource(Res.string.appearance_apply_custom))
        }
        if (editing || colors != savedColors) TextButton(
            onClick = { onReset(); editing = false }, enabled = enabled,
        ) {
            Text(stringResource(Res.string.home_cancel))
        }
    }
}

@Composable
private fun AppearanceHsvPicker(rgb: Int, enabled: Boolean, onChange: (Int) -> Unit) {
    // Retain hue while saturation or brightness is zero; RGB alone loses that information.
    var hsv by remember { mutableStateOf(appearanceRgbToHsv(rgb)) }
    var emittedRgb by remember { mutableStateOf(rgb) }
    val current = if (emittedRgb == rgb) hsv else appearanceRgbToHsv(rgb)
    fun update(next: AppearanceHsv) {
        hsv = next
        emittedRgb = next.rgb()
        onChange(emittedRgb)
    }
    val hue = stringResource(Res.string.appearance_hue)
    val saturation = stringResource(Res.string.appearance_saturation)
    val brightness = stringResource(Res.string.appearance_brightness)
    AppearanceColorSlider(hue, current.hue, 0f..360f,
        stringResource(Res.string.appearance_degrees, current.hue.roundToInt()),
        (0..6).map { Color.hsv(it * 60f, 1f, 1f) }, enabled) { update(current.copy(hue = it)) }
    AppearanceColorSlider(saturation, current.saturation * 100f, 0f..100f,
        stringResource(Res.string.appearance_percent, (current.saturation * 100).roundToInt()),
        listOf(Color.hsv(current.hue, 0f, current.value), Color.hsv(current.hue, 1f, current.value)), enabled) {
        update(current.copy(saturation = it / 100f))
    }
    AppearanceColorSlider(brightness, current.value * 100f, 0f..100f,
        stringResource(Res.string.appearance_percent, (current.value * 100).roundToInt()),
        listOf(Color.Black, Color.hsv(current.hue, current.saturation, 1f)), enabled) { update(current.copy(value = it / 100f)) }
}

@Composable
private fun AppearanceColorSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    description: String,
    gradient: List<Color>,
    enabled: Boolean,
    onChange: (Float) -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        EviloAnimatedText(description, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    val outline = MaterialTheme.colorScheme.outline
    Box(Modifier.fillMaxWidth().height(EviloLayout.MinimumTouchTarget).drawBehind {
        val inset = 12.dp.toPx()
        val height = 12.dp.toPx()
        val trackWidth = (size.width - inset * 2).coerceAtLeast(0f)
        val position = Offset(inset, (size.height - height) / 2)
        drawRoundRect(outline, position - Offset(1.dp.toPx(), 1.dp.toPx()),
            Size(trackWidth + 2.dp.toPx(), height + 2.dp.toPx()), CornerRadius(height))
        drawRoundRect(Brush.horizontalGradient(gradient, startX = inset, endX = size.width - inset), position,
            Size(trackWidth, height), CornerRadius(height), alpha = if (enabled) 1f else 0.38f)
    }) {
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label; stateDescription = description },
            colors = SliderDefaults.colors(
                activeTrackColor = Color.Transparent,
                inactiveTrackColor = Color.Transparent,
                disabledActiveTrackColor = Color.Transparent,
                disabledInactiveTrackColor = Color.Transparent,
            ),
        )
    }
}

internal data class AppearanceHsv(val hue: Float, val saturation: Float, val value: Float) {
    fun rgb(): Int = Color.hsv(hue.coerceIn(0f, 360f), saturation.coerceIn(0f, 1f), value.coerceIn(0f, 1f)).toArgb() and 0xFFFFFF
}

internal fun appearanceRgbToHsv(rgb: Int): AppearanceHsv {
    val red = ((rgb shr 16) and 0xFF) / 255f
    val green = ((rgb shr 8) and 0xFF) / 255f
    val blue = (rgb and 0xFF) / 255f
    val maximum = maxOf(red, green, blue)
    val minimum = minOf(red, green, blue)
    val delta = maximum - minimum
    val hue = when {
        delta == 0f -> 0f
        maximum == red -> 60f * (((green - blue) / delta) % 6f)
        maximum == green -> 60f * ((blue - red) / delta + 2f)
        else -> 60f * ((red - green) / delta + 4f)
    }
    return AppearanceHsv(if (hue < 0f) hue + 360f else hue, if (maximum == 0f) 0f else delta / maximum, maximum)
}
