package com.wanderer.journal.ui.pages.main

import android.content.res.Configuration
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
import androidx.compose.animation.togetherWith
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.ui.NavDisplay
import com.mikepenz.markdown.model.rememberMarkdownState
import com.wanderer.journal.AppSettings
import com.wanderer.journal.R
import com.wanderer.journal.SecuritySettings
import com.wanderer.journal.auxiliary.classes.Radius
import com.wanderer.journal.data.save.store.viewmodels.AppSettingsViewModel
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
import com.wanderer.journal.helpers.readVersionInfoFromRemote
import com.wanderer.journal.ui.ExpandingMask
import com.wanderer.journal.ui.components.dialogs.MarkdownDialog
import com.wanderer.journal.ui.components.dialogs.MessageDialog
import com.wanderer.journal.ui.navigation.NavBackHandler
import com.wanderer.journal.ui.navigation.PredictiveBackHost
import com.wanderer.journal.ui.navigation.ScreenNavKey
import com.wanderer.journal.ui.navigation.SharedElementTransition
import com.wanderer.journal.ui.navigation.push
import com.wanderer.journal.ui.navigation.rememberAnimatedExit
import com.wanderer.journal.ui.navigation.rememberAnimatedNavigateBack
import com.wanderer.journal.ui.pages.AuthScreen
import com.wanderer.journal.ui.pages.AuthState
import com.wanderer.journal.ui.pages.paragraph.ParagraphMode
import com.wanderer.journal.ui.pages.paragraph.ParagraphRoute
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
import com.wanderer.journal.ui.pages.paragraph.share.SharePreviewScreen
import com.wanderer.journal.ui.theme.MaterialAppTheme
import kotlinx.coroutines.launch

/**
 * 主界面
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
    appSettingsViewModel: AppSettingsViewModel = dsAppSettingsViewModel(),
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
    var appSettings by remember { mutableStateOf<AppSettings?>(null) }
    LaunchedEffect(Unit) {
        appSettings = appSettingsViewModel.loadSettingsOnce()
        securitySettings = securityViewModel.loadSettingsOnce()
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
        securitySettings = securitySettings,
        splashVisible = splashVisible,
        iconAlpha = iconAlpha,
        animatable = animatable
    )

    // 更新日志
    updateCheckResult?.let {
        when (it) {
            is UpdateCheckResult.DetectedNew -> {
                val changelog = rememberMarkdownState(it.changelog.replace("# ", "#### "))
                MarkdownDialog(
                    onDismiss = { updateCheckResult = null },
                    confirmTitle = stringResource(R.string.update),
                    onConfirm = {
                        downloadLatestFile(
                            context = context,
                            versionName = it.info.versionName,
                            callback = { result -> downloadResult = result }
                        )
                    },
                    cancelTitle = stringResource(R.string.skip_this_version),
                    onCancel = {
                        updateViewModel.setSkipVersionCode(it.info.versionCode)
                    },
                    title = stringResource(R.string.find_new_version),
                    message = changelog,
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
    securitySettings: SecuritySettings?,
    splashVisible: Boolean,
    iconAlpha: Animatable<Float, AnimationVector1D>,
    animatable: Animatable<Float, AnimationVector1D>
) {
    Box(Modifier.fillMaxSize()) {
        // 真实界面（此时 settings 已就绪）
        if (appSettings != null && securitySettings != null) {
            AppNavHost(appSettings = appSettings, securitySettings = securitySettings)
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

/** 页面切换动画时长（毫秒），与原先 Navigation Compose 的过渡保持一致 */
private const val NAV_TRANSITION_DURATION = 250

/**
 * 应用级导航容器（Navigation 3）。
 */
