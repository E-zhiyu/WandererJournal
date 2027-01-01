package com.wanderer.journal.ui.pages.media

import android.content.res.Configuration
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.net.toUri
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.Interval
import com.wanderer.journal.helpers.LocationHelper
import com.wanderer.journal.helpers.file.MediaDetail
import com.wanderer.journal.helpers.file.getMediaDetail
import com.wanderer.journal.helpers.text.shortenFileSize
import com.wanderer.journal.ui.components.screen.LazyLargeTopAppBarScaffold
import com.wanderer.journal.ui.components.dialogs.ExceptionDialog
import com.wanderer.journal.ui.theme.LocalDateTimeFormats
import com.wanderer.journal.ui.theme.MaterialAppTheme
import kotlin.math.roundToLong

private sealed interface MediaInfoUiState {
    data object Loading : MediaInfoUiState
    data class Success(val detail: MediaDetail) : MediaInfoUiState
    data class Error(val message: String) : MediaInfoUiState
}

@Composable
fun MediaInfoScreen(
    uri: String,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val resources = LocalResources.current

    var state by remember { mutableStateOf<MediaInfoUiState>(MediaInfoUiState.Loading) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // 异步加载媒体详情
    LaunchedEffect(uri) {
        state = MediaInfoUiState.Loading
        state = try {
            MediaInfoUiState.Success(getMediaDetail(context, uri.toUri()))
        } catch (e: Exception) {
            MediaInfoUiState.Error(e.message ?: resources.getString(R.string.media_info_load_failed))
        }
    }

    // 错误对话框（仅用于 Success 之后的额外错误；加载错误也可复用）
    if (errorMessage != null) {
        ExceptionDialog(
            onDismiss = { errorMessage = null },
            message = errorMessage!!
        )
    }

    when (val s = state) {
        is MediaInfoUiState.Loading -> {
        }

        is MediaInfoUiState.Error -> {
            Text(
                text = s.message,
                color = MaterialTheme.colorScheme.error
            )
        }

        is MediaInfoUiState.Success -> {
            MediaInfoContent(
                detail = s.detail,
                onNavigateBack = onNavigateBack
            )
        }
    }
}

@Composable
private fun MediaInfoContent(
    detail: MediaDetail,
    onNavigateBack: () -> Unit
) {
    LazyLargeTopAppBarScaffold(
        title = stringResource(R.string.media_info),
        onNavigateBack = onNavigateBack
    ) {
        // 时间信息
        item {
            Row(
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.media_shot_time_label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.outline
                )
                Text(
                    text = detail.dateTime?.let { dateTime ->
                        val formats = LocalDateTimeFormats.current
                        stringResource(
                            R.string.media_shot_date_time_format,
                            dateTime.format(formats.date),
                            dateTime.format(formats.weekday),
                            dateTime.format(formats.time)
                        )
                    } ?: stringResource(R.string.common_label_not_applicable),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        // 文件信息
        item {
            Spacer(modifier = Modifier.height(Interval.DefaultPadding))
            Row(
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.media_file_info_label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.outline
                )
                Column(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // 文件名
                    Text(
                        text = detail.fileName ?: stringResource(R.string.common_label_not_applicable),
                        style = MaterialTheme.typography.bodyMedium,
                        overflow = TextOverflow.Ellipsis,
                        maxLines = 1,
                    )

                    val sizeDisplay = String.format(
                        LocalLocale.current.platformLocale,
                        "%s  %d×%dpx",
                        shortenFileSize(detail.size),
                        detail.width,
                        detail.height
                    )
                    // 文件大小和像素尺寸大小
                    Text(
                        text = sizeDisplay,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        // 拍摄参数（设备为空则整块隐藏）
        if (!detail.device.isNullOrEmpty()) {
            item {
                Spacer(modifier = Modifier.height(Interval.DefaultPadding))
                Row {
                    Text(
                        text = stringResource(R.string.media_param_info),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.outline
                    )

                    Column(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = detail.device,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.outline,
                        )

                        val shutterDisplay = if (detail.shutter < 1.0 && detail.shutter > 0) {
                            "1/${(1.0 / detail.shutter).roundToLong()}"
                        } else {
                            detail.shutter.toString()
                        }
                        val param1 = String.format(
                            LocalLocale.current.platformLocale,
                            "f/%.2f  %ss  ISO%d",
                            detail.aperture, shutterDisplay, detail.iso
                        )
                        val param2 = String.format(
                            LocalLocale.current.platformLocale,
                            "%.2fmm  %s",
                            detail.focalLength,
                            if (detail.isFlashUsed) {
                                stringResource(R.string.media_flash_used)
                            } else {
                                stringResource(R.string.media_flash_not_used)
                            }
                        )
                        Text(param1, style = MaterialTheme.typography.bodyMedium)
                        Text(param2, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        // 拍摄地点
        if (detail.latitude != null && detail.longitude != null) {
            item {
                Spacer(modifier = Modifier.height(Interval.DefaultPadding))
                Row(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.media_shot_location_label),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.outline
                    )
                    Text(
                        text = LocationHelper.locationToString(
                            LocalResources.current,
                            detail.latitude,
                            detail.longitude,
                            null,
                            true
                        )
                    )
                }
            }
        }
    }
}

@Preview(
    name = "Light Mode",
    showBackground = true,
    showSystemUi = true,
    uiMode = Configuration.UI_MODE_NIGHT_NO
)
@Preview(
    name = "Dark Mode",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun MediaInfoPreview() {
    MaterialAppTheme {
        MediaInfoScreen(
            uri = "",
            onNavigateBack = {}
        )
    }
}
