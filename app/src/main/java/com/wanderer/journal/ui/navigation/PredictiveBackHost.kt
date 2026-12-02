package com.wanderer.journal.ui.navigation

import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.activity.BackEventCompat
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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

/** 手势取消时回弹的时长 */
private const val CANCEL_DURATION = 220

/**
 * 出栈时等 NavDisplay 把这层场景切换干净的帧数。
 *
 * 出栈后旧场景还会在 `AnimatedContent` 里被短暂保留（它已经被
 * [PredictiveBackSceneState.exitFraction] 顶到屏幕外，看不到），留几帧再让
 * `popWithoutAnimation` 复原，避免下一帧又有过渡时读到的还是旧值。
 */
private const val SETTLE_FRAMES = 2

/**
 * 全局的 Compose 预测性返回动画控制器（Navigation 3）。
 *
 * 效果：
 * 1. 从一侧边缘触发返回手势时，当前界面以**对侧边缘 + 手指所在 Y 坐标**为锚点线性缩小、
 *    带上 [com.wanderer.journal.auxiliary.classes.Radius.XLarge] 的圆角，露出上一级界面；
 * 2. 手指上下移动时锚点跟随手指，缩小的界面呈现出跟随手指 Y 轴的观感；
 * 3. 松手返回时，缩小的界面向手势的另一侧快速平移飞出，随后完成返回；
 * 4. 露出的上一级界面盖着一层黑色遮罩：手势阶段随返回进度变淡，
 *    松手飞出时继续平滑淡到完全透明，上一级界面是「慢慢变亮」的；
 * 5. 点击顶栏返回箭头同样会播放飞出动画（顶栏回调应使用 [rememberAnimatedNavigateBack]）。
 *
 * ### 露出的上一级界面从哪来
 *
 * 不是截图，也不是本容器自己组合出来的——是 `NavDisplay` 自己画的。
 * 本容器只提供一份 [SceneStrategy]（通过 `content` 的第一个参数交出去），让
 * [PredictiveBackSceneStrategy] 在手势进行时把「上一层 + 当前层」放进**同一个** [Scene]。
 * 于是上一级界面走的是 Nav3 正常的渲染路径：同一套 `NavEntryDecorator`、
 * 同一份 SaveableStateHolder / ViewModelStore，滚动位置、输入框内容、ViewModel 数据
 * 都与离开时一致；出栈时它又被同一个 `movableContentOf` 槽位搬到新的单层场景里，
 * 既不重复组合、也不重新重组，所以不会闪、不会空。
 *
 * 之所以要自己接管手势（[OnBackPressedCallback]）：Nav3 自带的预测性返回只把 progress
 * 交给 `ContentTransform` / `EnterTransition`，做不出「锚点跟随手指」这种逐帧的
 * `graphicsLayer` 变换，也拿不到 `touchY`。
 *
 * 接管顺序：`NavDisplay` 内部用 `NavigationBackHandler` 注册返回处理，两者在
 * `OnBackPressedDispatcher`（activity 1.13 起它本身就是一个 `NavigationEventDispatcher`）
 * 里是同一个调度队列，按注册顺序**后进先出**。本容器的回调注册在 [content] **之后**，
 * 所以会先于 `NavDisplay` 收到事件、自己驱动动画；`NavDisplay` 那边收不到手势，
 * 也就不会再播一遍它自己的预测性返回。
 *
 * 飞出方向：
 * - 有真实手势时跟随手势边缘：左缘起手向右飞出，右缘起手向左飞出；
 * - 没有手势方向信息时（返回箭头、**三键导航的返回键**）统一按 [FALLBACK_EDGE] 处理，即向右飞出。
 *   三键导航下系统给不出可靠的边缘值，必须显式指定，否则会沿用上一次手势残留的方向。
 *
 * 只有当返回栈里还有上一层时才会接管手势，否则交给 `NavDisplay` / 系统自己处理
 * （栈底时即系统的「缩回桌面」动画）。
 *
 * @param screenCount 返回栈的深度。等于 1 表示当前已经是栈底：此时不接管返回，交给系统。
 *   上一级界面本身不需要传进来——场景策略拿到的正是 `NavDisplay` 那份已经套好装饰器的
 *   entries 列表，上一层直接从那里面取。深度变化也用来判断这次栈变化是入栈还是出栈
 *   （入栈时当前层要从右侧滑入，而这层动画现在由场景自己驱动）。
 * @param onPop 出栈一步（不带任何动画）
 * @param content 应用内容；第一个参数是必须传给 `NavDisplay` 的 `sceneStrategy`，
 *   第二个参数 `popWithoutAnimation` 为 true 表示这次出栈的过渡动画已经由本容器播完，
 *   `NavDisplay` 的 `popTransitionSpec` 必须瞬时完成。
 *
 * 注意：因为本容器在返回回调栈中优先级最高，若以后某个界面需要用 `BackHandler`
 * 拦截返回（例如退出多选），该拦截会被本容器抢先处理，届时需要把这部分界面
 * 排除在接管范围之外（例如让它自己再注册一个更晚的回调，或给本容器加开关）。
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
     *
     * 取成状态并在每次回到前台时重读：导航方式可以在系统设置里随时切换，
     * 而 `remember(view)` 只在 View 换掉（Activity 重建）时才重算，
     * 切换后不重建的情况下会一直沿用旧值，导致右缘起手的方向判断失效。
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
     *
     * 上一层现在一直待在场景里，所以入栈不能再用 `AnimatedContent` 平移整个场景
     * （那样上一层会跟着从右边滑进来）。改由场景自己把当前层从右侧滑入，
     * 这里只负责告诉它「这一层是刚入栈的」。
     *
     * 用「上一帧的深度」比较，故意让它滞后一帧：栈刚变的那一帧读到的是变化**前**的深度，
     * 正好就是判断入栈需要的值；`SideEffect` 在组合结束后再把它追上，
     * 之后场景若因为手势重算，`pushed()` 就是 false，不会重播入栈动画。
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

    /** 返回栈里还有上一层、且系统支持预测性返回时才接管 */
    val canAnimate = hasPreviousScreen && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE

    content(sceneStrategy, popWithoutAnimation)

    // 注意：以下回调必须在 content() 之后注册，才能晚于 NavDisplay 的返回回调
    if (dispatcherOwner != null) {
        val callback = remember(dispatcherOwner, view, gestureNav) {
            object : OnBackPressedCallback(false) {

                override fun handleOnBackStarted(backEvent: BackEventCompat) {
                    if (exiting) return
                    if (!currentHasPrevious) return
                    // 让场景变成「双层」：上一层从这里开始进入组合，手势期间一直露在下面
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
                        playExitAndPop()
                        exiting = false
                    }
                }

                /**
                 * 播放飞出动画，并把返回栈退一步。
                 *
                 * 顺序很关键：**先飞出 → 停住（停在屏外）→ 把场景塌回单层 → 出栈**。
                 *
                 * 其中「停住」这一步是修「退出界面闪帧」的关键：场景的 key 虽然是常量（见
                 * [PredictiveBackScene]），但「状态复位」和「出栈生效」并不在同一个绘制帧里——
                 * 只要哪一帧先读到复位后的状态、却还挂着上一层界面，
                 * [PredictiveBackSceneState.progress] / [PredictiveBackSceneState.exitFraction]
                 * 变成 0 就会把刚刚飞出去的界面**重新画回屏幕正中央**，于是看到一次闪帧。
                 * 所以这里把 `exitFraction` 固定为 1（永久停在屏外），
                 * 复位推迟到下一次手势开始时再做（那时屏幕上已经没有它了）。
                 *
                 * `revealing` 则要在出栈**之前**清掉：清掉之后场景立刻塌回单层，
                 * 出栈后新场景创建时 `transforming` 就是 false，新接手的界面不会再被
                 * 上一次手势残留的缩放 / 位移作用到（三级栈返回时尤其明显）。
                 *
                 * 遮罩在这段动画里从当前值平滑淡到 0：手势松手后 progress 不再变化，
                 * 只靠 progress 驱动的遮罩会一直挂在那里，直到动画结束时突然跳亮。
                 */
                private suspend fun playExitAndPop() {
                    val startedFromRest = state.progress < 0.05f
                    val scrimFrom = state.scrimAlpha
                    animate(
                        initialValue = 0f,
                        targetValue = 1f,
                        animationSpec = tween(EXIT_DURATION, easing = FastOutLinearInEasing),
                    ) { value, _ ->
                        state.exitFraction = value
                        // 与飞出同步线性淡出，界面完全移出屏幕时遮罩刚好为 0
                        state.scrimAlpha = scrimFrom * (1f - value)
                        // 点返回箭头时没有手势进度，这里补上缩放，动作与手势松手一致
                        if (startedFromRest) state.progress = value
                    }

                    // 界面已经完全移出屏幕。永久停在屏外 + 场景塌回单层，然后出栈。
                    state.scrimAlpha = 0f
                    state.progress = 0f
                    state.exitFraction = 1f
                    state.revealing = false

                    // 用「无动画」出栈：NavDisplay 自己的滑动会和已经播完的飞出动画打架
                    popWithoutAnimation = true
                    currentOnPop()

                    // 等 NavDisplay 把这层场景切换干净，再放开 popWithoutAnimation
                    repeat(SETTLE_FRAMES) { withFrameNanos { } }
                    popWithoutAnimation = false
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
}

/**
 * 顶栏返回箭头应该走的返回方式。
 *
 * 直接改返回栈（`backStack.removeLast()`）会绕过返回分发器，
 * [PredictiveBackHost] 完全没有机会播放动画，界面就会「瞬间切换」。
 */
@Composable
fun rememberAnimatedNavigateBack(): () -> Unit {
    val dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    return remember(dispatcher) {
        { dispatcher?.onBackPressed() }
    }
}

/**
 * 是否处于手势导航模式。
 *
 * `navigation_mode` 是系统级的导航方式配置：0 = 三键、1 = 双键、2 = 手势。
 * 读不到（定制 ROM 抹掉了这个键）时按手势导航处理，保持跟随手势方向的原有行为。
 */
private fun Context.usesGestureNavigation(): Boolean {
    val mode = try {
        Settings.Secure.getInt(contentResolver, "navigation_mode")
    } catch (_: Settings.SettingNotFoundException) {
        return true
    }
    return mode >= 2
}