@Composable
private fun AppNavHost(appSettings: AppSettings, securitySettings: SecuritySettings) {
    // 返回栈。rememberNavBackStack 会把栈内容写进 SavedState，
    // 进程被回收后重建时能原样恢复（依赖路由上的 @Serializable）。
    val backStack = if (securitySettings.authSwitch) {
        rememberNavBackStack(ScreenNavKey.MainTabs, ScreenNavKey.Auth)
    } else {
        rememberNavBackStack(ScreenNavKey.MainTabs)
    }

    /**
     * 监听 [com.wanderer.journal.ui.pages.AuthState] 中是否需要进行身份验证的逻辑
     */
    val needAuth by AuthState.needAuth.collectAsStateWithLifecycle()
    LaunchedEffect(needAuth) {
        if (needAuth) {
            if (backStack.lastOrNull() !is ScreenNavKey.Auth) {
                backStack.add(ScreenNavKey.Auth)
            }
            AuthState.consumeAuthRequest()
        }
    }

    /**
     * 直接出栈一步，不带任何动画。
     *
     * 两个地方会用到：预测性返回动画播完之后（动画已经飞出去了），
     * 以及拿不到上一级快照时交给 NavDisplay 的兜底返回。
     */
    val popBackStack: () -> Unit = {
        if (backStack.size > 1) {
            backStack.removeLastOrNull()
        }
    }

    /**
     * UI 里的返回（顶栏返回箭头、各界面自己的返回按钮）。
     */
    val navigateBack: () -> Unit = rememberAnimatedNavigateBack()

    /** 打开新页面（默认转场：右滑入 + 旧界面向左让出 1/3） */
    val navigate: (ScreenNavKey) -> Unit =
        remember(backStack) { { route -> backStack.push(route) } }

    /** 以共享元素转场打开新页面：新界面从 [SharedElementTransition.origin] 那块矩形长到整屏 */
    val navigateShared: (ScreenNavKey, SharedElementTransition) -> Unit =
        remember(backStack) { { route, transition -> backStack.push(route, transition) } }

    // 返回栈 → 界面的映射。套好装饰器的 NavEntry 列表交给 NavDisplay；
    // 预测性返回要露出的「上一层」也在这份列表里，由 PredictiveBackHost 提供的场景策略
    // 让 NavDisplay 自己把它和当前层放进同一个场景一起渲染。
    val entries = rememberScreenEntries(
        backStack = backStack,
        appSettings = appSettings,
        onNavigate = navigate,
        onNavigateShared = navigateShared,
        onNavigateBack = navigateBack,
    )

    PredictiveBackHost(
        screenCount = entries.size,
        onPop = popBackStack,
    ) { sceneStrategy, popWithoutAnimation ->
        AppNavDisplay(
            entries = entries,
            sceneStrategy = sceneStrategy,
            popWithoutAnimation = popWithoutAnimation,
            onBack = popBackStack,
        )
    }
}

/**
 * 返回栈 → 界面。
 */
@Composable
private fun rememberScreenEntries(
    backStack: NavBackStack<NavKey>,
    appSettings: AppSettings,
    onNavigate: (ScreenNavKey) -> Unit,
    onNavigateShared: (ScreenNavKey, SharedElementTransition) -> Unit,
    onNavigateBack: () -> Unit,
): List<NavEntry<NavKey>> {
    val provider: (NavKey) -> NavEntry<NavKey> = remember(
        appSettings,
        onNavigate,
        onNavigateShared,
        onNavigateBack,
    ) {
        entryProvider {

            // 主界面
            entry<ScreenNavKey.MainTabs> {
                MainTabs(
                    startIndex = appSettings.firstScreen,
                    onNavigate = onNavigate
                )
            }

            // 权限设置
            entry<ScreenNavKey.PermissionSettings> {
                PermissionScreen { onNavigateBack() }
            }

            // 关于软件
            entry<ScreenNavKey.About> {
                AboutScreen(
                    onNavigateBack = onNavigateBack,
                    onNavigateToTroubleshooting = { onNavigate(ScreenNavKey.Troubleshooting) }
                )
            }

            // 疑难解答
            entry<ScreenNavKey.Troubleshooting> {
                TroubleshootingScreen { onNavigateBack() }
            }

            // 分享设置
            entry<ScreenNavKey.ShareSettings> {
                ShareSettingsScreen(
                    onNavigateBack = onNavigateBack
                )
            }

            // 日记提醒设置
            entry<ScreenNavKey.DiaryAlarmSettings> {
                DiaryAlarmScreen(
                    onNavigateBack = onNavigateBack
                )
            }

            // 数据管理界面
            entry<ScreenNavKey.DataManage> {
                DataManageScreen(
                    onNavigateBack = onNavigateBack
                )
            }

            // 媒体列表界面
            entry<ScreenNavKey.MediaList> {
                MediaListScreen(
                    onNavigateBack = onNavigateBack,
                    // 带转场入栈：全屏大图从被点的那一格「长」出来，退场时缩回那一格
                    onSkipToFullScreenMedia = { route, transition ->
                        onNavigateShared(route, transition)
                    }
                )
            }

            // 全屏媒体界面
            entry<ScreenNavKey.FullScreenMedia> { route ->
                FullScreenMediaScreen(
                    onNavigateBack = onNavigateBack,
                    onNavigateInfo = { info -> onNavigate(info) },
                    uris = route.uris,
                    initialPos = route.initialPos
                )
            }

            // 媒体详情界面
            entry<ScreenNavKey.MediaInfo> { route ->
                MediaInfoScreen(
                    onNavigateBack = onNavigateBack,
                    uri = route.uri
                )
            }

            // 身份验证界面
            entry<ScreenNavKey.Auth> {
                val exitAnimated = rememberAnimatedExit()   // 获取单独的退出动画
                AuthScreen(
                    onAuthSuccess = exitAnimated,
                )
            }

            // 写日记界面
            entry<ScreenNavKey.Write> { route ->
                ParagraphRoute(
                    onNavigateBack = onNavigateBack,
                    // 带转场入栈：全屏大图从被点的那一格「长」出来，退场时缩回那一格
                    onSkipToFullScreenMedia = { media, transition ->
                        onNavigateShared(media, transition)
                    },
                    enterDate = route.date,
                    initialMode = ParagraphMode.WRITE
                )
            }

            // 读日记界面
            entry<ScreenNavKey.Read> { route ->
                ParagraphRoute(
                    onNavigateBack = onNavigateBack,
                    onSkipToFullScreenMedia = { media, transition ->
                        onNavigateShared(media, transition)
                    },
                    enterDate = route.date,
                    initialMode = ParagraphMode.READ
                )
            }

            // 分享预览界面
            entry<ScreenNavKey.SharePreview> { route->
                SharePreviewScreen(
                    paragraphIds = route.paragraphIds,
                    onNavigateBack = onNavigateBack
                )
            }
        }
    }

    return rememberDecoratedNavEntries(
        backStack = backStack,
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = provider,
    )
}

