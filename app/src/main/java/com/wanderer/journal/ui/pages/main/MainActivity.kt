package com.wanderer.journal.ui.pages.main

import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wanderer.journal.AppSettings
import com.wanderer.journal.R
import com.wanderer.journal.SecuritySettings
import com.wanderer.journal.WandererJournal
import com.wanderer.journal.auxiliary.classes.IntentActions
import com.wanderer.journal.auxiliary.classes.Radius
import com.wanderer.journal.auxiliary.enums.settings.ThemeMode
import com.wanderer.journal.data.save.store.viewmodels.SecurityViewModel
import com.wanderer.journal.data.save.store.viewmodels.UpdateViewModel
import com.wanderer.journal.data.save.store.viewmodels.dsAppSettingsViewModel
import com.wanderer.journal.data.save.store.viewmodels.dsSecurityViewModel
import com.wanderer.journal.data.save.store.viewmodels.dsUpdateViewModel
import com.wanderer.journal.helpers.DownloadResult
import com.wanderer.journal.helpers.UpdateCheckResult
import com.wanderer.journal.helpers.checkUpdate
import com.wanderer.journal.helpers.downloadLatestFile
import com.wanderer.journal.helpers.file.deleteFile
import com.wanderer.journal.helpers.installLatestApk
import com.wanderer.journal.helpers.launcherIcon
import com.wanderer.journal.helpers.readVersionInfoFromRemote
import com.wanderer.journal.ui.ExpandingMask
import com.wanderer.journal.ui.components.FloatingNavigationBar
import com.wanderer.journal.ui.components.LocalAppIcon
import com.wanderer.journal.ui.components.screen.LocalBottomBarExtraPadding
import com.wanderer.journal.ui.components.dialogs.MessageDialog
import com.wanderer.journal.ui.navigation.AppNavHost
import com.wanderer.journal.ui.navigation.PendingNavigation
import com.wanderer.journal.ui.navigation.ScreenNavKey
import com.wanderer.journal.ui.navigation.back.NavBackHandler
import com.wanderer.journal.ui.pages.main.diary.DiaryScreen
import com.wanderer.journal.ui.pages.main.home.HomeScreen
import com.wanderer.journal.ui.pages.main.settings.SettingsScreen
import com.wanderer.journal.ui.theme.MaterialAppTheme
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * 主界面
 */
