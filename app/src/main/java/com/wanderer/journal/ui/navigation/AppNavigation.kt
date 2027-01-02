package com.wanderer.journal.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
import com.wanderer.journal.AppSettings
import com.wanderer.journal.SecuritySettings
import com.wanderer.journal.ui.navigation.back.PredictiveBackHost
import com.wanderer.journal.ui.navigation.back.rememberAnimatedExit
import com.wanderer.journal.ui.navigation.back.rememberAnimatedNavigateBack
import com.wanderer.journal.ui.pages.AuthScreen
import com.wanderer.journal.ui.pages.AuthState
import com.wanderer.journal.ui.pages.emotion.EmotionTagInputScreen
import com.wanderer.journal.ui.pages.emotion.EmotionTagListScreen
import com.wanderer.journal.ui.pages.life.LifeNoteInputScreen
import com.wanderer.journal.ui.pages.life.LifeNoteListScreen
import com.wanderer.journal.ui.pages.main.MainTabs
import com.wanderer.journal.ui.pages.main.settings.sub.AboutScreen
import com.wanderer.journal.ui.pages.main.settings.sub.DataManageScreen
import com.wanderer.journal.ui.pages.main.settings.sub.DiaryAlarmScreen
import com.wanderer.journal.ui.pages.main.settings.sub.PermissionScreen
import com.wanderer.journal.ui.pages.main.settings.sub.ShareSettingsScreen
import com.wanderer.journal.ui.pages.main.settings.sub.TroubleshootingScreen
import com.wanderer.journal.ui.pages.main.settings.sub.media.MediaListScreen
import com.wanderer.journal.ui.pages.media.FullScreenMediaScreen
import com.wanderer.journal.ui.pages.media.MediaInfoScreen
import com.wanderer.journal.ui.pages.paragraph.auxiliary.ParagraphMode
import com.wanderer.journal.ui.pages.paragraph.ParagraphRoute
import com.wanderer.journal.ui.pages.role.RoleInputScreen
import com.wanderer.journal.ui.pages.role.RoleListScreen
import com.wanderer.journal.ui.pages.statistics.StatisticsScreen

/** 页面切换动画时长（毫秒），与原先 Navigation Compose 的过渡保持一致 */
private const val NAV_TRANSITION_DURATION = 250

/**
 * 应用级导航容器（Navigation 3）。
 */
