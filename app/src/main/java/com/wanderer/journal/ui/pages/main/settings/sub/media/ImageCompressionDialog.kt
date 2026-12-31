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
import com.wanderer.journal.helpers.file.MediaFileInfo
import com.wanderer.journal.helpers.file.compress.CompressionPreview
import com.wanderer.journal.helpers.file.compress.ImageFormat
import com.wanderer.journal.helpers.file.compress.compressionErrorRes
import com.wanderer.journal.helpers.file.compressImage
import com.wanderer.journal.helpers.text.shortenFileSize
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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

    val qualityLabel = stringResource(R.string.media_compress_quality)
    val qualityValue = stringResource(R.string.media_compress_quality_value, quality)

    var saving by remember(file.uri) {
        mutableStateOf(false)
    }

    var preview by remember(file.uri, compressionQuality) {
        mutableStateOf<CompressionPreview?>(null)
    }

    var failureRes by remember(file.uri, compressionQuality) {
        mutableStateOf<Int?>(null)
    }

    val confirmation = remember(file.uri, compressionQuality) {
        CompletableDeferred<Boolean>()
    }

    val currentOnCompressed by rememberUpdatedState(onCompressed)

    // 仅在实际压缩质量发生变化时重新执行
    LaunchedEffect(file.uri, compressionQuality) {
        val saved = try {
            val tempDir = withContext(Dispatchers.IO) {
                DirectoryPaths.COMPRESS_TEMP.getDir(context)
            }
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
            failureRes = e.compressionErrorRes()
            saving = false
            return@LaunchedEffect
        }

        if (saved) {
            currentOnCompressed()
        } else if (saving) {
            saving = false
            failureRes = R.string.media_compress_error
        }
    }

    AlertDialog(
        onDismissRequest = {
            if (!saving) onDismiss()
        },
        title = {
            Text(stringResource(R.string.media_compress_title))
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
                        qualityValue,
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
                        stateDescription = qualityValue
                    }
                )

                val result = preview
                val errorRes = failureRes

                when {
                    adjusting -> {
                        // 滑动期间不展示旧质量对应的压缩结果
                        Text(
                            stringResource(R.string.media_compress_release_to_preview),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    errorRes != null -> {
                        Text(
                            stringResource(errorRes),
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    result != null -> {
                        CompressionResult(result)
                    }

                    else -> {
                        Text(
                            stringResource(R.string.media_compress_preview)
                        )

                        LinearProgressIndicator(
                            Modifier.fillMaxWidth()
                        )
                    }
                }

                Text(
                    stringResource(R.string.media_compress_confirm_message),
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
                        failureRes == null,
                onClick = {
                    saving = true
                    confirmation.complete(true)
                }
            ) {
                Text(
                    stringResource(
                        if (saving) R.string.media_compressing
                        else R.string.media_compress_title
                    )
                )
            }
        },
        dismissButton = {
            TextButton(
                enabled = !saving,
                onClick = onDismiss
            ) {
                Text(stringResource(R.string.common_action_cancel))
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
            R.string.media_compress_size,
            if (showBytes) stringResource(R.string.media_compress_bytes, result.originalBytes) else original,
            if (showBytes) stringResource(R.string.media_compress_bytes, result.targetBytes) else target
        ),
        style = MaterialTheme.typography.titleMedium,
        color = color
    )
    Text(stringResource(R.string.media_compress_dimensions, result.width, result.height))
    if (!result.isSmaller) Text(stringResource(R.string.media_compress_not_smaller), color = color)
    if (result.format == ImageFormat.PNG) Text(stringResource(R.string.media_compress_png))
}
