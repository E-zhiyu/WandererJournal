package com.wanderer.journal.ui.pages.main

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.fragment.app.FragmentActivity
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.wanderer.journal.AppSettings
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.Radius
import com.wanderer.journal.data.save.store.viewmodels.AppSettingsViewModel
import com.wanderer.journal.data.save.store.viewmodels.UpdateViewModel
import com.wanderer.journal.data.save.store.viewmodels.dsAppSettingsViewModel
import com.wanderer.journal.data.save.store.viewmodels.dsUpdateViewModel
import com.wanderer.journal.helpers.DownloadResult
import com.wanderer.journal.helpers.UpdateCheckResult
import com.wanderer.journal.helpers.checkUpdate
import com.wanderer.journal.helpers.downloadLatestFile
import com.wanderer.journal.helpers.file.deleteFile
import com.wanderer.journal.helpers.installLatestApk
import com.wanderer.journal.ui.ExpandingMask
import com.wanderer.journal.ui.components.dialogs.MessageDialog
import com.wanderer.journal.ui.pages.main.diary.DiaryScreen
import com.wanderer.journal.ui.pages.main.home.HomeScreen
import com.wanderer.journal.ui.pages.main.settings.SettingsScreen
import com.wanderer.journal.ui.pages.main.settings.sub.AboutScreen
import com.wanderer.journal.ui.pages.main.settings.sub.DataManageScreen
import com.wanderer.journal.ui.pages.main.settings.sub.DiaryAlarmScreen
import com.wanderer.journal.ui.pages.main.settings.sub.PermissionScreen
import com.wanderer.journal.ui.pages.main.settings.sub.ShareSettingsScreen
import com.wanderer.journal.ui.pages.main.settings.sub.TroubleshootingScreen
import com.wanderer.journal.ui.pages.main.settings.sub.media.MediaListScreen
import com.wanderer.journal.ui.pages.media.FullScreenMediaScreen
import com.wanderer.journal.ui.pages.media.MediaInfoScreen
import com.wanderer.journal.ui.navigation.PredictiveBackHost
import com.wanderer.journal.ui.navigation.rememberAnimatedNavigateBack
import com.wanderer.journal.ui.theme.MaterialAppTheme
import kotlinx.coroutines.launch

/**
 * 主界面
 *
 * 继承 [FragmentActivity] 而非 [androidx.activity.ComponentActivity]，
 * 因为 androidx.biometric 的 BiometricPrompt 需要以 FragmentActivity 作为宿主，
 * 设置页中的身份验证开关依赖这一点。
 */
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            MaterialAppTheme {
                MainScreen()
            }
        }
    }
}

