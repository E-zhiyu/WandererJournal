package com.wanderer.journal.ui.pages.main.settings.sub.media

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.enums.DirectoryPaths
import com.wanderer.journal.helpers.file.compress.CompressionPreview
import com.wanderer.journal.helpers.file.compress.ImageFormat
import com.wanderer.journal.helpers.file.MediaFileInfo
import com.wanderer.journal.helpers.file.compressImage
import com.wanderer.journal.helpers.text.shortenFileSize
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlin.math.roundToInt

/**
 * 图片压缩对话框，包含质量设置
 *
 * @param file 需要压缩的图片文件详细信息
 * @param onDismiss 消失回调
 * @param onCompressed 压缩完成回调
 */
@Composable
internal fun ImageCompressionDialog(
    file: MediaFileInfo,
    onDismiss: () -> Unit,
    onCompressed: () -> Unit
) {
    val context = LocalContext.current
    val slider = rememberSliderState(
        value = 80f,
        trackRange = 1f..100f
    )

    // 滑块实时质量，仅用于 UI 显示
    val quality by remember(slider) {
        derivedStateOf {
            slider.value.roundToInt()
        }
    }

    // 实际用于预压缩的质量
    var compressionQuality by remember(file.uri) {
        mutableIntStateOf(quality)
    }

    // 是否正在调节滑块
    var adjusting by remember(file.uri) {
        mutableStateOf(false)
    }

    val qualityLabel = stringResource(R.string.compress_quality)
    val failureLabel = stringResource(R.string.compress_error)

    var saving by remember(file.uri) {
        mutableStateOf(false)
    }

    var preview by remember(file.uri, compressionQuality) {
        mutableStateOf<CompressionPreview?>(null)
    }

    var failure by remember(file.uri, compressionQuality) {
        mutableStateOf<String?>(null)
    }

    val confirmation = remember(file.uri, compressionQuality) {
        CompletableDeferred<Boolean>()
    }

    val currentOnCompressed by rememberUpdatedState(onCompressed)

    // 仅在实际压缩质量发生变化时重新执行
    LaunchedEffect(file.uri, compressionQuality) {
        val tempDir = DirectoryPaths.COMPRESS_TEMP.getDir(context = context)
        val saved = try {
            compressImage(
                uri = file.uri,
                quality = compressionQuality,
                tempDir = tempDir
            ) { result ->
                preview = result
                result.isSmaller && confirmation.await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failure = e.localizedMessage ?: failureLabel
            saving = false
            return@LaunchedEffect
        }

        if (saved) {
            currentOnCompressed()
        } else if (saving) {
            saving = false
            failure = failureLabel
        }
    }

    AlertDialog(
        onDismissRequest = {
            if (!saving) onDismiss()
        },
        title = {
            Text(stringResource(R.string.compress))
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(
                    rememberScrollState()
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    file.name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(qualityLabel)

                    Text(
                        "$quality%",
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Slider(
                    state = slider,
                    enabled = !saving,

                    // 滑动过程中仅更新滑块状态
                    onValueChange = {
                        if (!saving) {
                            adjusting = true
                            slider.value = it
                        }
                    },

                    // 松手后更新实际压缩质量
                    onValueChangeFinished = {
                        if (!saving) {
                            compressionQuality =
                                slider.value.roundToInt()

                            adjusting = false
                        }
                    },

                    modifier = Modifier.semantics {
                        contentDescription = qualityLabel
                        stateDescription = "$quality%"
                    }
                )

                val result = preview

                when {
                    adjusting -> {
                        // 滑动期间不展示旧质量对应的压缩结果
                        Text(
                            "松手后预览压缩结果",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    failure != null -> {
                        Text(
                            failure.orEmpty(),
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    result != null -> {
                        CompressionResult(result)
                    }

                    else -> {
                        Text(
                            stringResource(R.string.compress_preview)
                        )

                        LinearProgressIndicator(
                            Modifier.fillMaxWidth()
                        )
                    }
                }

                Text(
                    stringResource(R.string.compress_confirm_message),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = preview?.isSmaller == true &&
                        !saving &&
                        !adjusting &&
                        quality == compressionQuality &&
                        failure == null,
                onClick = {
                    saving = true
                    confirmation.complete(true)
                }
            ) {
                Text(
                    stringResource(
                        if (saving) R.string.compressing
                        else R.string.compress
                    )
                )
            }
        },
        dismissButton = {
            TextButton(
                enabled = !saving,
                onClick = onDismiss
            ) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
private fun CompressionResult(result: CompressionPreview) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val color = when {
        result.isSmaller -> if (dark) Color(0xFF81C995) else Color(0xFF137333)
        else -> if (dark) Color(0xFFFFB4AB) else Color(0xFFB3261E)
    }
    val original = shortenFileSize(result.originalBytes)
    val target = shortenFileSize(result.targetBytes)
    // 两个数四舍五入到同一显示值时，展示字节数以免误判。
    val showBytes = original == target && result.originalBytes != result.targetBytes
    Text(
        text = stringResource(
            R.string.compress_size,
            if (showBytes) "${result.originalBytes} B" else original,
            if (showBytes) "${result.targetBytes} B" else target
        ),
        style = MaterialTheme.typography.titleMedium,
        color = color
    )
    Text(stringResource(R.string.compress_dimensions, result.width, result.height))
    if (!result.isSmaller) Text(stringResource(R.string.compress_not_smaller), color = color)
    if (result.format == ImageFormat.PNG) Text(stringResource(R.string.compress_png))
}
