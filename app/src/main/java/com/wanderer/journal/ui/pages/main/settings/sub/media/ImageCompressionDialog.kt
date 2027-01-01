package com.wanderer.journal.ui.pages.main.settings.sub.media

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wanderer.journal.R
import com.wanderer.journal.helpers.file.CompressionChoice
import com.wanderer.journal.helpers.file.MediaFileInfo
import com.wanderer.journal.helpers.file.compress.CompressionComparison
import com.wanderer.journal.helpers.file.compress.CompressionOptions
import com.wanderer.journal.helpers.file.compress.CompressionPreview
import com.wanderer.journal.helpers.file.compress.ImageFormat
import com.wanderer.journal.helpers.file.compress.compressionErrorRes
import com.wanderer.journal.helpers.file.compressImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred

@Composable
internal fun ImageCompressionDialog(
    file: MediaFileInfo,
    onDismiss: () -> Unit,
    onCompressed: (originalRemoved: Boolean) -> Unit
) {
    val context = LocalContext.current
    var options by remember(file.uri) { mutableStateOf(CompressionOptions()) }
    var chosen by remember(file.uri) { mutableStateOf<ImageFormat?>(null) }
    var adjusting by remember(file.uri) { mutableStateOf(false) }
    var saving by remember(file.uri) { mutableStateOf(false) }
    var colorValid by remember(file.uri) { mutableStateOf(true) }

    // 重算时保留原图属性和控制区，旧的预览与覆盖许可均不可复用。
    var original by remember(file.uri) { mutableStateOf<CompressionComparison?>(null) }
    var batch by remember(file.uri, options) { mutableStateOf<CompressionComparison?>(null) }
    var failure by remember(file.uri, options) { mutableStateOf<Int?>(null) }
    val confirmation = remember(file.uri, options) { CompletableDeferred<CompressionChoice>() }
    val currentOnCompressed by rememberUpdatedState(onCompressed)
    val format = chosen ?: original?.original
    val preview = batch?.previews?.get(format)
    val error = failure ?: batch?.errors?.get(format)
    val showBackground = format == ImageFormat.JPEG && original?.hasTransparency == true
    var allowExifLoss by remember(file.uri, options, format) { mutableStateOf(false) }

    LaunchedEffect(file.uri, options) {
        val removed = try {
            compressImage(context, file.uri, options, onProgress = { progress ->
                if (progress.previews.isEmpty() && progress.errors.isEmpty()) original = progress
                batch = progress
            }, awaitConfirmation = { confirmation.await() })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failure = e.compressionErrorRes()
            saving = false
            return@LaunchedEffect
        }
        currentOnCompressed(removed)
    }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(stringResource(R.string.media_compress_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).animateContentSize()
            ) {
                Text(file.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                original?.let { info ->
                    FormatChooser(
                        original = info.original,
                        selected = format ?: info.original,
                        batch = batch.takeUnless { adjusting },
                        enabled = !saving && !adjusting,
                        onSelect = {
                            if (it != format) allowExifLoss = false
                            chosen = it
                        }
                    )
                    CompressionSlider(
                        label = stringResource(R.string.media_compress_scale),
                        value = options.scalePercent, enabled = !saving,
                        onAdjusting = { adjusting = it },
                        onCommit = { options = options.copy(scalePercent = it) }
                    )
                    AnimatedVisibility(visible = format != ImageFormat.PNG) {
                        CompressionSlider(
                            label = stringResource(R.string.media_compress_quality),
                            value = options.quality, enabled = !saving,
                            onAdjusting = { adjusting = it },
                            onCommit = { options = options.copy(quality = it) }
                        )
                    }
                    AnimatedVisibility(visible = format == ImageFormat.PNG) {
                        Note(stringResource(R.string.media_compress_png))
                    }
                    AnimatedVisibility(visible = preview?.losesExif == true && error == null && !adjusting) {
                        Column {
                            Note(stringResource(R.string.media_compress_exif_loss), warning = true)
                            Row(
                                modifier = Modifier.fillMaxWidth().toggleable(
                                    value = allowExifLoss, enabled = !saving, role = Role.Checkbox,
                                    onValueChange = { allowExifLoss = it }
                                ).padding(vertical = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(checked = allowExifLoss, onCheckedChange = null, enabled = !saving)
                                Text(stringResource(R.string.media_compress_allow_exif_loss))
                            }
                        }
                    }
                    AnimatedVisibility(visible = showBackground) {
                        JpegBackground(
                            color = options.jpegBackground, enabled = !saving,
                            onChange = { color ->
                                colorValid = color != null
                                if (color != null) options = options.copy(jpegBackground = color)
                            }
                        )
                    }
                    LaunchedEffect(showBackground) { if (!showBackground) colorValid = true }
                    AnimatedVisibility(visible = info.hasHdr && format != ImageFormat.JPEG) {
                        Note(
                            stringResource(R.string.media_compress_hdr, stringResource((format ?: info.original).label)),
                            warning = true
                        )
                    }
                }

                Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    when {
                        adjusting -> Note(stringResource(R.string.media_compress_release_to_preview))
                        error != null -> Note(stringResource(error), warning = true)
                        preview == null -> {
                            Note(stringResource(R.string.media_compress_preview))
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                        }
                        else -> {
                            CompressionResult(preview)
                            if (batch?.sizeLimited == true) Note(stringResource(R.string.media_compress_limited))
                            if (preview.outputName != file.name) {
                                Note(stringResource(R.string.media_compress_rename, preview.outputName))
                            }
                        }
                    }
                }
                if (preview?.outputName == file.name) Note(stringResource(R.string.media_compress_confirm_message))
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving && !adjusting && error == null && (!showBackground || colorValid) &&
                    preview?.canReplace(allowExifLoss) == true,
                onClick = {
                    if (preview != null && confirmation.complete(CompressionChoice(preview.format, allowExifLoss))) {
                        saving = true
                    }
                }
            ) {
                Text(stringResource(if (saving) R.string.media_compressing else R.string.media_compress_title))
            }
        },
        dismissButton = {
            TextButton(enabled = !saving, onClick = onDismiss) {
                Text(stringResource(R.string.common_action_cancel))
            }
        }
    )
}

@Composable
internal fun Note(message: String, warning: Boolean = false) {
    Text(
        message, modifier = Modifier.padding(vertical = 4.dp),
        style = MaterialTheme.typography.bodySmall,
        color = if (warning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun CompressionResult(result: CompressionPreview) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val color by animateColorAsState(
        if (result.isSmaller) {
            if (dark) Color(0xFF81C995) else Color(0xFF137333)
        } else MaterialTheme.colorScheme.error
    )
    val original = compressionFileSize(result.originalBytes)
    val target = compressionFileSize(result.targetBytes)
    val showBytes = original == target && result.originalBytes != result.targetBytes
    val size = stringResource(
        R.string.media_compress_size,
        if (showBytes) stringResource(R.string.media_compress_bytes, result.originalBytes) else original,
        if (showBytes) stringResource(R.string.media_compress_bytes, result.targetBytes) else target
    )
    AnimatedContent(targetState = size) { text ->
        Text(text, style = MaterialTheme.typography.titleMedium, color = color)
    }
    Text(stringResource(R.string.media_compress_dimensions, result.width, result.height))
    if (!result.isSmaller) Note(stringResource(R.string.media_compress_not_smaller), warning = true)
}
