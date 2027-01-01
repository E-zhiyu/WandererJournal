package com.wanderer.journal.ui.pages.main.settings.sub

import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.net.toUri
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.work.Data
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.hjq.permissions.permission.PermissionLists
import com.wanderer.journal.R
import com.wanderer.journal.automation.worker.WorkerScheduler
import com.wanderer.journal.automation.worker.backup.BackupWorker
import com.wanderer.journal.automation.worker.backup.RestoreWorker
import com.wanderer.journal.auxiliary.classes.Interval
import com.wanderer.journal.auxiliary.classes.Radius
import com.wanderer.journal.auxiliary.enums.settings.BackupFrequency
import com.wanderer.journal.auxiliary.enums.types.BackupDataType
import com.wanderer.journal.auxiliary.enums.unique.KeyStrings
import com.wanderer.journal.auxiliary.enums.unique.TagStrings
import com.wanderer.journal.data.save.store.viewmodels.AutoBackupViewModel
import com.wanderer.journal.data.save.store.viewmodels.dsAutoBackupViewModel
import com.wanderer.journal.helpers.PermissionRequest
import com.wanderer.journal.helpers.file.generateBackupFileName
import com.wanderer.journal.helpers.file.getReadablePathFromSafUri
import com.wanderer.journal.helpers.file.rememberCreateDocumentLauncherManual
import com.wanderer.journal.helpers.file.rememberDocumentLauncher
import com.wanderer.journal.helpers.file.rememberDocumentTreeLauncher
import com.wanderer.journal.ui.components.dialogs.ComposeCheckedTextView
import com.wanderer.journal.ui.components.dialogs.DialogScaffold
import com.wanderer.journal.ui.components.dialogs.PermissionExplanationDialog
import com.wanderer.journal.ui.components.screen.LazyLargeTopAppBarScaffold
import com.wanderer.journal.ui.components.settings.SettingCategoryTitle
import com.wanderer.journal.ui.components.settings.SettingClickableItem
import com.wanderer.journal.ui.components.settings.SettingSpinnerItem
import com.wanderer.journal.ui.components.settings.SettingSwitchItem
import com.wanderer.journal.ui.theme.MaterialAppTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import java.util.UUID

// 多选对话框请求
private sealed class SafRequest {
    data object Export : SafRequest()  // 数据导出
    data object Import : SafRequest()  // 数据导入
    data class SelectBackupDir(val initialUri: String) : SafRequest()   //选择自动备份的目录
}

private val snackMessageChannel = Channel<String>(Channel.BUFFERED) // Snackbar 一次性文本频道