class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        (application as WandererJournal).syncLanguage(this)
        val isRecreation = lastNonConfigurationInstance != null

        // 仅冷启动时处理外部跳转 Intent；配置变更/进程重建由导航栈恢复，避免重复入栈
        if (savedInstanceState == null) {
            handleNavigationIntent(intent)
        }

        setContent {
            val settings by dsAppSettingsViewModel().appSettings.collectAsStateWithLifecycle()
            settings?.let {
                // 系统启动画面在进程启动前绘制，这里按当前图标设置持久化对应的启动画面主题，供下次冷启动使用。
                LaunchedEffect(it.launcherIcon()) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        this@MainActivity.splashScreen.setSplashScreenTheme(
                            it.launcherIcon().splashTheme
                        )
                    }
                }
                // 导航的起始页只在启动时确定，主题则持续跟随设置。
                val initialSettings = remember { it }
                MaterialAppTheme(
                    themeMode = ThemeMode.fromOrdinal(it.themeMode),
                    dynamicColor = it.dynamicColor
                ) {
                    CompositionLocalProvider(LocalAppIcon provides it.launcherIcon()) {
                        MainScreen(
                            initialSettings = initialSettings,
                            isRecreation = isRecreation,
                            currentFirstScreen = it.firstScreen
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNavigationIntent(intent)
    }

    /**
     * 解析通知点击等外部跳转 Intent，转换为待处理的导航请求。
     *
     * 解析后清空 action，避免 Activity 重建时重复触发跳转。
     */
    private fun handleNavigationIntent(intent: Intent?) {
        intent?.let {
            when (intent.action) {
                IntentActions.ACTION_OPEN_WRITE_DIARY -> {
                    PendingNavigation.request(ScreenNavKey.Write(LocalDate.now()))
                }

                IntentActions.ACTION_OPEN_READ_DIARY -> {
                    PendingNavigation.request(ScreenNavKey.Read(LocalDate.now()))
                }
            }
            it.action = null
        }
    }
}

@Composable
private fun MainScreen(
    initialSettings: AppSettings,
    isRecreation: Boolean,
    currentFirstScreen: Int,
    updateViewModel: UpdateViewModel = dsUpdateViewModel(),
    securityViewModel: SecurityViewModel = dsSecurityViewModel()
) {
    val context = LocalContext.current

    // SnackBar显示
    var snackMessage by remember { mutableStateOf<String?>(null) }
    val snackHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackMessage) {
        snackMessage?.let {
            snackHostState.showSnackbar(it)
            snackMessage = null
        }
    }

    // 更新设置
    var updateCheckResult by remember { mutableStateOf<UpdateCheckResult?>(null) }  // 更新检测结果
    var downloadResult by remember { mutableStateOf<DownloadResult?>(null) }        // 安装包下载结果
    LaunchedEffect(Unit) {
        // 切换语言等配置变更会重建 Activity，无需重复执行冷启动任务。
        if (isRecreation) return@LaunchedEffect
        // 检查更新
        val updateSettings = updateViewModel.loadSettingsOnce()
        if (updateSettings.autoUpdateCheck) {
            updateCheckResult = checkUpdate(context, false)
        } else {
            val versionInfo = readVersionInfoFromRemote()
            updateViewModel.setDetectedVersionInfo(
                versionInfo.versionCode,
                versionInfo.versionName
            )
        }

        // 删除安装包
        if (updateSettings.apkUri.isNotEmpty()) {
            deleteFile(updateSettings.apkUri.toUri(), context)
        }
    }

    // 设置项
    var securitySettings by remember { mutableStateOf<SecuritySettings?>(null) }
    LaunchedEffect(Unit) {
        securitySettings = securityViewModel.loadSettingsOnce()
    }

    // ---- 开屏动画进度 ----
    // 只有在 settings 到达后才启动扩张动画
    val animatable = remember { Animatable(0f) }
    val iconAlpha = remember { Animatable(1f) }
    var splashVisible by remember { mutableStateOf(!isRecreation) }

    // 开屏遮罩
    LaunchedEffect(securitySettings) {
        if (securitySettings == null || !splashVisible) return@LaunchedEffect
        // 扩张 + 淡出并行
        launch {
            animatable.animateTo(
                1f,
                animationSpec = tween(durationMillis = 1000, easing = FastOutSlowInEasing)
            )
        }
        iconAlpha.animateTo(
            0f,
            animationSpec = tween(durationMillis = 450, easing = LinearEasing)
        )
        splashVisible = false   // 动画结束，移除遮罩
    }

    // 主屏幕内容
    MainContent(
        appSettings = initialSettings,
        currentFirstScreen = currentFirstScreen,
        securitySettings = securitySettings,
        splashVisible = splashVisible,
        iconAlpha = iconAlpha,
        animatable = animatable
    )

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
                        updateViewModel.setSkipVersionCode(it.info.versionCode)
                    },
                    title = stringResource(R.string.update_new_version_title),
                    message = it.changelog.replace("# ", "#### "),
                    markdown = true,
                )
            }

            is UpdateCheckResult.NotDetected -> {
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
                        updateViewModel.setApkUri(it.fileUri.toString())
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
private fun MainContent(
    appSettings: AppSettings,
    currentFirstScreen: Int,
    securitySettings: SecuritySettings?,
    splashVisible: Boolean,
    iconAlpha: Animatable<Float, AnimationVector1D>,
    animatable: Animatable<Float, AnimationVector1D>
) {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        // 真实界面（此时 settings 已就绪）
        if (securitySettings != null) {
            AppNavHost(
                appSettings = appSettings,
                securitySettings = securitySettings,
                currentFirstScreen = currentFirstScreen
            )
        }

        // 开屏遮罩
        if (splashVisible) {
            ExpandingMask(
                progress = animatable.value,
                iconAlpha = iconAlpha.value,
                maskColor = MaterialTheme.colorScheme.surface,
                iconSize = 120.dp,
                iconCornerRadius = Radius.XLarge,
            )
        }
    }
}