@Composable
private fun MainScreen(
    onSettingsLoaded: (AppSettings) -> Unit = {},
    updateViewModel: UpdateViewModel = dsUpdateViewModel(),
    appSettingsViewModel: AppSettingsViewModel = dsAppSettingsViewModel()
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
        // 检查更新
        val updateSettings = updateViewModel.loadSettingsOnce()
        if (updateSettings.autoUpdateCheck) {
            updateCheckResult = checkUpdate(context, false)
        }

        // 删除安装包
        if (updateSettings.apkUri.isNotEmpty()) {
            deleteFile(updateSettings.apkUri.toUri(), context)
        }
    }

    // APP 设置
    var appSettings by remember { mutableStateOf<AppSettings?>(null) }
    LaunchedEffect(Unit) {
        appSettings = appSettingsViewModel.loadSettingsOnce()
        onSettingsLoaded(appSettings!!)
    }

    // ---- 开屏动画进度 ----
    // 只有在 settings 到达后才启动扩张动画
    val animatable = remember { Animatable(0f) }
    val iconAlpha = remember { Animatable(1f) }
    var splashVisible by remember { mutableStateOf(true) }

    // 开屏遮罩
    LaunchedEffect(appSettings) {
        if (appSettings == null) return@LaunchedEffect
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
        appSettings = appSettings,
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
                        updateViewModel.setSkipVersionCode(it.info.splitVersionCode)
                    },
                    title = stringResource(R.string.find_new_version),
                    message = it.changeLog,
                    useMarkdown = true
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
                    confirmTitle = stringResource(R.string.install_now),
                    onConfirm = {
                        installLatestApk(context, it.contentUri)
                        updateViewModel.setApkUri(it.fileUri.toString())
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
private fun MainContent(
    appSettings: AppSettings?,
    splashVisible: Boolean,
    iconAlpha: Animatable<Float, AnimationVector1D>,
    animatable: Animatable<Float, AnimationVector1D>
) {
    // 外层导航：承载二级页面（About / Troubleshooting）
    val navController = rememberNavController()

    Box(Modifier.fillMaxSize()) {
        // 真实界面（此时 settings 已就绪）
        appSettings?.let {
            PredictiveBackHost(navController = navController) {
                AppNavHost(navController, it)
            }
        }

        // 开屏遮罩
        if (splashVisible) {
            ExpandingMask(
                progress = animatable.value,
                iconAlpha = iconAlpha.value,
                maskColor = MaterialTheme.colorScheme.background, // 与系统闪屏背景一致
                iconSize = 120.dp,
                iconCornerRadius = Radius.XLarge,
            )
        }
    }
}

@Composable
private fun AppNavHost(
    navController: NavHostController,
    appSettings: AppSettings
) {
    // 顶栏返回箭头不能直接 popBackStack()，否则会绕过返回分发器，
    // PredictiveBackHost 收不到事件，界面会瞬间切换而没有飞出动画
    val onNavigateBack = rememberAnimatedNavigateBack()

    NavHost(
        navController = navController,
        startDestination = ScreenRoutes.MainTabs,
        modifier = Modifier.fillMaxSize(),
        enterTransition = {
            slideInHorizontally(
                initialOffsetX = { it },
                animationSpec = tween(250)
            )
        },
        exitTransition = {
            slideOutHorizontally(
                targetOffsetX = { -it / 3 },
                animationSpec = tween(250)
            )
        },
        // 返回动画由 PredictiveBackHost 自己播放：这里关掉 NavHost 的 pop 过渡，
        // 否则松手后会再叠一层淡入淡出，出现重影
        popEnterTransition = { EnterTransition.None },
        popExitTransition = { ExitTransition.None },
    ) {
        // 主界面
        composable<ScreenRoutes.MainTabs> {
            MainTabs(
                startIndex = appSettings.firstScreen,
                navController = navController
            )
        }

        // 权限设置
        composable<ScreenRoutes.PermissionSettings> {
            PermissionScreen { onNavigateBack() }
        }

        // 关于软件
        composable<ScreenRoutes.About> {
            AboutScreen(
                onNavigateBack = onNavigateBack,
                onNavigateToTroubleshooting = {
                    navController.navigate(ScreenRoutes.Troubleshooting)
                }
            )
        }

        // 疑难解答
        composable<ScreenRoutes.Troubleshooting> {
            TroubleshootingScreen { onNavigateBack() }
        }

        // 分享设置
        composable<ScreenRoutes.ShareSettings> {
            ShareSettingsScreen(
                onNavigateBack = onNavigateBack
            )
        }

        // 日记提醒设置
        composable<ScreenRoutes.DiaryAlarmSettings> {
            DiaryAlarmScreen(
                onNavigateBack = onNavigateBack
            )
        }

        // 数据管理界面
        composable<ScreenRoutes.DataManage> {
            DataManageScreen(
                onNavigateBack = onNavigateBack
            )
        }

        // 媒体列表界面
        composable<ScreenRoutes.MediaList> {
            MediaListScreen(
                onNavigateBack = onNavigateBack,
                onSkipToFullScreenMedia = { route -> navController.navigate(route) }
            )
        }

        // 全屏媒体界面
        composable<ScreenRoutes.FullScreenMedia> { backStackEntry ->
            val route: ScreenRoutes.FullScreenMedia = backStackEntry.toRoute()
            FullScreenMediaScreen(
                onNavigateBack = onNavigateBack,
                onNavigateInfo = { route -> navController.navigate(route) },
                uris = route.uris,
                initialPos = route.initialPos
            )
        }

        // 媒体详情界面
        composable<ScreenRoutes.MediaInfo> { backStackEntry ->
            val route: ScreenRoutes.MediaInfo = backStackEntry.toRoute()
            MediaInfoScreen(
                onNavigateBack = onNavigateBack,
                uri = route.uri
            )
        }
    }
}

@Composable
private fun MainTabs(
    startIndex: Int,
    navController: NavController
) {
    val pagerState = rememberPagerState(
        initialPage = startIndex,
        pageCount = { MainDestination.entries.size }
    )
    val scope = rememberCoroutineScope()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            NavigationBar {
                MainDestination.entries.forEachIndexed { index, destination ->
                    val selected = pagerState.currentPage == index
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            if (!selected) {
                                scope.launch {
                                    pagerState.animateScrollToPage(index)
                                }
                            }
                        },
                        icon = {
                            Icon(
                                painter = painterResource(destination.iconRes),
                                contentDescription = stringResource(destination.titleRes)
                            )
                        },
                        label = { Text(stringResource(destination.titleRes)) }
                    )
                }
            }
        }
    ) { innerPadding ->
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = innerPadding.calculateStartPadding(LayoutDirection.Ltr),
                    end = innerPadding.calculateEndPadding(LayoutDirection.Ltr),
                    bottom = innerPadding.calculateBottomPadding()
                ),
            beyondViewportPageCount = 2,
            userScrollEnabled = true
        ) { page ->
            when (MainDestination.entries[page]) {
                MainDestination.DIARY -> DiaryScreen()
                MainDestination.HOME -> HomeScreen()
                MainDestination.SETTINGS -> SettingsScreen(
                    onSkipToPermission = { navController.navigate(ScreenRoutes.PermissionSettings) },
                    onSkipToAbout = { navController.navigate(ScreenRoutes.About) },
                    onSkipToShare = { navController.navigate(ScreenRoutes.ShareSettings) },
                    onSkipToDiaryAlarm = { navController.navigate(ScreenRoutes.DiaryAlarmSettings) },
                    onSkipToDataManage = { navController.navigate(ScreenRoutes.DataManage) },
                    onSkipToMediaList = { navController.navigate(ScreenRoutes.MediaList) }
                )
            }
        }
    }
}