@Composable
fun DataManageScreen(
    onNavigateBack: () -> Unit,
    vm: AutoBackupViewModel = dsAutoBackupViewModel()
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val lifeOwner = LocalLifecycleOwner.current

    // Snackbar
    val snackHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        for (message in snackMessageChannel) {
            if (message.isNotEmpty()) {
                snackHostState.showSnackbar(message)
            }
        }
    }

    // 权限申请逻辑
    var permissionRequest by remember { mutableStateOf<PermissionRequest?>(null) }

    // 打开 SAF 并选择目录的函数（备份目录选择）
    val selectBackupDir = rememberDocumentTreeLauncher { uri ->
        uri?.let {
            vm.setBackupDir(it.toString())
            scope.launch {
                snackMessageChannel.send(
                    resources.getString(
                        R.string.backup_directory_set_message,
                        getReadablePathFromSafUri(context, it)
                    )
                )
            }
        }
    }

    // 多选对话框请求
    var safRequest by remember { mutableStateOf<SafRequest?>(null) }
    val dataTypes = BackupDataType.entries
    var selectedTypes by remember { mutableStateOf(dataTypes.toSet()) }

    // 用于打开文件的 SAF 打开函数
    val tipImportStarted = stringResource(R.string.backup_tip_import_started)
    val openDocumentLauncher = rememberDocumentLauncher { uri ->
        uri?.let {
            val choice = dataTypes.map { type -> selectedTypes.contains(type) }
            val data = Data.Builder()
                .putBooleanArray(KeyStrings.BACKUP_CHOICES, choice.toBooleanArray())
                .putString(KeyStrings.BACKUP_TARGET, it.toString())
                .build()
            val uuid =
                WorkerScheduler.executeWorkOnceNow(context, RestoreWorker::class.java, data)
            observeWorker(uuid, context, scope, lifeOwner)

            scope.launch {
                snackMessageChannel.send(tipImportStarted)
            }
        }
    }

    // 用于创建文件的 SAF 打开函数
    val tipExportStarted = stringResource(R.string.backup_tip_export_started)
    val createDocumentLauncher = rememberCreateDocumentLauncherManual { uri ->
        uri?.let {
            val choice = dataTypes.map { u -> selectedTypes.contains(u) }
            val data = Data.Builder()
                .putBooleanArray(KeyStrings.BACKUP_CHOICES, choice.toBooleanArray())
                .putString(KeyStrings.BACKUP_TARGET, it.toString())
                .build()
            val uuid = WorkerScheduler.executeWorkOnceNow(context, BackupWorker::class.java, data)
            observeWorker(uuid, context, scope, lifeOwner)

            scope.launch {
                snackMessageChannel.send(tipExportStarted)
            }
        }
    }

    // 界面内容
    DataManageContent(
        onNavigateBack = onNavigateBack,
        snackHostState = snackHostState,
        openSaf = { request ->
            permissionRequest = PermissionRequest.Common(
                descriptionFun = {
                    resources.getString(R.string.backup_notification_permission_message)
                },
                onAllGranted = { safRequest = request },
                onRequested = { _, _ ->
                    safRequest = request
                },
                permissions = listOf(PermissionLists.getPostNotificationsPermission())
            )
        },
        vm = vm
    )

    // 权限申请对话框
    permissionRequest?.let {
        PermissionExplanationDialog(
            permissionRequest = it,
            onDismiss = {
                permissionRequest = null
            }
        )
    }

    // 多选对话框
    safRequest?.let {
        when (it) {
            is SafRequest.Export -> {
                DialogScaffold(
                    onDismiss = { safRequest = null },
                    onConfirm = {
                        createDocumentLauncher(
                            "application/zip",
                            generateBackupFileName()
                        )
                    },
                    title = stringResource(R.string.backup_export_title)
                ) {
                    dataTypes.forEach { type ->
                        ComposeCheckedTextView(
                            checked = selectedTypes.contains(type),
                            onCheckedChange = { checked ->
                                // 3. 不可变集合的操作非常简洁
                                selectedTypes = if (checked) {
                                    selectedTypes + type // 添加
                                } else {
                                    selectedTypes - type // 移除
                                }
                            },
                            text = stringResource(type.titleRes),
                        )
                    }
                }
            }

            is SafRequest.Import -> {
                DialogScaffold(
                    onDismiss = { safRequest = null },
                    onConfirm = { openDocumentLauncher(arrayOf("application/zip")) },
                    title = stringResource(R.string.restore_import_title)
                ) {
                    dataTypes.forEach { type ->
                        ComposeCheckedTextView(
                            checked = selectedTypes.contains(type),
                            onCheckedChange = { checked ->
                                // 3. 不可变集合的操作非常简洁
                                selectedTypes = if (checked) {
                                    selectedTypes + type // 添加
                                } else {
                                    selectedTypes - type // 移除
                                }
                            },
                            text = stringResource(type.titleRes)
                        )
                    }
                }
            }

            is SafRequest.SelectBackupDir -> {
                selectBackupDir(it.initialUri)
                safRequest = null
            }
        }
    }
}

