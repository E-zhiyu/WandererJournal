package com.wanderer.journal.ui.components.dialogs

import android.content.ClipData
import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hjq.permissions.XXPermissions
import com.hjq.permissions.permission.PermissionLists
import com.mikepenz.markdown.compose.LazyMarkdownSuccess
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.model.MarkdownState
import com.mikepenz.markdown.model.rememberMarkdownState
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.Interval
import com.wanderer.journal.helpers.PermissionRequest
import com.wanderer.journal.helpers.requestAutoStartPermission
import com.wanderer.journal.helpers.requestLocationPermission
import com.wanderer.journal.helpers.requestPermission
import kotlinx.coroutines.launch

/**
 * 对话框脚手架，可以自定义对话框内容
 *
 * @param onDismiss 对话框消失回调，用于设置对话框状态
 * @param confirmTitle 确认按钮的文本
 * @param onConfirm 确认按钮点击回调，传递 null 则不包含确认按钮
 * @param cancelTitle 取消按钮的文本
 * @param onCancel 取消按钮点击回调
 * @param title 对话框标题
 * @param content 对话框的内容
 */
@Composable
fun DialogScaffold(
    onDismiss: () -> Unit,
    confirmTitle: String = stringResource(R.string.confirm),
    onConfirm: (() -> Unit)? = {},
    cancelTitle: String = stringResource(R.string.cancel),
    onCancel: (() -> Unit)? = {},
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val scrollState = rememberScrollState()

    AlertDialog(
        modifier = Modifier.padding(top = 40.dp, bottom = 40.dp),
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(scrollState)
            ) {
                content()
            }
        },
        confirmButton = {
            onConfirm?.let {
                TextButton(onClick = {
                    it()
                    onDismiss()
                }) {
                    Text(confirmTitle)
                }
            }
        },
        dismissButton = {
            onCancel?.let {
                TextButton(onClick = {
                    it()
                    onDismiss()
                }) {
                    Text(cancelTitle)
                }
            }
        }
    )
}

/**
 * 显示错误对话框
 *
 * @param onDismiss 对话框消失回调
 * @param message 需要显示的内容
 */
@Composable
fun ExceptionDialog(
    onDismiss: () -> Unit,
    message: String
) {
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()

    val title = stringResource(R.string.error_info)

    DialogScaffold(
        confirmTitle = "复制内容",
        onConfirm = if (message.isEmpty()) null else {
            {
                scope.launch {
                    val clipData = ClipData.newPlainText("[Wanderer]$title", message)
                    val clipEntry = ClipEntry(clipData)
                    clipboard.setClipEntry(clipEntry)
                    Toast.makeText(context, "错误信息已复制", Toast.LENGTH_SHORT).show()
                }
            }
        },
        onDismiss = onDismiss,
        title = title
    ) {
        Text(message.ifEmpty { "发生错误" })
    }
}

/**
 * 带有操作的文本提示对话框
 *
 * @param onDismiss 对话框消失回调，用于设置对话框状态
 * @param confirmTitle 确认按钮的文本
 * @param onConfirm 确认按钮点击回调，传递 null 则不包含确认按钮
 * @param cancelTitle 取消按钮的文本
 * @param onCancel 取消按钮点击回调
 * @param title 对话框标题
 * @param message 对话框显示的文本内容
 * @param markdown 是否使用 Markdown 渲染消息
 */
@Composable
fun MessageDialog(
    onDismiss: () -> Unit,
    confirmTitle: String = stringResource(R.string.confirm),
    onConfirm: (() -> Unit)? = {},
    cancelTitle: String = stringResource(R.string.cancel),
    onCancel: (() -> Unit)? = {},
    title: String,
    message: String,
    markdown: Boolean = false,
) {
    if (markdown) {
        MarkdownDialog(
            onDismiss = onDismiss,
            confirmTitle = confirmTitle,
            onConfirm = onConfirm,
            cancelTitle = cancelTitle,
            onCancel = onCancel,
            title = title,
            message = rememberMarkdownState(message),
        )
        return
    }

    DialogScaffold(
        confirmTitle = confirmTitle,
        onConfirm = onConfirm,
        cancelTitle = cancelTitle,
        onCancel = onCancel,
        onDismiss = onDismiss,
        title = title
    ) {
        Text(message)
    }
}

/**
 * 带有操作的 Markdown 文本提示对话框
 *
 * @param onDismiss 对话框消失回调，用于设置对话框状态
 * @param confirmTitle 确认按钮的文本
 * @param onConfirm 确认按钮点击回调，传递 null 则不包含确认按钮
 * @param cancelTitle 取消按钮的文本
 * @param onCancel 取消按钮点击回调
 * @param title 对话框标题
 * @param message 对话框显示的文本内容
 */
@Composable
fun MarkdownDialog(
    onDismiss: () -> Unit,
    confirmTitle: String = stringResource(R.string.confirm),
    onConfirm: (() -> Unit)? = {},
    cancelTitle: String = stringResource(R.string.cancel),
    onCancel: (() -> Unit)? = {},
    title: String,
    message: MarkdownState,
) {
    AlertDialog(
        modifier = Modifier.padding(top = 40.dp, bottom = 40.dp),
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Markdown(
                markdownState = message,
                success = { state, components, _ ->
                    LazyMarkdownSuccess(
                        state = state,
                        components = components
                    )
                }
            )
        },
        confirmButton = {
            onConfirm?.let {
                TextButton(onClick = {
                    it()
                    onDismiss()
                }) {
                    Text(confirmTitle)
                }
            }
        },
        dismissButton = {
            onCancel?.let {
                TextButton(onClick = {
                    it()
                    onDismiss()
                }) {
                    Text(cancelTitle)
                }
            }
        }
    )
}

