package com.wanderer.journal.ui.pages.main.settings

import android.content.res.Configuration
import androidx.activity.compose.LocalActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Share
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
import androidx.core.os.LocaleListCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wanderer.journal.R
import com.wanderer.journal.WandererJournal
import com.wanderer.journal.auxiliary.classes.CHANGELOG
import com.wanderer.journal.auxiliary.classes.Interval
import com.wanderer.journal.auxiliary.classes.Radius
import com.wanderer.journal.auxiliary.enums.settings.AppLanguage
import com.wanderer.journal.auxiliary.enums.settings.AuthOpportunity
import com.wanderer.journal.auxiliary.enums.settings.FirstScreen
import com.wanderer.journal.auxiliary.enums.settings.ThemeMode
import com.wanderer.journal.data.save.store.AppSettingSerializer
import com.wanderer.journal.data.save.store.viewmodels.AppSettingsViewModel
import com.wanderer.journal.data.save.store.viewmodels.SecurityViewModel
import com.wanderer.journal.data.save.store.viewmodels.UpdateViewModel
import com.wanderer.journal.data.save.store.viewmodels.dsAppSettingsViewModel
import com.wanderer.journal.data.save.store.viewmodels.dsSecurityViewModel
import com.wanderer.journal.data.save.store.viewmodels.dsUpdateViewModel
import com.wanderer.journal.helpers.AboutHelper
import com.wanderer.journal.helpers.BiometricHelper
import com.wanderer.journal.helpers.DownloadResult
import com.wanderer.journal.helpers.UpdateCheckResult
import com.wanderer.journal.helpers.checkUpdate
import com.wanderer.journal.helpers.downloadLatestFile
import com.wanderer.journal.helpers.installLatestApk
import com.wanderer.journal.ui.components.screen.LazyLargeTopAppBarScaffold
import com.wanderer.journal.ui.components.screen.LocalBottomBarExtraPadding
import com.wanderer.journal.ui.components.dialogs.MessageDialog
import com.wanderer.journal.ui.components.settings.SettingCategoryTitle
import com.wanderer.journal.ui.components.settings.SettingClickableItem
import com.wanderer.journal.ui.components.settings.SettingSpinnerItem
import com.wanderer.journal.ui.components.settings.SettingSwitchItem
import com.wanderer.journal.ui.theme.MaterialAppTheme
import com.wanderer.journal.ui.theme.supportsDynamicColor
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
    var showChangelog by remember { mutableStateOf(false) }

    // 设置项内容
    SettingsContent(
        onSkipToPermission = onSkipToPermission,
        onSkipToShare = onSkipToShare,
        onSkipToAbout = onSkipToAbout,
        onSkipToMediaList = onSkipToMediaList,
        onSkipToDiaryAlarm = onSkipToDiaryAlarm,
        onSkipToDataManage = onSkipToDataManage,
        checkUpdate = { scope.launch { updateCheckResult = checkUpdate(context, true) } },
        showChangelog = { showChangelog = true },
        snackHostState = snackHostState,
        showSnack = { snackMessage = it },
        appVm = appVm,
        updateVm = updateVm,
        securityVm = securityVm
    )

    // 更新日志对话框
    if (showChangelog) {
        MessageDialog(
            onDismiss = { showChangelog = false },
            onConfirm = null,
            cancelTitle = stringResource(R.string.common_action_close),
            title = stringResource(R.string.about_changelog),
            message = CHANGELOG.replace("# ", "#### "),
            markdown = true,
        )
    }

    // 更新日志
    updateCheckResult?.let {
        when (it) {
            is UpdateCheckResult.DetectedNew -> {
                MessageDialog(
                    onDismiss = { updateCheckResult = null },
                    confirmTitle = stringResource(R.string.update_action),
                    onConfirm = {
                        downloadLatestFile(
                            context = context,
                            versionName = it.info.versionName,
                            callback = { result -> downloadResult = result }
                        )
                    },
                    cancelTitle = stringResource(R.string.update_skip_version),
                    onCancel = {
                        updateVm.setSkipVersionCode(it.info.versionCode)
                    },
                    title = stringResource(R.string.update_new_version_title),
                    message = it.changelog.replace("# ", "#### "),
                    markdown = true,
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
                    confirmTitle = stringResource(R.string.update_install_now),
                    onConfirm = {
                        installLatestApk(context, it.contentUri)
                        updateVm.setApkUri(it.fileUri.toString())
                    },
                    title = stringResource(R.string.update_install_new_version),
                    message = stringResource(R.string.update_downloaded_message),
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
    showChangelog: () -> Unit,
    checkUpdate: () -> Unit,
    snackHostState: SnackbarHostState,
    showSnack: (String) -> Unit,
    appVm: AppSettingsViewModel,
    updateVm: UpdateViewModel,
    securityVm: SecurityViewModel,
) {
    val context = LocalContext.current
    val resource = LocalResources.current
    val activity = LocalActivity.current as? FragmentActivity

    // 各项设置状态
    val appSettings = appVm.appSettings.collectAsStateWithLifecycle().value
        ?: AppSettingSerializer.defaultValue
    val selectedTheme = ThemeMode.fromOrdinal(appSettings.themeMode)
    val updateSettings by updateVm.update.collectAsStateWithLifecycle()
    val securitySettings by securityVm.securitySettings.collectAsStateWithLifecycle()

    // 列表底部需要为悬浮在主界面底栏后方的区域额外预留高度
    val extraBottom = LocalBottomBarExtraPadding.current

    LazyLargeTopAppBarScaffold(
        title = stringResource(R.string.common_nav_settings),
        useDefaultTopPadding = false,
        snackHostState = {
            SnackbarHost(
                snackHostState,
                modifier = Modifier.padding(bottom = extraBottom)
            )
        },
        bottomContentPadding = extraBottom + Interval.ListEdgeContentPadding
    ) {
        // ==================== 1. App 设置 ====================
        item { SettingCategoryTitle(stringResource(id = R.string.settings_app_title)) }

        item { LanguageSetting() }

        // 主题模式
        item {
            Spacer(modifier = Modifier.height(Interval.AdjacentPadding))
            SettingSpinnerItem(
                title = stringResource(id = R.string.settings_theme_mode_title),
                subtitle = stringResource(R.string.settings_theme_mode_subtitle),
                icon = themeModeIcon(selectedTheme.isDark(isSystemInDarkTheme())),
                normalRadius = Radius.MiddleArray,
                options = ThemeMode.entries,
                selected = selectedTheme,
                optionText = { stringResource(it.titleRes) },
                optionIcon = { mode ->
                    when (mode) {
                        ThemeMode.LIGHT_MODE -> themeModeIcon(dark = false)
                        ThemeMode.DARK_MODE -> themeModeIcon(dark = true)
                        ThemeMode.FOLLOW_SYSTEM -> ImageVector.vectorResource(
                            R.drawable.outline_settings_brightness_24
                        )
                    }
                },
                onSelect = { appVm.setThemeMode(it) },
            )
        }

        // 动态配色从 Android 12 开始可用
        if (supportsDynamicColor) {
            item {
                Spacer(modifier = Modifier.height(Interval.AdjacentPadding))
                SettingSwitchItem(
                    title = stringResource(id = R.string.settings_dynamic_color_title),
                    subtitle = stringResource(R.string.settings_dynamic_color_subtitle),
                    icon = ImageVector.vectorResource(R.drawable.outline_colorize_24),
                    normalRadius = Radius.MiddleArray,
                    checked = appSettings.dynamicColor,
                    onCheckedChange = { appVm.setDynamicColor(it) }
                )
            }

            item {
                Spacer(modifier = Modifier.height(Interval.AdjacentPadding))
                SettingSwitchItem(
                    title = stringResource(R.string.settings_adaptive_icon_title),
                    subtitle = stringResource(R.string.settings_adaptive_icon_subtitle),
                    icon = ImageVector.vectorResource(R.drawable.outline_app_icon_24),
                    normalRadius = Radius.MiddleArray,
                    checked = appSettings.adaptiveIcon,
                    onCheckedChange = { appVm.setAdaptiveIcon(it) }
                )
            }
        }

        // 启动界面 (Spinner)
        item {
            Spacer(modifier = Modifier.height(Interval.AdjacentPadding))
            SettingSpinnerItem(
                title = stringResource(id = R.string.settings_select_first_screen_title),
                subtitle = stringResource(R.string.settings_select_first_screen_subtitle),
                normalRadius = Radius.MiddleArray,
                icon = ImageVector.vectorResource(R.drawable.outline_mobile_24),
                options = FirstScreen.entries,
                selected = FirstScreen.entries[appSettings.firstScreen],
                optionText = { stringResource(it.titleRes) },
                optionIcon = { screen ->
                    when (screen) {
                        FirstScreen.DIARY -> ImageVector.vectorResource(R.drawable.baseline_menu_book_24)
                        FirstScreen.HOME -> Icons.Filled.Home
                    }
                },
                onSelect = { appVm.setFirstScreen(it.ordinal) },
            )
        }

        // 自动检测更新
        item {
            Spacer(modifier = Modifier.height(Interval.AdjacentPadding))
            SettingSwitchItem(
                title = stringResource(id = R.string.update_auto_check_title),
                subtitle = stringResource(R.string.update_auto_check_subtitle),
                icon = ImageVector.vectorResource(R.drawable.outline_deployed_code_update_24),
                checked = updateSettings.autoUpdateCheck,
                normalRadius = Radius.BottomArray,
                onCheckedChange = { checked ->
                    updateVm.setAutoCheckUpdateOpen(checked)
                }
            )
        }

        // ==================== 2. 通用设置 ====================
        item { SettingCategoryTitle(stringResource(id = R.string.settings_common_title)) }

        item {
            SettingClickableItem(
                title = stringResource(id = R.string.permission_settings_title),
                subtitle = stringResource(R.string.permission_settings_subtitle),
                icon = ImageVector.vectorResource(R.drawable.outline_admin_panel_settings_24),
                normalRadius = Radius.TopArray,
                onClick = onSkipToPermission
            )
        }
        item {
            Spacer(modifier = Modifier.height(Interval.AdjacentPadding))
            SettingClickableItem(
                title = stringResource(id = R.string.backup_data_manage_title),
                subtitle = stringResource(R.string.backup_data_manage_subtitle),
                normalRadius = Radius.MiddleArray,
                icon = ImageVector.vectorResource(R.drawable.outline_database_24),
                onClick = onSkipToDataManage
            )
        }
        item {
            Spacer(modifier = Modifier.height(Interval.AdjacentPadding))
            SettingClickableItem(
                title = stringResource(id = R.string.diary_alarm_title),
                subtitle = stringResource(R.string.diary_alarm_subtitle),
                normalRadius = Radius.MiddleArray,
                icon = ImageVector.vectorResource(R.drawable.outline_alarm_24),
                onClick = onSkipToDiaryAlarm
            )
        }
        item {
            Spacer(modifier = Modifier.height(Interval.AdjacentPadding))
            SettingClickableItem(
                title = stringResource(id = R.string.share_settings),
                subtitle = stringResource(R.string.share_settings_subtitle),
                icon = Icons.Outlined.Share,
                normalRadius = Radius.BottomArray,
                onClick = onSkipToShare
            )
        }

        // ==================== 3. 媒体设置 ====================
        item { SettingCategoryTitle(stringResource(id = R.string.media_settings)) }

        item {
            SettingSwitchItem(
                title = stringResource(id = R.string.media_hdr_display_effect),
                subtitle = stringResource(R.string.media_hdr_display_effect_subtitle),
                icon = ImageVector.vectorResource(R.drawable.outline_hdr_on_24),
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
                subtitle = stringResource(R.string.media_list_subtitle),
                icon = ImageVector.vectorResource(R.drawable.outline_perm_media_24),
                normalRadius = Radius.BottomArray,
                onClick = onSkipToMediaList
            )
        }

        // ==================== 4. 隐私设置 ====================
        item { SettingCategoryTitle(stringResource(id = R.string.settings_privacy_title)) }

        // 身份验证开关（带生物识别逻辑）
        item {
            SettingSwitchItem(
                title = stringResource(id = R.string.settings_authentication_title),
                subtitle = stringResource(R.string.settings_authentication_subtitle),
                icon = ImageVector.vectorResource(R.drawable.outline_security_24),
                checked = securitySettings.authSwitch,
                normalRadius = Radius.TopArray,
                onCheckedChange = { targetChecked ->
                    val title = if (targetChecked) {
                        resource.getString(R.string.auth_enable_title)
                    } else {
                        resource.getString(R.string.auth_disable_title)
                    }
                    if (activity == null) {
                        showSnack(resource.getString(R.string.auth_activity_unavailable))
                    } else {
                        BiometricHelper.showBiometricPrompt(
                            title = title,
                            activity = activity,
                            callback = object : BiometricPrompt.AuthenticationCallback() {
                                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                                    securityVm.setAuthSwitchOpen(targetChecked)
                                    showSnack(
                                        resource.getString(
                                            if (targetChecked) R.string.auth_enabled
                                            else R.string.auth_disabled
                                        )
                                    )
                                }

                                override fun onAuthenticationError(
                                    errorCode: Int,
                                    errString: CharSequence
                                ) {
                                    showSnack(errString.toString())
                                    if (errorCode == BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE || errorCode == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED) {
                                        securityVm.setAuthSwitchOpen(false)
                                    }
                                }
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
                title = stringResource(id = R.string.settings_authentication_opportunity_title),
                subtitle = stringResource(R.string.settings_authentication_opportunity_subtitle),
                normalRadius = Radius.MiddleArray,
                icon = ImageVector.vectorResource(R.drawable.outline_safety_check_24),
                options = AuthOpportunity.entries,
                selected = AuthOpportunity.entries[securitySettings.authOpportunity],
                optionText = { stringResource(it.titleRes) },
                optionIcon = { opportunity ->
                    when (opportunity) {
                        AuthOpportunity.EVERY_TIME -> Icons.Outlined.Lock
                        AuthOpportunity.SECOND_10 -> ImageVector.vectorResource(R.drawable.outline_hourglass_top_24)
                        AuthOpportunity.SECOND_30 -> ImageVector.vectorResource(R.drawable.outline_hourglass_24)
                        AuthOpportunity.SECOND_60 -> ImageVector.vectorResource(R.drawable.outline_hourglass_bottom_24)
                    }
                },
                onSelect = { securityVm.setAuthOpportunity(it.ordinal) },
            )
        }

        // 最近任务隐藏
        item {
            Spacer(modifier = Modifier.height(Interval.AdjacentPadding))
            SettingSwitchItem(
                title = stringResource(id = R.string.settings_hide_recent_task_title),
                subtitle = stringResource(R.string.settings_hide_recent_task_subtitle),
                icon = ImageVector.vectorResource(R.drawable.outline_visibility_off_24),
                checked = securitySettings.excludeRecentTask,
                normalRadius = Radius.BottomArray,
                onCheckedChange = { checked ->
                    securityVm.setExcludeSwitchOpen(checked)
                    WandererJournal.hideTaskFromRecents(context, checked)
                }
            )
        }

        // ==================== 5. 关于软件 ====================
        item { SettingCategoryTitle(stringResource(id = R.string.about_title)) }

        // 关于软件界面跳转
        item {
            SettingClickableItem(
                title = stringResource(id = R.string.about_title),
                icon = Icons.Outlined.Info,
                normalRadius = Radius.TopArray,
                onClick = onSkipToAbout
            )
        }

        // 更新日志查看
        item {
            Spacer(modifier = Modifier.height(Interval.AdjacentPadding))
            SettingClickableItem(
                title = stringResource(id = R.string.about_changelog),
                normalRadius = Radius.MiddleArray,
                icon = ImageVector.vectorResource(R.drawable.outline_lab_profile_24),
                onClick = showChangelog
            )
        }

        // 手动检测更新
        item {
            val currentVersionCode = AboutHelper.getVersionCode(context)
            Spacer(modifier = Modifier.height(Interval.AdjacentPadding))
            SettingClickableItem(
                title = stringResource(id = R.string.update_check_title),
                subtitle = if (currentVersionCode >= updateSettings.detectedVersionCode) {
                    null
                } else {
                    stringResource(R.string.update_new_version_label, updateSettings.detectedVersionName)
                },
                icon = ImageVector.vectorResource(R.drawable.outline_update_24),
                normalRadius = Radius.BottomArray,
                onClick = checkUpdate
            )
        }
    }
}

@Composable
private fun LanguageSetting() {
    fun currentLanguage() = AppLanguage.fromLocale(AppCompatDelegate.getApplicationLocales()[0])

    var selected by remember { mutableStateOf(currentLanguage()) }
    // 系统设置也能更改应用语言，显示语言相同时 Activity 可能不会重建。
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { selected = currentLanguage() }

    SettingSpinnerItem(
        title = stringResource(R.string.settings_language_title),
        subtitle = stringResource(R.string.settings_language_subtitle),
        icon = ImageVector.vectorResource(R.drawable.outline_language_24),
        normalRadius = Radius.TopArray,
        options = AppLanguage.entries,
        selected = selected,
        optionText = { stringResource(it.titleRes) },
        onSelect = { language ->
            if (language != selected) {
                AppCompatDelegate.setApplicationLocales(
                    LocaleListCompat.forLanguageTags(language.languageTag)
                )
                selected = language
            }
        }
    )
}

@Composable
private fun themeModeIcon(dark: Boolean): ImageVector = ImageVector.vectorResource(
    if (dark) R.drawable.outline_dark_mode_24 else R.drawable.outline_light_mode_24
)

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