@Composable
private fun DataManageContent(
    onNavigateBack: () -> Unit,
    snackHostState: SnackbarHostState,
    openSaf: (safRequest: SafRequest) -> Unit,
    vm: AutoBackupViewModel = dsAutoBackupViewModel()
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()

    // 设置项
    val backupSettings by vm.autoBackup.collectAsStateWithLifecycle()

    val backupFrequencies = BackupFrequency.entries

    LazyLargeTopAppBarScaffold(
        onNavigateBack = onNavigateBack,
        title = stringResource(R.string.backup_data_manage_title),
        useDefaultTopPadding = false,
        snackHostState = { SnackbarHost(snackHostState) }
    ) {
        // 手动导入和导出标题
        item {
            SettingCategoryTitle(stringResource(R.string.backup_and_restore))
        }

        // 导出数据
        item {
            SettingClickableItem(
                title = stringResource(R.string.backup_export_title),
                subtitle = stringResource(R.string.backup_export_subtitle),
                icon = ImageVector.vectorResource(R.drawable.outline_file_export_24),
                onClick = {
                    openSaf(SafRequest.Export)
                },
                normalRadius = Radius.TopArray
            )
        }

        // 导入数据
        item {
            Spacer(modifier = Modifier.height(Interval.AdjacentPadding))
            SettingClickableItem(
                title = stringResource(R.string.restore_import_title),
                subtitle = stringResource(R.string.restore_import_subtitle),
                icon = ImageVector.vectorResource(R.drawable.outline_download_24),
                onClick = {
                    openSaf(SafRequest.Import)
                },
                normalRadius = Radius.BottomArray
            )
        }

        // 自动备份标题
        item {
            SettingCategoryTitle(stringResource(R.string.backup_auto_title))
        }

        // 总开关
        item {
            SettingSwitchItem(
                title = stringResource(R.string.common_label_total_switch),
                subtitle = stringResource(R.string.backup_auto_switch_subtitle),
                icon = ImageVector.vectorResource(R.drawable.outline_settings_backup_restore_24),
                onCheckedChange = { checked ->
                    if (!checked || backupSettings.backupDirectory.isNotEmpty()) {
                        vm.setSwitchOpen(checked)
                        if (checked) {
                            val frequency = backupSettings.backupFrequency
                            WorkerScheduler.schedulePeriodicTask(
                                context,
                                backupFrequencies[frequency].intervalMillis,
                                TagStrings.BACKUP_WORKER,
                                BackupWorker::class.java
                            )
                        } else {
                            WorkerScheduler.cancelUniqueWork(context, TagStrings.BACKUP_WORKER)
                        }
                    } else {
                        scope.launch { snackMessageChannel.send(resources.getString(R.string.backup_directory_required_message)) }
                    }
                },
                normalRadius = Radius.TopArray,
                checked = backupSettings.switchStat,
            )
        }

        // 备份频率
        item {
            Spacer(modifier = Modifier.height(Interval.AdjacentPadding))
            SettingSpinnerItem(
                title = stringResource(id = R.string.backup_frequency_title),
                subtitle = stringResource(R.string.backup_frequency_subtitle),
                icon = ImageVector.vectorResource(R.drawable.outline_timer_24),
                normalRadius = Radius.MiddleArray,
                options = backupFrequencies,
                selected = backupFrequencies[backupSettings.backupFrequency],
                optionText = { stringResource(it.titleRes) },
                optionIcon = { frequency ->
                    when (frequency) {
                        BackupFrequency.MIN_15 -> ImageVector.vectorResource(R.drawable.outline_timer_24)
                        BackupFrequency.DAY -> ImageVector.vectorResource(R.drawable.outline_today_24)
                        BackupFrequency.WEEK -> Icons.Outlined.DateRange
                        BackupFrequency.MONTH -> ImageVector.vectorResource(R.drawable.outline_calendar_month_24)
                    }
                },
                onSelect = { vm.setBackupFrequency(it.ordinal) },
            )
        }

        // 备份目录
        item {
            Spacer(modifier = Modifier.height(Interval.AdjacentPadding))
            SettingClickableItem(
                title = stringResource(R.string.backup_directory_title),
                subtitle = if (backupSettings.backupDirectory.isEmpty())
                    stringResource(R.string.backup_directory_subtitle)
                else getReadablePathFromSafUri(
                    context,
                    backupSettings.backupDirectory.toUri()
                ),
                icon = ImageVector.vectorResource(R.drawable.outline_folder_data_24),
                onClick = {
                    openSaf(SafRequest.SelectBackupDir(backupSettings.backupDirectory))
                },
                normalRadius = Radius.BottomArray
            )
        }
    }
}

/**
 * 观察 Worker 的工作状态
 */
private fun observeWorker(
    uuid: UUID,
    context: Context,
    scope: CoroutineScope,
    owner: LifecycleOwner
) {
    WorkManager.getInstance(context)
        .getWorkInfoByIdLiveData(uuid)
        .observe(owner) { workInfo ->
            if (workInfo == null) return@observe

            //判断 Worker 是否运行结束
            if (!workInfo.state.isFinished) return@observe

            // 显示 SnackBar
            val snackMessage = when (workInfo.state) {
                WorkInfo.State.SUCCEEDED -> context.getString(R.string.backup_tip_worker_succeed)
                else -> context.getString(R.string.backup_tip_worker_failed)
            }
            scope.launch { snackMessageChannel.send(snackMessage) }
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
private fun DataManageScreenPreview() {
    MaterialAppTheme {
        DataManageScreen(
            {}
        )
    }
}
