package com.wanderer.journal.ui.pages.main.settings

import android.content.res.Configuration
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mikepenz.markdown.m3.Markdown
import com.wanderer.journal.R
import com.wanderer.journal.WandererJournal
import com.wanderer.journal.auxiliary.classes.CHANGELOG
import com.wanderer.journal.auxiliary.classes.Interval
import com.wanderer.journal.auxiliary.classes.Radius
import com.wanderer.journal.auxiliary.enums.settings.AuthOpportunity
import com.wanderer.journal.auxiliary.enums.settings.FirstScreen
import com.wanderer.journal.auxiliary.enums.settings.ThemeMode
import com.wanderer.journal.data.save.store.viewmodels.AppSettingsViewModel
import com.wanderer.journal.data.save.store.viewmodels.SecurityViewModel
import com.wanderer.journal.data.save.store.viewmodels.UpdateViewModel
import com.wanderer.journal.data.save.store.viewmodels.dsAppSettingsViewModel
import com.wanderer.journal.data.save.store.viewmodels.dsSecurityViewModel
import com.wanderer.journal.data.save.store.viewmodels.dsUpdateViewModel
import com.wanderer.journal.helpers.BiometricHelper
import com.wanderer.journal.helpers.DownloadResult
import com.wanderer.journal.helpers.UpdateCheckResult
import com.wanderer.journal.helpers.appearance.ThemeHelper
import com.wanderer.journal.helpers.checkUpdate
import com.wanderer.journal.helpers.downloadLatestFile
import com.wanderer.journal.helpers.installLatestApk
import com.wanderer.journal.ui.components.LazyLargeTopAppBarScaffold
import com.wanderer.journal.ui.components.dialogs.MessageDialog
import com.wanderer.journal.ui.theme.MaterialAppTheme
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    onSkipToPermission: () -> Unit,
    onSkipToAbout: () -> Unit,
    onSkipToShare: () -> Unit,
    onSkipToDiaryAlarm: () -> Unit,
    onSkipToDataManage: () -> Unit,
    onSkipToMediaList: () -> Unit,
    appVm: AppSettingsViewModel = dsAppSettingsViewModel(),
    updateVm: UpdateViewModel = dsUpdateViewModel(),
    securityVm: SecurityViewModel = dsSecurityViewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // SnackBar显示
    var snackMessage by remember { mutableStateOf<String?>(null) }
    val snackHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackMessage) {
        snackMessage?.let {
            snackHostState.showSnackbar(it)
            snackMessage = null
        }
    }

    // 更新检测相关状态
    var updateCheckResult by remember { mutableStateOf<UpdateCheckResult?>(null) }  // 更新检测结果
    var downloadResult by remember { mutableStateOf<DownloadResult?>(null) }        // 安装包下载结果

    // 对话框显示状态
    var changeLogDialogShown by remember { mutableStateOf(false) }

    // 设置项内容
    SettingsContent(
        onSkipToPermission = onSkipToPermission,
        onSkipToShare = onSkipToShare,
        onSkipToAbout = onSkipToAbout,
        onSkipToMediaList = onSkipToMediaList,
        onSkipToDiaryAlarm = onSkipToDiaryAlarm,
        onSkipToDataManage = onSkipToDataManage,
        checkUpdate = { scope.launch { updateCheckResult = checkUpdate(context, true) } },
        showChangeLog = { changeLogDialogShown = true },
        snackHostState = snackHostState,
        appVm = appVm,
        updateVm = updateVm,
        securityVm = securityVm
    )

    // 更新日志对话框
    if (changeLogDialogShown) {
        ChangeLogDialog(
            onDismiss = { changeLogDialogShown = false }
        )
    }

    // 更新日志
    updateCheckResult?.let {
        when (it) {
            is UpdateCheckResult.DetectedNew -> {
                MessageDialog(
                    onDismiss = { updateCheckResult = null },
                    confirmTitle = stringResource(R.string.update),
                    onConfirm = {
                        downloadLatestFile(
                            context = context,
                            versionName = it.info.splitVersionName,
                            callback = { result -> downloadResult = result }
                        )
                    },
                    cancelTitle = stringResource(R.string.skip_this_version),
                    onCancel = {
                        updateVm.setSkipVersionCode(it.info.splitVersionCode)
                    },
                    title = stringResource(R.string.find_new_version),
                    message = it.changeLog,
                    useMarkdown = true
                )
            }

            is UpdateCheckResult.NotDetected -> {
                snackMessage = it.message
                updateCheckResult = null
            }
        }
    }

    // 下载完成对话框
    downloadResult?.let {
        when (it) {
            is DownloadResult.Success -> {
                MessageDialog(
                    onDismiss = { downloadResult = null },
                    confirmTitle = stringResource(R.string.install_now),
                    onConfirm = {
                        installLatestApk(context, it.contentUri)
                        updateVm.setApkUri(it.fileUri.toString())
                    },
                    title = stringResource(R.string.install_new_version),
                    message = stringResource(R.string.new_version_downloaded_message),
                )
            }

            is DownloadResult.Failure -> {
                snackMessage = it.message
                downloadResult = null
            }
        }
    }
}