@Composable
fun AppNavHost(
    appSettings: AppSettings,
    securitySettings: SecuritySettings,
    currentFirstScreen: Int = appSettings.firstScreen
) {
    // 返回栈。rememberNavBackStack 会把栈内容写进 SavedState，
    // 进程被回收后重建时能原样恢复（依赖路由上的 @Serializable）。
    val backStack = if (securitySettings.authSwitch) {
        rememberNavBackStack(ScreenNavKey.MainTabs, ScreenNavKey.Auth)
    } else {
        rememberNavBackStack(ScreenNavKey.MainTabs)
    }
    val navigator = remember(backStack) { AppNavigator(backStack) }
    val top = navigator.top

    /**
     * 监听 [com.wanderer.journal.ui.pages.AuthState] 中是否需要进行身份验证的逻辑
     */
    val needAuth by AuthState.needAuth.collectAsStateWithLifecycle()
    LaunchedEffect(needAuth) {
        if (needAuth) {
            navigator.push(ScreenNavKey.Auth)
            AuthState.consumeAuthRequest()
        }
    }

    /**
     * UI 里的返回（顶栏返回箭头、各界面自己的返回按钮）。
     */
    val navigateBack: () -> Unit = rememberAnimatedNavigateBack()

    /** 打开新页面（默认转场：右滑入 + 旧界面向左让出 1/3） */
    var lastNavTime by remember { mutableLongStateOf(0L) }  // 防抖，防止多次点击进入重复的界面导致报错
    val navigate: (ScreenNavKey) -> Unit = remember(navigator) {
        { route ->
            val now = System.currentTimeMillis()
            if (now - lastNavTime > 300) {
                lastNavTime = now
                navigator.push(route)
            }
        }
    }

    /** 以共享元素转场打开新页面：新界面从 [SharedElementTransition.origin] 那块矩形长到整屏 */
    val navigateShared: (ScreenNavKey, SharedElementTransition) -> Unit =
        remember(navigator) { { route, transition -> navigator.push(route, transition) } }

    // 消费界面外部（如点击日记提醒通知）发起的导航请求
    val pendingNavKey by PendingNavigation.key.collectAsStateWithLifecycle()
    LaunchedEffect(pendingNavKey, top) {
        val target = pendingNavKey ?: return@LaunchedEffect
        // 身份验证界面还在栈中时先等待解锁完成，否则写日记界面会盖在验证界面之上绕过解锁
        if (backStack.any { it is ScreenNavKey.Auth }) return@LaunchedEffect
        PendingNavigation.consume()
        // 避免重复入栈（如当前已停留在目标页面）
        if (backStack.lastOrNull() != target) {
            navigator.push(target)
        }
    }

    // 返回栈 → 界面的映射。套好装饰器的 NavEntry 列表交给 NavDisplay；
    // 预测性返回要露出的「上一层」也在这份列表里，由 PredictiveBackHost 提供的场景策略
    // 让 NavDisplay 自己把它和当前层放进同一个场景一起渲染。
    val entries = rememberScreenEntries(
        backStack = backStack,
        appSettings = appSettings,
        currentFirstScreen = currentFirstScreen,
        onNavigate = navigate,
        onNavigateShared = navigateShared,
        onNavigateBack = navigateBack,
    )

    PredictiveBackHost(
        navigator = navigator,
        topEntry = entries.last(),
    ) { sceneStrategy, popWithoutAnimation ->
        AppNavDisplay(
            entries = entries,
            sceneStrategy = sceneStrategy,
            popWithoutAnimation = popWithoutAnimation,
            onBack = { navigator.pop(top) },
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
    currentFirstScreen: Int,
    onNavigate: (ScreenNavKey) -> Unit,
    onNavigateShared: (ScreenNavKey, SharedElementTransition) -> Unit,
    onNavigateBack: () -> Unit,
): List<NavEntry<NavKey>> {
    val latestFirstScreen = rememberUpdatedState(currentFirstScreen)    // 保存最新的开屏界面实现跟随设置项的逻辑
    val provider: (NavKey) -> NavEntry<NavKey> = remember(
        appSettings,
        onNavigate,
        onNavigateShared,
        onNavigateBack,
    ) {
        val openRole: (Long?) -> Unit = { roleId -> onNavigate(ScreenNavKey.RoleInput(roleId)) }
        entryProvider {

            // 主界面
            entry<ScreenNavKey.MainTabs> {
                MainTabs(
                    startIndex = appSettings.firstScreen,
                    currentFirstScreen = latestFirstScreen.value,
                    onNavigate = onNavigate,
                    onOpenEmotionTagList = { onNavigate(ScreenNavKey.EmotionTagList) },
                    onOpenRoleList = { onNavigate(ScreenNavKey.RoleList) },
                    onOpenLifeNoteList = { onNavigate(ScreenNavKey.LifeNoteList) },
                    onOpenRole = openRole,
                )
            }

            // 情绪标签列表
            entry<ScreenNavKey.EmotionTagList> {
                EmotionTagListScreen(
                    onNavigateBack = onNavigateBack,
                    onOpenEmotionTag = { onNavigate(ScreenNavKey.EmotionTagInput(it)) },
                )
            }

            // 情绪标签输入
            entry<ScreenNavKey.EmotionTagInput> { route ->
                EmotionTagInputScreen(
                    emotionId = route.emotionId,
                    onNavigateBack = onNavigateBack,
                )
            }

            // 人生笔记列表
            entry<ScreenNavKey.LifeNoteList> {
                LifeNoteListScreen(
                    onNavigateBack = onNavigateBack,
                    onOpenLifeNote = { onNavigate(ScreenNavKey.LifeNoteInput(it)) }
                )
            }

            // 人生笔记输入
            entry<ScreenNavKey.LifeNoteInput> { route ->
                LifeNoteInputScreen(lifeNoteId = route.lifeNoteId, onNavigateBack = onNavigateBack)
            }

            // 角色列表
            entry<ScreenNavKey.RoleList> {
                RoleListScreen(onNavigateBack = onNavigateBack, onOpenRole = openRole)
            }

            // 角色输入
            entry<ScreenNavKey.RoleInput> { route ->
                RoleInputScreen(roleId = route.roleId, onNavigateBack = onNavigateBack)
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
                    onSkipToRead = onNavigate,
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
                    onOpenRole = openRole,
                    // 带转场入栈：全屏大图从被点的那一格「长」出来，退场时缩回那一格
                    onSkipToFullScreenMedia = { media, transition ->
                        onNavigateShared(media, transition)
                    },
                    enterDate = route.date,
                    onAddEmotionTag = {
                        onNavigate(ScreenNavKey.EmotionTagInput())
                    },
                    initialMode = ParagraphMode.WRITE
                )
            }

            // 读日记界面
            entry<ScreenNavKey.Read> { route ->
                ParagraphRoute(
                    onNavigateBack = onNavigateBack,
                    onOpenRole = openRole,
                    onSkipToFullScreenMedia = { media, transition ->
                        onNavigateShared(media, transition)
                    },
                    enterDate = route.date,
                    enterTarget = route.target,
                    onAddEmotionTag = {
                        onNavigate(ScreenNavKey.EmotionTagInput())
                    },
                    initialMode = ParagraphMode.READ
                )
            }

            // 数据统计
            entry<ScreenNavKey.Statistics> {
                StatisticsScreen(
                    onNavigateBack = onNavigateBack,
                    onSkipToRead = { route -> onNavigate(route) }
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
 * @param entries 已套好装饰器的界面列表
 * @param sceneStrategy 由 [PredictiveBackHost] 提供，将上一层和当前层放进同一个场景
 * @param popWithoutAnimation 预测性返回动画已经播完：出栈时不要再播 NavDisplay 自己的滑动
 * @param onBack NavDisplay 请求出栈时仍需校验栈顶和页面的返回策略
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
