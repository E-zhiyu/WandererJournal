package com.wanderer.journal.ui.pages.main.settings.sub.media

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wanderer.journal.R
import com.wanderer.journal.helpers.file.compress.CompressionComparison
import com.wanderer.journal.helpers.file.compress.ImageFormat
import com.wanderer.journal.helpers.text.shortenFileSize
import kotlin.math.roundToInt

@get:StringRes
internal val ImageFormat.label: Int
    get() = when (this) {
        ImageFormat.JPEG -> R.string.media_compress_format_jpeg
        ImageFormat.PNG -> R.string.media_compress_format_png
        ImageFormat.WEBP -> R.string.media_compress_format_webp
    }

@Composable
internal fun compressionFileSize(bytes: Long): String =
    if (bytes < 1000) stringResource(R.string.media_compress_bytes, bytes) else shortenFileSize(bytes)

@Composable
internal fun FormatChooser(
    original: ImageFormat,
    selected: ImageFormat,
    batch: CompressionComparison?,
    enabled: Boolean,
    onSelect: (ImageFormat) -> Unit
) {
    var showHelp by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.media_compress_format), style = MaterialTheme.typography.labelLarge)
        IconButton(enabled = enabled, onClick = { showHelp = true }) {
            Icon(painterResource(R.drawable.outline_info_24), stringResource(R.string.media_compress_format_help))
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            Text(
                stringResource(R.string.media_compress_source_format, stringResource(original.label)),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (format in ImageFormat.entries) {
            val active = format == selected
            val surface by animateColorAsState(
                if (active) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
            )
            val ink by animateColorAsState(
                if (active) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
            )
            val size = batch?.previews?.get(format)?.targetBytes
            val detail = when {
                size != null -> compressionFileSize(size)
                batch?.errors?.containsKey(format) == true -> stringResource(R.string.media_compress_unavailable)
                else -> stringResource(R.string.media_compress_pending)
            }
            Column(
                modifier = Modifier.weight(1f).clip(MaterialTheme.shapes.medium).background(surface)
                    .selectable(active, enabled, Role.RadioButton) { onSelect(format) }
                    .padding(vertical = 9.dp, horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(stringResource(format.label), style = MaterialTheme.typography.titleSmall, color = ink)
                AnimatedContent(targetState = detail) { text ->
                    Text(text, style = MaterialTheme.typography.bodySmall, color = ink,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
    if (showHelp) {
        AlertDialog(
            onDismissRequest = { showHelp = false },
            title = { Text(stringResource(R.string.media_compress_format_help)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.media_compress_help_jpeg))
                    Text(stringResource(R.string.media_compress_help_png))
                    Text(stringResource(R.string.media_compress_help_webp))
                }
            },
            confirmButton = {
                TextButton(onClick = { showHelp = false }) { Text(stringResource(R.string.common_action_close)) }
            }
        )
    }
}

@Composable
internal fun CompressionSlider(
    label: String,
    value: Int,
    enabled: Boolean,
    onAdjusting: (Boolean) -> Unit,
    onCommit: (Int) -> Unit
) {
    val state = rememberSliderState(value = value.toFloat(), trackRange = 1f..100f)
    val percentage = stringResource(R.string.media_compress_quality_value, state.value.roundToInt())
    Column(Modifier.padding(top = 12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label)
            Text(percentage, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            state = state, enabled = enabled,
            onValueChange = {
                onAdjusting(true)
                state.value = it
            },
            onValueChangeFinished = {
                onCommit(state.value.roundToInt())
                onAdjusting(false)
            },
            modifier = Modifier.semantics {
                contentDescription = label
                stateDescription = percentage
            }
        )
    }
}

private enum class Background(@StringRes val label: Int, val argb: Int?) {
    WHITE(R.string.media_compress_white, android.graphics.Color.WHITE),
    BLACK(R.string.media_compress_black, android.graphics.Color.BLACK),
    CUSTOM(R.string.media_compress_custom, null)
}

@Composable
internal fun JpegBackground(color: Int, enabled: Boolean, onChange: (Int?) -> Unit) {
    var selected by remember {
        mutableStateOf(Background.entries.firstOrNull { it.argb == color } ?: Background.CUSTOM)
    }
    var hex by remember {
        mutableStateOf(if (selected == Background.CUSTOM) color.toUInt().toString(16).takeLast(6) else "808080")
    }
    fun customColor(): Int? = if (hex.length == 6) hex.toIntOrNull(16)?.or(0xff000000.toInt()) else null
    Column {
        Note(stringResource(R.string.media_compress_alpha))
        Row(Modifier.fillMaxWidth().selectableGroup()) {
            for (background in Background.entries) {
                val active = selected == background
                val tint by animateColorAsState(
                    if (active) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
                )
                Row(
                    Modifier.weight(1f).heightIn(min = 48.dp).clip(MaterialTheme.shapes.medium).background(tint)
                        .selectable(active, enabled, Role.RadioButton) {
                            selected = background
                            onChange(background.argb ?: customColor())
                        },
                    horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(16.dp).background(Color(background.argb ?: customColor() ?: color), CircleShape)
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape))
                    Text(stringResource(background.label), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        AnimatedVisibility(visible = selected == Background.CUSTOM) {
            val invalid = customColor() == null
            OutlinedTextField(
                modifier = Modifier.fillMaxWidth(), value = hex, enabled = enabled, singleLine = true,
                onValueChange = { value ->
                    hex = value.removePrefix("#").filter { it.digitToIntOrNull(16) != null }.take(6)
                    onChange(customColor())
                },
                label = { Text(stringResource(R.string.media_compress_color_hex)) },
                isError = invalid,
                supportingText = if (invalid) {
                    { Text(stringResource(R.string.media_compress_color_invalid)) }
                } else null
            )
        }
    }
}