/**
 * 应用界面的渲染层（Navigation 3 的 [NavDisplay]）。
 *
 * 界面列表在 [rememberScreenEntries] 里就已经组合好了（连装饰器一起），这里只负责
 * 「用哪种场景、播哪种过渡」。
 *
 * @param entries 已套好装饰器的界面列表
 * @param sceneStrategy 由 [PredictiveBackHost] 提供的场景策略：手势进行时会把
 *   「上一层 + 当前层」放进同一个场景，从而露出真实的上一级界面
 * @param popWithoutAnimation 预测性返回动画已经播完：出栈时不要再播 NavDisplay 自己的滑动
 * @param onBack 兜底返回：PredictiveBackHost 接管不了时（栈底、系统不支持预测性返回等）
 */
@Composable
private fun AppNavDisplay(
    entries: List<NavEntry<NavKey>>,
    sceneStrategy: SceneStrategy<NavKey>,
    popWithoutAnimation: Boolean,
    onBack: () -> Unit,
) {
    NavDisplay(
        entries = entries,
        modifier = Modifier.fillMaxSize(),
        onBack = onBack,
        sceneStrategies = listOf(sceneStrategy),
        transitionSpec = {
            // 入栈的滑动由 PredictiveBackScene 自己播：上一层现在和当前层待在同一个场景里，
            // 交给 AnimatedContent 平移整个场景的话，已经停在原位的上一层会一起从右边滑进来。
            // 场景没换（只是手势开关被拨动）时同样不能动。两种情况都走 None。
            EnterTransition.None togetherWith ExitTransition.None
        },
        popTransitionSpec = {
            if (popWithoutAnimation) {
                // 飞出 + 遮罩淡出已经在 PredictiveBackHost 里播完了，
                // 这里必须瞬时切过去，否则会在复位那一帧看到半截滑动
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                slideInHorizontally(tween(NAV_TRANSITION_DURATION)) { -it / 3 } togetherWith
                        slideOutHorizontally(tween(NAV_TRANSITION_DURATION)) { it }
            }
        },
        predictivePopTransitionSpec = {
            // 正常不会走到：手势由 PredictiveBackHost 接管，NavDisplay 收不到预测性返回事件。
            // 保留一份与 pop 相同的滑动，作为极端情况下的兜底。
            slideInHorizontally(tween(NAV_TRANSITION_DURATION)) { -it / 3 } togetherWith
                    slideOutHorizontally(tween(NAV_TRANSITION_DURATION)) { it }
        },
    )
}

@Composable
private fun MainTabs(
    startIndex: Int,
    onNavigate: (ScreenNavKey) -> Unit
) {
    val pagerState = rememberPagerState(
        initialPage = startIndex,
        pageCount = { MainDestination.entries.size }
    )
    val scope = rememberCoroutineScope()

    // 先回到最初的界面，然后再返回退出应用。
    // 用 NavBackHandler：被二级界面盖住时 MainTabs 仍留在组合里供预测性返回预览，
    // 只有它位于栈顶时这个拦截器才生效，不会抢走二级界面的返回事件。
    NavBackHandler(
        enabled = pagerState.settledPage != startIndex
    ) {
        scope.launch {
            pagerState.animateScrollToPage(startIndex)
        }
    }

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
                MainDestination.DIARY -> DiaryScreen(
                    onSkipToRead = { onNavigate(it) },
                    onSkipToWrite = { onNavigate(it) }
                )

                MainDestination.HOME -> HomeScreen(
                    onSkipToRead = { onNavigate(it) }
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
            onNavigate = {}
        )
    }
}
