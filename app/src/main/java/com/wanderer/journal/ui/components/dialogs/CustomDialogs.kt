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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.hjq.permissions.XXPermissions
import com.hjq.permissions.permission.PermissionLists
import com.mikepenz.markdown.compose.LazyMarkdownSuccess
import com.mikepenz.markdown.m3.Markdown
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.Interval
import com.wanderer.journal.helpers.PermissionRequest
import com.wanderer.journal.helpers.requestAutoStartPermission
import com.wanderer.journal.helpers.requestLocationPermission
import com.wanderer.journal.helpers.requestPermission
import java.text.NumberFormat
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
 * @param scrollable 是否由脚手架提供垂直滚动。内容自带滚动时传入 false。
 * @param content 对话框的内容
 */
@Composable
fun DialogScaffold(
    onDismiss: () -> Unit,
    confirmTitle: String = stringResource(R.string.common_action_confirm),
    onConfirm: (() -> Unit)? = {},
    cancelTitle: String = stringResource(R.string.common_action_cancel),
    onCancel: (() -> Unit)? = {},
    title: String,
    scrollable: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    AlertDialog(
        modifier = Modifier.padding(top = 40.dp, bottom = 40.dp),
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier,
                content = content,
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

    val title = stringResource(R.string.error_dialog_title)
    val clipboardLabel = stringResource(
        R.string.common_clipboard_label, stringResource(R.string.common_app_name), title
    )

    DialogScaffold(
        confirmTitle = stringResource(R.string.common_action_copy_content),
        onConfirm = if (message.isEmpty()) null else {
            {
                scope.launch {
                    val clipData = ClipData.newPlainText(clipboardLabel, message)
                    val clipEntry = ClipEntry(clipData)
                    clipboard.setClipEntry(clipEntry)
                    Toast.makeText(context, context.getString(R.string.error_info_copied), Toast.LENGTH_SHORT).show()
                }
            }
        },
        onDismiss = onDismiss,
        title = title
    ) {
        Text(message.ifEmpty { stringResource(R.string.error_occurred) })
    }
}

/**
 * 支持纯文本和 Markdown 的消息对话框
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
    confirmTitle: String = stringResource(R.string.common_action_confirm),
    onConfirm: (() -> Unit)? = {},
    cancelTitle: String = stringResource(R.string.common_action_cancel),
    onCancel: (() -> Unit)? = {},
    title: String,
    message: String,
    markdown: Boolean = false,
) {
    DialogScaffold(
        confirmTitle = confirmTitle,
        onConfirm = onConfirm,
        cancelTitle = cancelTitle,
        onCancel = onCancel,
        onDismiss = onDismiss,
        title = title,
        scrollable = !markdown,
    ) {
        if (markdown) {
            Markdown(
                content = message,
                modifier = Modifier,
                success = { state, components, modifier ->
                    LazyMarkdownSuccess(state, components, modifier)
                },
            )
        } else {
            Text(message)
        }
    }
}

/**
 * 文本输入对话框，支持自定义初始值、标题、占位文本以及错误提示的显示时机与内容
 *
 * @param title 对话框标题
 * @param onDismiss 对话框消失回调，用于设置对话框状态
 * @param onConfirm 输入校验通过并点击确认后的回调，传入当前输入内容
 * @param label 输入框标签
 * @param initialValue 输入框的初始内容
 * @param placeholder 输入框为空时显示的占位文本
 * @param helpText 输入框底部的说明文本
 * @param confirmTitle 确认按钮的文本
 * @param cancelTitle 取消按钮的文本
 * @param singleLine 是否限制为单行输入
 * @param keyboardType 软键盘类型
 * @param inputFilter 在更新输入内容前过滤文本，包括粘贴的内容
 * @param disableConfirmOnError 输入无效时禁用确认按钮，与错误提示的显示时机无关
 * @param errorMessage 根据当前输入内容返回错误提示，返回 null 表示输入有效
 * @param showError 决定何时显示错误提示，第一个参数为当前输入内容，第二个参数为是否已点击过确认
 */
@Composable
fun EditTextDialog(
    title: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    label: String = "",
    initialValue: String = "",
    placeholder: String = "",
    helpText: String = "",
    confirmTitle: String = stringResource(R.string.common_action_confirm),
    cancelTitle: String = stringResource(R.string.common_action_cancel),
    singleLine: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    inputFilter: (String) -> String = { it },
    disableConfirmOnError: Boolean = false,
    errorMessage: @Composable (String) -> String? = { null },
    showError: (value: String, submitted: Boolean) -> Boolean = { _, submitted -> submitted },
) {
    val [value, setValue] = rememberSaveable { mutableStateOf(initialValue) }
    var submitted by rememberSaveable { mutableStateOf(false) }
    val requester = remember { FocusRequester() }
    val error = errorMessage(value)
    val isError = error != null && showError(value, submitted)
    val confirmEnabled = !disableConfirmOnError || error == null

    fun submit() {
        if (!confirmEnabled) return
        submitted = true
        if (error == null) {
            onConfirm(value)
            onDismiss()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            LaunchedEffect(Unit) { requester.requestFocus() }
            OutlinedTextField(
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(requester),
                label = if (label.isEmpty()) null else {
                    { Text(label) }
                },
                value = value,
                onValueChange = { setValue(inputFilter(it)) },
                singleLine = singleLine,
                placeholder = if (placeholder.isNotEmpty()) {
                    { Text(placeholder) }
                } else {
                    null
                },
                isError = isError,
                supportingText = { Text(if (isError) error else helpText) },
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
            )
        },
        confirmButton = {
            TextButton(onClick = ::submit, enabled = confirmEnabled) { Text(confirmTitle) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(cancelTitle) }
        },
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

            MessageDialog(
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
                confirmTitle = stringResource(R.string.common_action_go_to_request),
                title = stringResource(R.string.common_action_request_permission),
                message = permissionRequest.descriptionFun(permissionRequest.permissions),
                markdown = true,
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

            MessageDialog(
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
                confirmTitle = stringResource(R.string.common_action_go_to_request),
                title = stringResource(R.string.common_action_request_permission),
                message = permissionRequest.descriptionFun(listOf(fineLocation, coarseLocation)),
                markdown = true,
            )
        }

        // 自启动权限
        is PermissionRequest.AutoStart -> {
            MessageDialog(
                onDismiss = onDismiss,
                onConfirm = {
                    onDismiss()
                    requestAutoStartPermission(context)
                },
                confirmTitle = stringResource(R.string.common_action_go_to_request),
                title = stringResource(R.string.common_action_request_permission),
                message = permissionRequest.descriptionFun(emptyList()),
                markdown = true,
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
    confirmTitle: String = stringResource(R.string.common_action_confirm),
    onConfirm: (() -> Unit)? = {},
    cancelTitle: String = stringResource(R.string.common_action_cancel),
    onCancel: (() -> Unit)? = {},
    title: String,
    message: String? = null,
) {
    val locale = LocalLocale.current.platformLocale

    val isIndeterminate = total <= 0
    val progress = if (isIndeterminate) 0f else (current.toFloat() / total).coerceIn(0f..1f)
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = ProgressIndicatorDefaults.ProgressAnimationSpec
    )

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
                val percentFormat = remember(locale) {
                    NumberFormat.getPercentInstance(locale).apply {
                        minimumFractionDigits = 2
                        maximumFractionDigits = 2
                    }
                }
                Text(
                    text = stringResource(
                        R.string.common_progress_format, current, total, percentFormat.format(progress)
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }
    }
}