@Composable
fun PermissionExplanationDialog(
    permissionRequest: PermissionRequest,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val activity = LocalActivity.current

    when (permissionRequest) {
        // 其他普通权限
        is PermissionRequest.Common -> {
            if (XXPermissions.isGrantedPermissions(context, permissionRequest.permissions)) {
                permissionRequest.onAllGranted(permissionRequest.permissions)
                return
            }

            val message =
                rememberMarkdownState(permissionRequest.descriptionFun(permissionRequest.permissions))
            MarkdownDialog(
                onDismiss = onDismiss,
                onConfirm = {
                    onDismiss()
                    requestPermission(
                        context = context,
                        activity = activity,
                        onAllGranted = permissionRequest.onAllGranted,
                        onDoNotAskAgain = permissionRequest.onDoNotAskAgain,
                        onRequested = permissionRequest.onRequested,
                        permissions = permissionRequest.permissions
                    )
                },
                confirmTitle = stringResource(R.string.go_to_request),
                title = stringResource(R.string.request_permission),
                message = message
            )
        }

        // 定位权限
        is PermissionRequest.Location -> {
            val fineLocation = PermissionLists.getAccessFineLocationPermission()
            val coarseLocation = PermissionLists.getAccessCoarseLocationPermission()
            val isFineGranted = XXPermissions.isGrantedPermission(context, fineLocation)
            val isCoarseGranted = XXPermissions.isGrantedPermission(context, coarseLocation)
            if (isFineGranted && isCoarseGranted) {
                permissionRequest.hasFineLocation()
                return
            }

            val message = rememberMarkdownState(
                permissionRequest.descriptionFun(
                    listOf(
                        fineLocation,
                        coarseLocation
                    )
                )
            )
            MarkdownDialog(
                onDismiss = onDismiss,
                onConfirm = {
                    onDismiss()
                    requestLocationPermission(
                        context = context,
                        activity = activity,
                        hasFineLocation = permissionRequest.hasFineLocation,
                        onlyCoarseLocation = permissionRequest.onlyCoarseLocation,
                        onDoNotAskAgain = permissionRequest.onDoNotAskAgain,
                        onRequested = permissionRequest.onRequested
                    )
                },
                confirmTitle = stringResource(R.string.go_to_request),
                title = stringResource(R.string.request_permission),
                message = message
            )
        }

        // 自启动权限
        is PermissionRequest.AutoStart -> {
            val message = rememberMarkdownState(permissionRequest.descriptionFun(emptyList()))
            MarkdownDialog(
                onDismiss = onDismiss,
                onConfirm = {
                    onDismiss()
                    requestAutoStartPermission(context)
                },
                confirmTitle = stringResource(R.string.go_to_request),
                title = stringResource(R.string.request_permission),
                message = message
            )
        }
    }
}

/**
 * 进度条对话框
 *
 * @param current 当前的进度
 * @param total 总共需要完成的进度
 * @param onDismiss 对话框消失回调，用于设置对话框状态
 * @param confirmTitle 确认按钮的文本
 * @param onConfirm 确认按钮点击回调，传递 null 则不包含确认按钮
 * @param cancelTitle 取消按钮的文本
 * @param onCancel 取消按钮点击回调
 * @param title 对话框标题
 * @param message 进度条下方的说明文本
 */
@Composable
fun ProgressDialog(
    current: Int,
    total: Int,
    onDismiss: () -> Unit,
    confirmTitle: String = stringResource(R.string.confirm),
    onConfirm: (() -> Unit)? = {},
    cancelTitle: String = stringResource(R.string.cancel),
    onCancel: (() -> Unit)? = {},
    title: String,
    message: String? = null,
) {
    val locale = LocalLocale.current.platformLocale

    val progress = (current * 1f / total).coerceIn(0f..1f)
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = ProgressIndicatorDefaults.ProgressAnimationSpec
    )
    val isIndeterminate = total <= 0

    val modifier = Modifier.fillMaxWidth()

    DialogScaffold(
        onDismiss = onDismiss,
        confirmTitle = confirmTitle,
        onConfirm = onConfirm,
        cancelTitle = cancelTitle,
        onCancel = onCancel,
        title = title
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 进度条
            if (isIndeterminate) {
                LinearProgressIndicator(modifier = modifier)
            } else {
                LinearProgressIndicator(modifier = modifier, progress = { animatedProgress })
            }

            // 说明文本
            message?.let {
                Spacer(modifier = Modifier.height(Interval.DefaultPadding))
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.outline
                )
            }

            // 进度指示文本
            if (!isIndeterminate) {
                val percentage = String.format(
                    locale = locale,
                    format = "%.2f",
                    progress * 100
                )
                val progressStr = "${current}/${total} ($percentage%)"
                Text(
                    text = progressStr,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }
    }
}