@Composable
private fun SettingsContent(
    onSkipToPermission: () -> Unit,
    onSkipToAbout: () -> Unit,
    onSkipToShare: () -> Unit,
    onSkipToDiaryAlarm: () -> Unit,
    onSkipToDataManage: () -> Unit,
    onSkipToMediaList: () -> Unit,
    showChangeLog: () -> Unit,
    checkUpdate: () -> Unit,
    snackHostState: SnackbarHostState,
    appVm: AppSettingsViewModel,
    updateVm: UpdateViewModel,
    securityVm: SecurityViewModel,
) {
    val context = LocalContext.current
    val activity = context as? androidx.fragment.app.FragmentActivity

    // 下拉框当前选中的文字描述
    val themeModes = ThemeMode.entries
    val firstScreens = FirstScreen.entries
    val opportunities = AuthOpportunity.entries

    // 各项设置状态
    val appSettings by appVm.appSettings.collectAsStateWithLifecycle()
    val updateSettings by updateVm.update.collectAsStateWithLifecycle()
    val securitySettings by securityVm.securitySettings.collectAsStateWithLifecycle()

    // 下拉菜单展开状态
    var firstScreenExpanded by remember { mutableStateOf(false) }
    var authOpportunityExpanded by remember { mutableStateOf(false) }
    var themeModeExpanded by remember { mutableStateOf(false) }

    LazyLargeTopAppBarScaffold(
        title = stringResource(R.string.settings),
        useDefaultTopPadding = false,
        snackHostState = { SnackbarHost(snackHostState) }
    ) {
        // ==================== 1. App 设置 ====================
        item { SettingCategoryTitle(stringResource(id = R.string.app_settings)) }

        // 主题模式
        item {
            SettingSpinnerItem(
                title = stringResource(id = R.string.theme_mode),
                subtitle = "切换深浅色模式",
                icon = painterResource(id = R.drawable.outline_dark_mode_24),
                normalRadius = Radius.TopArray,
                currentValueText = themeModes[appSettings.themeMode].title,
                onExpandedChange = { themeModeExpanded = it },
                expanded = themeModeExpanded,
            ) {
                themeModes.forEach { themeMode ->
                    SelectableDropdownMenuItem(
                        selected = appSettings.themeMode == themeMode.ordinal,
                        text = { Text(themeMode.title) },
                        onClick = {
                            themeModeExpanded = false
                            appVm.setThemeMode(themeMode.ordinal)
                            ThemeHelper.switchNightModeWithAnimation(themeMode.ordinal)
                        },
                        shapes = MenuDefaults.itemShape(
                            themeMode.ordinal,
                            themeModes.size
                        )
                    )
                }
            }
        }

        // 动态配色 (仅 Android 12L+ 支持)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S_V2) {
            item {
                Spacer(modifier = Modifier.height(Interval.AdjacentPadding))
                SettingSwitchItem(
                    title = stringResource(id = R.string.dynamic_color),
                    subtitle = "将壁纸颜色作为APP主题色",
                    icon = painterResource(id = R.drawable.outline_colorize_24),
                    normalRadius = Radius.MiddleArray,
                    checked = appSettings.dynamicColor,
                    onCheckedChange = { checked ->
                        appVm.setDynamicColor(checked)
                        activity?.let {
                            ThemeHelper.switchDynamicColorWithAnimation(
                                it,
                                checked
                            )
                        }
                    }
                )
            }
        }

        // 启动界面 (Spinner)
        item {
            Spacer(modifier = Modifier.height(Interval.AdjacentPadding))
            SettingSpinnerItem(
                title = stringResource(id = R.string.select_first_screen),
                subtitle = "选择启动的第一屏",
                normalRadius = Radius.MiddleArray,
                currentValueText = firstScreens[appSettings.firstScreen].title,
                icon = painterResource(id = R.drawable.outline_mobile_24),
                expanded = firstScreenExpanded,
                onExpandedChange = { firstScreenExpanded = it }
            ) {
                firstScreens.forEach { screen ->
                    SelectableDropdownMenuItem(
                        selected = appSettings.firstScreen == screen.ordinal,
                        text = { Text(screen.title) },
                        onClick = {
                            firstScreenExpanded = false
                            appVm.setFirstScreen(screen.ordinal)
                        },
                        shapes = MenuDefaults.itemShape(
                            screen.ordinal,
                            firstScreens.size
                        )
                    )
                }
            }
        }

        // 自动检测更新
        item {
            Spacer(modifier = Modifier.height(Interval.AdjacentPadding))
            SettingSwitchItem(
                title = stringResource(id = R.string.auto_update_check),
                subtitle = "应用启动后自动检查更新",
                icon = painterResource(id = R.drawable.outline_deployed_code_update_24),
                checked = updateSettings.autoUpdateCheck,
                normalRadius = Radius.BottomArray,
                onCheckedChange = { checked ->
                    updateVm.setAutoCheckUpdateOpen(checked)
                }
            )
        }

        // ==================== 2. 通用设置 ====================
        item { SettingCategoryTitle(stringResource(id = R.string.common_settings)) }

        item {
            SettingClickableItem(
                title = stringResource(id = R.string.permissions_settings),
                subtitle = "跳转至权限管理界面",
                icon = painterResource(id = R.drawable.outline_admin_panel_settings_24),
                normalRadius = Radius.TopArray,
                onClick = onSkipToPermission
            )
        }
        item {
            Spacer(modifier = Modifier.height(Interval.AdjacentPadding))
            SettingClickableItem(
                title = stringResource(id = R.string.data_manage),
                subtitle = "跳转至数据管理界面",
                normalRadius = Radius.MiddleArray,
                icon = painterResource(id = R.drawable.outline_database_24),
                onClick = onSkipToDataManage
            )
        }
        item {
            Spacer(modifier = Modifier.height(Interval.AdjacentPadding))
            SettingClickableItem(
                title = stringResource(id = R.string.diary_alarm),
                subtitle = "跳转至日记提醒设置界面",
                normalRadius = Radius.MiddleArray,
                icon = painterResource(id = R.drawable.outline_alarm_24),
                onClick = onSkipToDiaryAlarm
            )
        }
        item {
            Spacer(modifier = Modifier.height(Interval.AdjacentPadding))
            SettingClickableItem(
                title = stringResource(id = R.string.share_settings),
                subtitle = "跳转至分享设置界面",
                icon = painterResource(id = R.drawable.outline_share_24),
                normalRadius = Radius.BottomArray,
                onClick = onSkipToShare
            )
        }

        // ==================== 3. 媒体设置 ====================
        item { SettingCategoryTitle(stringResource(id = R.string.media_settings)) }

        item {
            SettingSwitchItem(
                title = stringResource(id = R.string.hdr_display_effect),
                subtitle = "全屏查看图片时支持HDR显示",
                icon = painterResource(id = R.drawable.outline_hdr_on_24),
                checked = appSettings.showHdr,
                normalRadius = Radius.TopArray,
                onCheckedChange = { checked ->
                    appVm.setHdrDisplay(checked)
                }
            )
        }
        item {
            Spacer(modifier = Modifier.height(Interval.AdjacentPadding))
            SettingClickableItem(
                title = stringResource(id = R.string.media_list),
                subtitle = "点击进入媒体文件列表",
                icon = painterResource(id = R.drawable.outline_perm_media_24),
                normalRadius = Radius.BottomArray,
                onClick = onSkipToMediaList
            )
        }

        // ==================== 4. 隐私设置 ====================
        item { SettingCategoryTitle(stringResource(id = R.string.privacy_settings)) }

        // 身份验证开关（带生物识别逻辑）
        item {
            SettingSwitchItem(
                title = stringResource(id = R.string.authentication),
                subtitle = "进入APP时需要进行身份验证",
                icon = painterResource(id = R.drawable.outline_security_24),
                checked = securitySettings.authSwitch,
                normalRadius = Radius.TopArray,
                onCheckedChange = { targetChecked ->
                    val title = if (targetChecked) "启用身份验证" else "关闭身份验证"
                    activity?.let {
                        BiometricHelper.showBiometricPrompt(
                            title,
                            "请验证您的身份",
                            it,
                            object : BiometricHelper.AuthCallback {
                                override fun onSuccess() {
                                    securityVm.setAuthSwitchOpen(targetChecked)
                                    android.widget.Toast.makeText(
                                        context,
                                        if (targetChecked) "已启用身份验证" else "已关闭身份验证",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                }

                                override fun onError(errCode: Int, errStr: CharSequence) {
                                    android.widget.Toast.makeText(
                                        context,
                                        errStr,
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                    if (errCode == BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE || errCode == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED) {
                                        securityVm.setAuthSwitchOpen(false)
                                    } else {
                                        securityVm.setAuthSwitchOpen(!targetChecked)
                                    }
                                }

                                override fun onFailed() {}
                            }
                        )
                    }
                }
            )
        }

        // 身份验证时机
        item {
            Spacer(modifier = Modifier.height(Interval.AdjacentPadding))
            SettingSpinnerItem(
                title = stringResource(id = R.string.authentication_opportunity),
                subtitle = "进行身份验证的时机",
                currentValueText = opportunities[securitySettings.authOpportunity].title,
                normalRadius = Radius.MiddleArray,
                icon = painterResource(id = R.drawable.outline_safety_check_24),
                expanded = authOpportunityExpanded,
                onExpandedChange = { authOpportunityExpanded = it }
            ) {
                opportunities.forEach { opportunity ->
                    SelectableDropdownMenuItem(
                        text = { Text(opportunity.title) },
                        onClick = {
                            authOpportunityExpanded = false
                            securityVm.setAuthOpportunity(opportunity.ordinal)
                        },
                        selected = securitySettings.authOpportunity == opportunity.ordinal,
                        shapes = MenuDefaults.itemShape(
                            opportunity.ordinal,
                            opportunities.size
                        )
                    )
                }
            }
        }

        // 最近任务隐藏
        item {
            Spacer(modifier = Modifier.height(Interval.AdjacentPadding))
            SettingSwitchItem(
                title = stringResource(id = R.string.hide_recent_task),
                subtitle = "在最近任务列表中隐藏",
                icon = painterResource(id = R.drawable.outline_visibility_off_24),
                checked = securitySettings.excludeRecentTask,
                normalRadius = Radius.BottomArray,
                onCheckedChange = { checked ->
                    securityVm.setExcludeSwitchOpen(checked)
                    WandererJournal.hideTaskFromRecents(context, checked)
                }
            )
        }

        // ==================== 5. 关于软件 ====================
        item { SettingCategoryTitle(stringResource(id = R.string.about_software)) }

        // 关于软件界面跳转
        item {
            SettingClickableItem(
                title = stringResource(id = R.string.about_software),
                icon = painterResource(id = R.drawable.outline_info_24),
                normalRadius = Radius.TopArray,
                onClick = onSkipToAbout
            )
        }

        // 更新日志查看
        item {
            Spacer(modifier = Modifier.height(Interval.AdjacentPadding))
            SettingClickableItem(
                title = stringResource(id = R.string.changelog),
                normalRadius = Radius.MiddleArray,
                icon = painterResource(id = R.drawable.outline_lab_profile_24),
                onClick = showChangeLog
            )
        }

        // 手动检测更新
        item {
            Spacer(modifier = Modifier.height(Interval.AdjacentPadding))
            SettingClickableItem(
                title = stringResource(id = R.string.update_check),
                icon = painterResource(id = R.drawable.outline_update_24),
                normalRadius = Radius.BottomArray,
                onClick = checkUpdate
            )
        }
    }
}

/**
 * 更新日志对话框
 */
@Composable
private fun ChangeLogDialog(
    onDismiss: () -> Unit
) {
    val scrollState = rememberScrollState()

    AlertDialog(
        modifier = Modifier.padding(top = 40.dp, bottom = 40.dp),
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.changelog)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(scrollState)
            ) {
                Markdown(CHANGELOG)
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("关闭")
            }
        }
    )
}

@Preview(
    name = "Light Mode",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_NO,
    showSystemUi = true
)
@Preview(
    name = "Dark Mode",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
fun Preview() {
    MaterialAppTheme {
        SettingsScreen(
            {},
            {},
            {},
            {},
            {},
            {}
        )
    }
}