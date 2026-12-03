package com.wanderer.journal.ui.navigation

import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.activity.BackEventCompat
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigation3.scene.SceneStrategy
import kotlinx.coroutines.launch

/** 松手后向手势对侧飞出的时长 */
private const val EXIT_DURATION = 160

/** 松手后「缩小归位」的时长：已经跟着手势缩过一段，剩下的路比从静止出发短 */
private const val SHRINK_DURATION = 240

/** 手势取消时回弹的时长 */
private const val CANCEL_DURATION = 220

/**
 * 出栈之后最多等几帧，让场景把「正在离开的那一层」真正从组合里移除。
 *
 * 复位（[PredictiveBackSceneState.reset]）必须等这一层走了再做：退出动画结束时它正停在
 * 「已经飞出屏幕 / 已经缩回格子」的姿态上（看不见），而提前复位会让它在被移除前
 * 用原姿态再画几帧，也就是退出动画播完后闪一下原界面。
 *
 * 实测 NavDisplay 摘掉这一层比出栈晚约 3 帧；等不到也只是多看几帧「停在落点上」的画面，
 * 不会有副作用，所以给一个宽松的上限。
 */
private const val MAX_SETTLE_FRAMES = 12

/**
 * 「让当前界面像返回一样离开」的入口：播完整的退出动画（缩放 → 向对侧飞出 → 遮罩淡出），
 * 动画播完才真正出栈。
 *
 * 给那些不是由返回触发、但界面确实该走了的场合用，例如身份验证成功之后隐藏
 * [com.wanderer.journal.ui.pages.AuthScreen]。调用它得到的观感与「点顶栏返回箭头」
 * 完全一致；没有上一层（栈底）时什么也不做。
 *
 * 由 [PredictiveBackHost] 向下提供，界面里用 [rememberAnimatedExit] 取。
 */
val LocalAnimatedExit = compositionLocalOf { {} }

/**
 * 全局的 Compose 预测性返回动画控制器（Navigation 3）。
 *
 * 效果：
 * 1. 从一侧边缘触发返回手势时，当前界面以**对侧边缘 + 手指所在 Y 坐标**为锚点线性缩小、
 *    带上 [com.wanderer.journal.auxiliary.classes.Radius.XLarge] 的圆角，露出上一级界面；
 * 2. 手指上下移动时锚点跟随手指，缩小的界面呈现出跟随手指 Y 轴的观感；
 * 3. 松手返回时，缩小的界面向手势的另一侧快速平移飞出，随后完成返回；
 *    若这一层是以**共享元素**入场的（见 [SharedElementTransition]），改为缩小、
 *    平移回到它在上一级界面里的那块矩形，落点跟着翻页走；
 *    落点是「一条长条」（[SharedElementFit.Stretch]）时，改为缩成一块底色、再收进那一行，
 *    与入场时「长条伸展 → 淡入新界面」的顺序正好相反；
 * 4. 露出的上一级界面盖着一层黑色遮罩：手势阶段随返回进度变淡，
 *    松手飞出时继续平滑淡到完全透明，上一级界面是「慢慢变亮」的；
 * 5. 点击顶栏返回箭头同样会播放飞出动画（顶栏回调应使用 [rememberAnimatedNavigateBack]）；
 * 6. 不是由返回触发的离场（例如身份验证成功）也能播同一套动画，
 *    界面里用 [rememberAnimatedExit] 取到回调后调用即可。
 */