@Composable
fun MainTabs(
    startIndex: Int,
    currentFirstScreen: Int = startIndex,
    onNavigate: (ScreenNavKey) -> Unit,
    onOpenEmotionTagList: () -> Unit,
    onOpenRoleList: () -> Unit,
    onOpenLifeNoteList: () -> Unit,
    onOpenRole: (Long) -> Unit,
) {
    val pagerState = rememberPagerState(
        initialPage = startIndex,
        pageCount = { MainDestination.entries.size }
    )
    val scope = rememberCoroutineScope()

    // 先回到当前「开屏界面」设置对应的标签，然后再返回退出应用。
    // currentFirstScreen 实时跟随 DataStore 设置，修改开屏界面后无需重启即可生效。
    // 用 NavBackHandler：被二级界面盖住时 MainTabs 仍留在组合里供预测性返回预览，
    // 只有它位于栈顶时这个拦截器才生效，不会抢走二级界面的返回事件。
    val backTargetPage = currentFirstScreen.coerceIn(0, MainDestination.entries.lastIndex)
    NavBackHandler(
        enabled = pagerState.settledPage != backTargetPage
    ) {
        scope.launch {
            pagerState.animateScrollToPage(backTargetPage)
        }
    }

    // 仅采集翻页内容，悬浮底栏本身不进入模糊源。
    val hazeState = rememberHazeState()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            FloatingNavigationBar(pagerState, hazeState)
        }
    ) { innerPadding ->
        // 子页面的 Scaffold 已处理系统安全区，只补上悬浮底栏和底部间距。
        val systemBottom = ScaffoldDefaults.contentWindowInsets.asPaddingValues()
            .calculateBottomPadding()
        val extraBottom = (innerPadding.calculateBottomPadding() - systemBottom).coerceAtLeast(0.dp)

        CompositionLocalProvider(LocalBottomBarExtraPadding provides extraBottom) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(hazeState),
                beyondViewportPageCount = 2,
                userScrollEnabled = true
            ) { page ->
                when (MainDestination.entries[page]) {
                    MainDestination.DIARY -> DiaryScreen(
                        onOpenRole = onOpenRole,
                        onSkipToRead = { onNavigate(it) },
                        onSkipToWrite = { onNavigate(it) }
                    )

                    MainDestination.HOME -> HomeScreen(
                        onOpenEmotionTagList = onOpenEmotionTagList,
                        onOpenRoleList = onOpenRoleList,
                        onOpenLifeNoteList = onOpenLifeNoteList,
                        onSkipToRead = { onNavigate(it) },
                        onSkipToStatistics = { onNavigate(ScreenNavKey.Statistics) }
                    )

                    MainDestination.SETTINGS -> SettingsScreen(
                        onSkipToPermission = { onNavigate(ScreenNavKey.PermissionSettings) },
                        onSkipToAbout = { onNavigate(ScreenNavKey.About) },
                        onSkipToShare = { onNavigate(ScreenNavKey.ShareSettings) },
                        onSkipToDiaryAlarm = { onNavigate(ScreenNavKey.DiaryAlarmSettings) },
                        onSkipToDataManage = { onNavigate(ScreenNavKey.DataManage) },
                        onSkipToMediaList = { onNavigate(ScreenNavKey.MediaList) }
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
private fun MainPreview() {
    MaterialAppTheme {
        MainTabs(
            startIndex = 1,
            onNavigate = {},
            onOpenEmotionTagList = {},
            onOpenRoleList = {},
            onOpenLifeNoteList = {},
            onOpenRole = {},
        )
    }
}