@Composable
fun <T : Any> PredictiveBackHost(
    screenCount: Int,
    onPop: () -> Unit,
    content: @Composable (sceneStrategy: SceneStrategy<T>, popWithoutAnimation: Boolean) -> Unit,
) {
    val view = LocalView.current
    val dispatcherOwner = LocalOnBackPressedDispatcherOwner.current
    val scope = rememberCoroutineScope()

    /**
     * 是否手势导航；三键导航下没有可靠的手势方向，飞出方向一律走 [FALLBACK_EDGE]。
     */
    var gestureNav by remember(view) { mutableStateOf(view.context.usesGestureNavigation()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        gestureNav = view.context.usesGestureNavigation()
    }

    val hasPreviousScreen = screenCount > 1

    /** 回调会被 remember 住，onPop / hasPreviousScreen 必须走「最新值」 */
    val currentOnPop by rememberUpdatedState(onPop)
    val currentHasPrevious by rememberUpdatedState(hasPreviousScreen)

    /** 手势状态，由下面的返回回调写、由场景读 */
    val state = remember { PredictiveBackSceneState() }

    /**
     * 本次栈变化是不是「入栈」。
     */
    var lastScreenCount by remember { mutableIntStateOf(screenCount) }
    val pushed = screenCount > lastScreenCount
    SideEffect { lastScreenCount = screenCount }
    val currentPushed = rememberUpdatedState(pushed)

    /**
     * 交给 `NavDisplay` 的场景策略。
     *
     * key 里带上 [PredictiveBackSceneState.revealing]：手势一开始就换一个新实例，
     * `NavDisplay` 内部 `rememberSceneState` 的 `remember` 因此重算场景
     * （详见 [PredictiveBackSceneStrategy] 的注释）。
     */
    val sceneStrategy: SceneStrategy<T> =
        remember(state, state.revealing) {
            PredictiveBackSceneStrategy(state) { currentPushed.value }
        }

    /** 是否正在播放飞出动画，避免连点返回时重复触发 */
    var exiting by remember { mutableStateOf(false) }

    /** 给 `NavDisplay` 的开关：出栈时不要再播它自己的滑动（见 [content] 的参数说明） */
    var popWithoutAnimation by remember { mutableStateOf(false) }

    /**
     * 播放飞出动画，并把返回栈退一步。
     *
     * @param startedFromRest 起点是「界面还完整停在原位」（顶栏返回箭头、三键导航返回键、
     *   身份验证成功）：动画要自己把缩放补上；手势松手时进度已经在那里了，不能重来一遍。
     * @param scrimFrom 动画起点的遮罩不透明度：与飞出同步淡到 0，界面完全离开时刚好透明。
     * @param shrinkHome 这一次退场是「缩小归位」而不是「飞出屏幕」。由场景在静止时写好
     *   （[PredictiveBackSceneState.sharedHome]），决定走哪一套几何。
     */
    suspend fun playExitAndPop(
        startedFromRest: Boolean,
        scrimFrom: Float,
        shrinkHome: Boolean,
    ) {
        if (shrinkHome) {
            // 缩小归位：手势已经把整层缩到 MIN_SCALE、挪到锚点上了，
            // 这里只负责把「落点进度」走完——两段姿态的衔接由场景的窗口几何完成，
            // 所以不能再动 progress，否则会缩两次。
            animate(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = tween(
                    when {
                        // 手势松手：已经跟着手指走了一段，剩下的路比从静止出发短
                        !startedFromRest -> SHRINK_DURATION
                        // 伸展转场要演三段（新界面缩小 → 交接回入口组件 → 收回长条）
                        state.sharedStretch -> STRETCH_ELEMENT_DURATION
                        else -> SHARED_ELEMENT_DURATION
                    },
                    easing = LinearEasing,
                ),
            ) { value, _ ->
                state.exitFraction = value
                // 遮罩同步退干净：格子从暗到亮，落地时正好是列表本来的亮度
                state.scrimAlpha = scrimFrom * (1f - landingBlend(value))
            }
        } else {
            animate(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = tween(EXIT_DURATION, easing = FastOutLinearInEasing),
            ) { value, _ ->
                state.exitFraction = value
                state.scrimAlpha = scrimFrom * (1f - value)
                // 没有手势进度时补上缩放，动作与手势松手一致
                if (startedFromRest) state.progress = value
            }
        }

        // 用「无动画」出栈：NavDisplay 自己的滑动会和已经播完的飞出动画打架
        popWithoutAnimation = true
        currentOnPop()

        // 复位要等「正在离开的那一层」真的从场景里移除，不能跟出栈挤在同一帧。
        // 出栈只是改了返回栈，NavDisplay 把它从场景里摘掉还要晚几帧（实测约 3 帧）；
        // 提前复位，它就会用「原姿态」再画几帧——也就是退出动画播完后闪一下原界面，
        // 普通飞出和缩小归位都一样。场景会在移除它的同一帧里调用 reset
        // （见 [PredictiveBackScene] 的 content），这里只是等那个信号。
        var waited = 0
        while (state.revealing && waited < MAX_SETTLE_FRAMES) {
            withFrameNanos { }
            waited++
        }
        // 等不到就自己收尾（例如这一层被别处一并移走）：宁可早一点复位，
        // 也不要让状态一直停在「双层 + 已飞出」，那会让下一个界面永远不出现。
        if (state.revealing) state.reset()

        popWithoutAnimation = false
    }

    /**
     * 主动请求「像返回一样」离开。
     *
     * 与 [playExitAndPop] 的区别只在起点：这里没有手势，边缘、锚点、进度都要回到默认值，
     * 和按顶栏返回箭头时走的是同一套默认值（[FALLBACK_EDGE] + 中线锚点）。
     */
    fun requestExit() {
        // 没有上一层可退（栈底）、或者已经在播动画（连点）时忽略
        if (exiting || !currentHasPrevious) return
        exiting = true
        scope.launch {
            // 钉住要动的那一层：出栈后栈顶会换成下一层，靠 contentKey 才不会张冠李戴
            state.transformingKey = state.topContentKey
            state.revealing = true
            state.swipeEdge = FALLBACK_EDGE
            state.pivotYFraction = 0.5f
            state.progress = 0f
            state.exitFraction = 0f
            state.scrimAlpha = scrimAt(0f)
            playExitAndPop(
                startedFromRest = true,
                scrimFrom = scrimAt(0f),
                shrinkHome = state.sharedHome,
            )
            exiting = false
        }
    }

    /**
     * 向下提供的「动画退出」回调。
     *
     * 必须 remember：它经 CompositionLocal 传给下面的界面，每次重组都换新实例会让
     * 读到它的界面（例如身份验证界面）跟着无谓重组。
     */
    val exitAnimated: () -> Unit = remember(scope) { { requestExit() } }

    /** 返回栈里还有上一层、且系统支持预测性返回时才接管 */
    val canAnimate = hasPreviousScreen && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE

    CompositionLocalProvider(LocalAnimatedExit provides exitAnimated) {
        content(sceneStrategy, popWithoutAnimation)
    }

    // 注意：以下回调必须在 content() 之后注册，才能晚于 NavDisplay 的返回回调
    if (dispatcherOwner != null) {
        val callback = remember(dispatcherOwner, view, gestureNav) {
            object : OnBackPressedCallback(false) {

                override fun handleOnBackStarted(backEvent: BackEventCompat) {
                    if (exiting) return
                    if (!currentHasPrevious) return
                    // 让场景变成「双层」：上一层从这里开始进入组合，手势期间一直露在下面。
                    // 同时钉住「这次要动的是哪一层」——场景按 contentKey 认它，不按栈顶。
                    state.transformingKey = state.topContentKey
                    state.revealing = true
                    state.exitFraction = 0f
                    popWithoutAnimation = false
                    updateAnchor(backEvent)
                    state.progress = backEvent.progress
                    state.scrimAlpha = scrimAt(state.progress)
                }

                override fun handleOnBackProgressed(backEvent: BackEventCompat) {
                    if (exiting || !state.revealing) return
                    updateAnchor(backEvent)
                    state.progress = backEvent.progress
                    state.scrimAlpha = scrimAt(state.progress)
                }

                override fun handleOnBackCancelled() {
                    if (exiting || !state.revealing) return
                    val from = state.progress
                    scope.launch {
                        animate(
                            initialValue = from,
                            targetValue = 0f,
                            animationSpec = tween(CANCEL_DURATION, easing = FastOutSlowInEasing),
                        ) { value, _ ->
                            state.progress = value
                            // 回弹时遮罩跟着回到起手的深度，与手势方向严格对应
                            state.scrimAlpha = scrimAt(value)
                        }
                        // 手势取消：场景变回单层，上一层离开组合
                        state.reset()
                    }
                }

                override fun handleOnBackPressed() {
                    if (exiting) return

                    if (!currentHasPrevious) {
                        // 栈底了，交还给系统（退出应用 / 缩回桌面）
                        dispatchToNextCallback()
                        return
                    }

                    if (!state.revealing) {
                        // 不是手势触发的（例如点击顶栏返回箭头、三键导航的返回键）：
                        // 自己播一遍缩放 + 飞出，先让场景变成双层
                        state.transformingKey = state.topContentKey
                        state.revealing = true
                    }

                    if (state.progress < 0.05f) {
                        // 没有进行中的手势（返回箭头 / 三键导航的返回键）：方向与锚点回到默认值。
                        // 必须显式重置，否则会沿用上一次手势残留的边缘，飞出方向会乱跳；
                        // 三键导航下这就是「向右飞出」的唯一来源。
                        state.swipeEdge = FALLBACK_EDGE
                        state.pivotYFraction = 0.5f
                        state.progress = 0f
                        state.exitFraction = 0f
                        state.scrimAlpha = scrimAt(0f)
                    }

                    exiting = true
                    scope.launch {
                        playExitAndPop(
                            startedFromRest = state.progress < 0.05f,
                            scrimFrom = state.scrimAlpha,
                            shrinkHome = state.sharedHome,
                        )
                        exiting = false
                    }
                }

                /** 临时禁用自己的回调，把这次返回交给 NavDisplay / 系统处理 */
                private fun dispatchToNextCallback() {
                    val dispatcher = dispatcherOwner.onBackPressedDispatcher
                    isEnabled = false
                    dispatcher.onBackPressed()
                    // SideEffect 会在下次重组时按 canAnimate 纠正，这里先恢复，避免回调一直卡在禁用状态
                    isEnabled = true
                }

                private fun updateAnchor(backEvent: BackEventCompat) {
                    // 只认「右缘起手」这一个明确信号，其余（左缘、以及三键导航 / 返回键给出的
                    // EDGE_NONE）一律按默认边缘处理（向右飞出）：
                    // 三键导航下系统给不出可靠的手势方向，宁可统一向右，也不要沿用上一次手势残留的方向。
                    state.swipeEdge =
                        if (gestureNav && backEvent.swipeEdge == BackEventCompat.EDGE_RIGHT) {
                            BackEventCompat.EDGE_RIGHT
                        } else {
                            FALLBACK_EDGE
                        }
                    // touchY 只在真实手势里有意义：返回键 / 三键导航给的是 0，
                    // 直接拿来当锚点会让界面朝屏幕最上方收缩，这里跳过、保留原值
                    val height = view.height
                    if (height > 0 && backEvent.touchY > 0f) {
                        state.pivotYFraction = (backEvent.touchY / height).coerceIn(0f, 1f)
                    }
                }
            }
        }

        DisposableEffect(dispatcherOwner, callback) {
            dispatcherOwner.onBackPressedDispatcher.addCallback(dispatcherOwner, callback)
            onDispose { callback.remove() }
        }

        SideEffect { callback.isEnabled = canAnimate }
    }

    // 兜底：上一层已经不在了（例如身份验证成功后由界面自己把栈清掉），
    // 就别再把「露出上一层」的状态留着，否则场景会一直停在双层。
    // 正在播飞出动画时不管——那一次出栈的复位由 playExitAndPop 自己负责。
    LaunchedEffect(hasPreviousScreen) {
        if (!hasPreviousScreen && !exiting) state.reset()
    }

    // 栈变浅之后，把已经离开的层登记的转场丢掉，免得下次入栈到同一个深度时
    // 又读到上一次的落点。
    LaunchedEffect(screenCount) {
        NavTransitions.trimTo(screenCount)
    }
}

/**
 * 顶栏返回箭头应该走的返回方式。
 */
@Composable
fun rememberAnimatedNavigateBack(): () -> Unit {
    val dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    return remember(dispatcher) {
        { dispatcher?.onBackPressed() }
    }
}

/**
 * 「不经过返回、但要让界面带着退出动画离开」时用的回调，例如身份验证成功。
 *
 * 取到后直接调用即可：界面会按与返回完全一致的动画（缩放 → 向对侧飞出 → 遮罩淡出）
 * 离开，动画播完才真正出栈。详见 [LocalAnimatedExit]。
 */
@Composable
fun rememberAnimatedExit(): () -> Unit = LocalAnimatedExit.current

/**
 * 是否处于手势导航模式。
 *
 * `navigation_mode` 是系统级的导航方式配置：0 = 三键、1 = 双键、2 = 手势。
 */
private fun Context.usesGestureNavigation(): Boolean {
    val mode = try {
        Settings.Secure.getInt(contentResolver, "navigation_mode")
    } catch (_: Settings.SettingNotFoundException) {
        return true
    }
    return mode >= 2
}
