package com.wanderer.journal.ui.navigation

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.os.Build
import android.provider.Settings
import androidx.activity.BackEventCompat
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraph
import androidx.navigation.NavHostController
import com.wanderer.journal.auxiliary.classes.Radius
import kotlinx.coroutines.launch

/** 手势进行到底时，当前界面最多缩小到多少 */
private const val MIN_SCALE = 0.85f

/** 松手后平移飞出的时长 */
private const val EXIT_DURATION = 100

/** 取消手势时回弹的时长 */
private const val CANCEL_DURATION = 220

/**
 * 上一级界面遮罩的初始不透明度（手势刚开始时最深）。
 *
 * 遮罩由两段组成（见 [scrimAt] 与 [PredictiveBackHost] 里的飞出动画）：
 * 手势阶段从 [BACKGROUND_SCRIM_ALPHA] 缓降到一半，松手飞出阶段再平滑淡到完全透明。
 * 觉得太深/太浅就调这里。
 */
private const val BACKGROUND_SCRIM_ALPHA = 0.8f

/**
 * 手势阶段（progress 0 → 1）遮罩应有的不透明度：从 [BACKGROUND_SCRIM_ALPHA] 缓降到它的一半。
 *
 * 只降一半是有意为之：手指抬起后 progress 就不动了，剩下的那一半交给飞出动画淡掉，
 * 才不会出现「飞出结束时遮罩还挂着、快照换成真实界面的瞬间跳亮」。
 */
private fun scrimAt(progress: Float) = BACKGROUND_SCRIM_ALPHA * (1f - progress * 0.5f)

/**
 * 没有手势方向信息时使用的边缘。
 *
 * 取 [BackEventCompat.EDGE_LEFT]，即以**右边缘**为锚点缩小、向**右**飞出，
 * 这样锚点、露出侧与飞出方向自洽（露出在左、向右退场），
 * 也符合系统「返回 = 界面向右退场」的默认约定。
 *
 * 会走到这里的情况：点击顶栏返回箭头、**三键导航的返回键**、
 * 以及上一次手势被取消后残留的方向。
 */
private const val FALLBACK_EDGE = BackEventCompat.EDGE_LEFT

/**
 * 飞出动画结束后，等 NavHost 把上一级界面真正画出来的帧数。
 *
 * [NavController.popBackStack] 会立刻更新返回栈，但 NavHost 要到下一帧才重组并绘制新界面。
 * 这段时间里必须让旧界面继续停在屏幕外、底层继续显示上一级快照，
 * 否则会有一帧（甚至一整个卡顿窗口）把旧界面按原始尺寸画出来，也就是闪帧。
 */
private const val SETTLE_FRAMES = 3

/**
 * 全局的 Compose 预测性返回动画容器。
 *
 * **当前状态：已临时禁用（未接入导航）。**
 * 应用已迁移到 Navigation 3，返回栈不再由 `NavHostController` 驱动，
 * 本容器读 `navController.currentBackStack` 的写法与 Navigation 3 不兼容，
 * 因此 [MainActivity] 里不再包裹它，系统返回键/手势直接交给 `NavDisplay` 处理。
 * 之后要恢复动画，需要改成订阅 `NavBackStack`（`List<NavKey>`）并用
 * `NavDisplay` 的 `predictivePopTransitionSpec` / `NavigationEventState` 重做手势驱动。
 *
 * 效果：
 * 1. 从一侧边缘触发返回手势时，当前界面以**对侧边缘 + 手指所在 Y 坐标**为锚点线性缩小、
 *    带上 [Radius.XLarge] 的圆角，露出下一层的界面；
 * 2. 手指上下移动时锚点跟随手指，缩小的界面呈现出跟随手指 Y 轴的观感；
 * 3. 松手返回时，缩小的界面向手势的另一侧快速平移飞出，随后完成返回；
 * 4. 露出的上一级界面盖着一层黑色遮罩：手势阶段随返回进度变淡，
 *    松手飞出时继续平滑淡到完全透明，上一级界面是「慢慢变亮」的；
 * 5. 点击顶栏返回箭头同样会播放飞出动画（顶栏回调应使用 [rememberAnimatedNavigateBack]）。
 *
 * 飞出方向：
 * - 有真实手势时跟随手势边缘：左缘起手向右飞出，右缘起手向左飞出；
 * - 没有手势方向信息时（返回箭头、**三键导航的返回键**）统一按 [FALLBACK_EDGE] 处理，即向右飞出。
 *   三键导航下系统给不出可靠的边缘值，必须显式指定，否则会沿用上一次手势残留的方向，
 *   出现「三键返回向左飞」的突兀效果。
 *
 * 实现要点：
 * - 手势必须自己接管（[OnBackPressedCallback]）才能拿到 `touchY`，
 *   `PredictiveBackHandler` 只暴露 progress，无法实现锚点跟随；
 * - 回调注册在 `content()`（即 NavHost 与各目的地）**之后**：返回回调按照注册顺序后进先出，
 *   我们的回调注册得最晚，因此会先于 NavHost 自带的手势处理收到事件，终于能自己驱动动画；
 * - 缩放作用在包含 NavHost 的图层上，锚点由 `TransformOrigin` 提供，
 *   圆角必须用 `clip` 加在缩放图层**内部**，才能跟着界面一起缩放；
 * - 上一级界面用快照绘制在底层（见 [PredictiveBackSnapshots]），
 *   遮罩的透明度用 `graphicsLayer` 的 alpha 驱动，每帧只重绘、不触发重组。
 *
 * 只有当「存在上一层界面」且「拿到了它的快照」时才会接管手势，
 * 否则交给 Navigation / 系统自己处理（栈底时即系统的「缩回桌面」动画）。
 *
 * 注意：因为本容器在返回回调栈中优先级最高，若以后某个界面需要用 `BackHandler`
 * 拦截返回（例如退出多选），该拦截会被本容器抢先处理，届时需要把这部分界面
 * 排除在接管范围之外（例如让它自己再注册一个更晚的回调，或给本容器加开关）。
 */
@SuppressLint("RestrictedApi")
@Composable
fun PredictiveBackHost(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    val dispatcherOwner = LocalOnBackPressedDispatcherOwner.current
    val scope = rememberCoroutineScope()

    /** 是否手势导航；三键导航下没有可靠的手势方向，飞出方向一律走 [FALLBACK_EDGE] */
    val gestureNav = remember(view) { view.context.usesGestureNavigation() }

    /** 缩小进度，0 = 原样，1 = 缩小到 [MIN_SCALE]，圆角大小同样跟随该进度 */
    var progress by remember { mutableFloatStateOf(0f) }

    /** 飞出进度，0 = 原位，1 = 完全移出屏幕 */
    var exitFraction by remember { mutableFloatStateOf(0f) }

    /** 锚点 Y 在内容高度中的比例（跟随手指） */
    var pivotYFraction by remember { mutableFloatStateOf(0.5f) }

    /** 手势起始边缘，决定锚点与飞出方向 */
    var swipeEdge by remember { mutableIntStateOf(FALLBACK_EDGE) }

    /** 底层要显示的上一级界面快照 */
    var background by remember { mutableStateOf<Bitmap?>(null) }

    /**
     * 上一级界面黑色遮罩的不透明度。
     *
     * 不能直接用 `BACKGROUND_SCRIM_ALPHA * (1 - progress)` 现算：progress 只反映「手势进度」，
     * 而手指松手后 progress 可能停在 0.2~0.8 的中间值不再变化，此时若再按 progress 取值，
     * 遮罩就会一直停在半透明，直到飞出结束、快照被真实界面替换的瞬间**突兀地亮一下**。
     * 所以这里用独立状态：手势阶段跟随 progress，飞出阶段与 [exitFraction] 一起渐变到 0。
     */
    var scrimAlpha by remember { mutableFloatStateOf(0f) }

    /** 是否正在播放飞出动画，避免连点返回时重复触发 */
    var exiting by remember { mutableStateOf(false) }

    // 注意：previousBackStackEntry 不是 Compose 状态，必须从 currentBackStack 这个 StateFlow 读，
    // 否则导航后不会重组，回调会一直处于禁用状态
    val backStack by navController.currentBackStack.collectAsStateWithLifecycle()
    val previousEntryId = remember(backStack) { backStack.previousDestinationId() }
    val canAnimate = previousEntryId != null &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            PredictiveBackSnapshots.contains(previousEntryId)

    // 离开某个目的地时抓取它的快照，键为该目的地的 id
    DisposableEffect(navController, view) {
        val window = view.context.findActivity()?.window
        var visibleEntryId = navController.currentBackStackEntry?.id
        val listener = NavController.OnDestinationChangedListener { controller, _, _ ->
            val currentId = controller.currentBackStackEntry?.id
            val leavingId = visibleEntryId
            visibleEntryId = currentId

            val stackIds = controller.currentBackStack.value.mapTo(mutableSetOf()) { it.id }
            PredictiveBackSnapshots.retain(stackIds)

            // 只在「前进」时抓取：离开的界面仍在返回栈里，之后才会作为上一层被露出
            if (window != null && leavingId != null && leavingId != currentId &&
                leavingId in stackIds && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
            ) {
                PredictiveBackSnapshots.capture(window) { bitmap ->
                    PredictiveBackSnapshots.put(leavingId, bitmap)
                }
            }
        }
        navController.addOnDestinationChangedListener(listener)
        onDispose { navController.removeOnDestinationChangedListener(listener) }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // 底层：上一级界面快照 + 随返回进度褪去的黑色遮罩
        background?.let { snapshot ->
            Image(
                bitmap = snapshot.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize(),
            )
            // 遮罩透明度在绘制阶段读取，每帧只重绘、不触发重组。
            // 手势阶段由 progress 驱动（0.5 → 0.25），飞出阶段由飞出进度平滑淡到 0，
            // 这样上一级界面是「慢慢变亮」，而不是飞出结束时一下子跳亮
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = scrimAlpha }
                    .background(Color.Black)
            )
        }

        // 当前界面：按手势进度缩小、松手后飞出
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val scale = 1f - progress * (1f - MIN_SCALE)
                    scaleX = scale
                    scaleY = scale
                    translationX = if (swipeEdge == BackEventCompat.EDGE_LEFT) {
                        exitFraction * size.width
                    } else {
                        -exitFraction * size.width
                    }
                    // 锚点：手势起始的对侧边缘 + 手指所在的 Y
                    transformOrigin = TransformOrigin(
                        if (swipeEdge == BackEventCompat.EDGE_LEFT) 1f else 0f,
                        pivotYFraction,
                    )
                }
                // 圆角半径随进度从 0 长到 Radius.XLarge：静止时仍是直角（不会裁掉屏幕四角），
                // 缩小后才出现圆角，并且和界面一起缩放
                .clip(
                    RoundedCornerShape(
                        Radius.XLarge * if (progress > 0) 1 else 0
                    )
                )
        ) {
            content()
        }
    }

    // 注意：以下回调必须在 content() 之后注册，才能晚于 NavHost 的返回回调
    if (dispatcherOwner != null) {
        val callback = remember(dispatcherOwner, navController, view, gestureNav) {
            object : OnBackPressedCallback(false) {

                override fun handleOnBackStarted(backEvent: BackEventCompat) {
                    if (exiting) return
                    val snapshot = navController.currentBackStack.value
                        .previousDestinationId()
                        ?.let { PredictiveBackSnapshots.get(it) }
                    if (snapshot == null) {
                        // 拿不到快照（例如返回栈被恢复成二级页），退化为无动画返回
                        background = null
                        return
                    }
                    background = snapshot
                    exitFraction = 0f
                    updateAnchor(backEvent)
                    progress = backEvent.progress
                    scrimAlpha = scrimAt(progress)
                }

                override fun handleOnBackProgressed(backEvent: BackEventCompat) {
                    if (exiting || background == null) return
                    updateAnchor(backEvent)
                    progress = backEvent.progress
                    scrimAlpha = scrimAt(progress)
                }

                override fun handleOnBackCancelled() {
                    if (exiting || background == null) return
                    val from = progress
                    scope.launch {
                        animate(
                            initialValue = from,
                            targetValue = 0f,
                            animationSpec = tween(CANCEL_DURATION, easing = FastOutSlowInEasing),
                        ) { value, _ ->
                            progress = value
                            // 回弹时遮罩跟着回到起手的深度，与手势方向严格对应
                            scrimAlpha = scrimAt(value)
                        }
                        background = null
                        scrimAlpha = 0f
                    }
                }

                override fun handleOnBackPressed() {
                    if (exiting) return

                    if (background == null) {
                        // 不是手势触发的（例如点击顶栏返回箭头）：现取一份上一级快照自己播动画
                        val snapshot = navController.currentBackStack.value
                            .previousDestinationId()
                            ?.let { PredictiveBackSnapshots.get(it) }
                        if (snapshot == null) {
                            // 没有快照就没法播放动画，交还给 NavHost / 系统
                            dispatchToNextCallback()
                            return
                        }
                        background = snapshot
                    }

                    if (progress < 0.05f) {
                        // 没有进行中的手势（返回箭头 / 三键导航的返回键）：方向与锚点回到默认值。
                        // 必须显式重置，否则会沿用上一次手势残留的边缘，飞出方向会乱跳；
                        // 三键导航下这就是「向右飞出」的唯一来源。
                        swipeEdge = FALLBACK_EDGE
                        pivotYFraction = 0.5f
                        progress = 0f
                        exitFraction = 0f
                        scrimAlpha = scrimAt(0f)
                    }

                    exiting = true
                    scope.launch {
                        playExitAndPop()
                        exiting = false
                    }
                }

                /**
                 * 播放飞出动画，并把返回栈切到上一级。
                 *
                 * 顺序很关键：**先飞出 → 再 pop → 等新界面画出来 → 最后复位**。
                 * 若先复位再 pop，复位当帧旧界面已经回到原始尺寸、而 NavHost 还没重组，
                 * 屏幕上就会闪一下旧界面；pop 后新界面的重组越慢，这一帧停留得越久，闪得越明显。
                 *
                 * 遮罩也在这段动画里从当前值平滑淡到 0：手势松手后 progress 不再变化，
                 * 只靠 progress 驱动的遮罩会一直挂在那里，直到快照换成真实界面时突然跳亮。
                 */
                private suspend fun playExitAndPop() {
                    val startedFromRest = progress < 0.05f
                    val scrimFrom = scrimAlpha
                    animate(
                        initialValue = 0f,
                        targetValue = 1f,
                        animationSpec = tween(EXIT_DURATION, easing = FastOutLinearInEasing),
                    ) { value, _ ->
                        exitFraction = value
                        // 与飞出同步线性淡出，界面完全移出屏幕时遮罩刚好为 0
                        scrimAlpha = scrimFrom * (1f - value)
                        // 点返回箭头时没有手势进度，这里补上缩放，动作与手势松手一致
                        if (startedFromRest) progress = value
                    }
                    scrimAlpha = 0f

                    // 此刻旧界面已经完全移出屏幕、底层是上一级快照，切返回栈看不到任何变化
                    val popped = navController.popBackStack()
                    if (!popped) {
                        resetNow()
                        return
                    }

                    // 等 NavHost 组合并绘制出上一级界面：这几帧里旧界面一直停在屏幕外，
                    // 屏幕上只有上一级快照，所以不会出现「旧界面按原始尺寸闪一下」
                    repeat(SETTLE_FRAMES) { withFrameNanos { } }
                    resetNow()
                }

                /** 一次性复位：所有写入都在同一帧内完成，保证这一帧画出来的就是上一级界面 */
                private fun resetNow() {
                    exitFraction = 0f
                    progress = 0f
                    scrimAlpha = 0f
                    background = null
                }

                /** 临时禁用自己的回调，把这次返回交给 NavHost / 系统处理 */
                private fun dispatchToNextCallback() {
                    val dispatcher = dispatcherOwner.onBackPressedDispatcher
                    isEnabled = false
                    dispatcher.onBackPressed()
                    // SideEffect 会在下次重组时按 canAnimate 纠正，这里先恢复，避免回调一直卡在禁用状态
                    isEnabled = true
                }

                private fun updateAnchor(backEvent: BackEventCompat) {
                    // 三键导航下系统给不出可靠的手势方向，统一按默认边缘（向右飞出）处理
                    swipeEdge = if (gestureNav) backEvent.swipeEdge else FALLBACK_EDGE
                    val height = view.height
                    if (height > 0) {
                        pivotYFraction = (backEvent.touchY / height).coerceIn(0f, 1f)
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
}

/**
 * 顶栏返回箭头应该走的返回方式。
 *
 * 直接调用 `navController.popBackStack()` 会绕过返回分发器，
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
 * 返回栈中「当前界面下面那一层」目的地的 id。
 *
 * [NavController.currentBackStack] 里还包含 NavGraph 自身的条目，必须过滤掉，
 * 否则栈底界面也会被当成有上一层。
 */
private fun List<NavBackStackEntry>.previousDestinationId(): String? {
    val destinations = filter { it.destination !is NavGraph }
    return if (destinations.size >= 2) destinations[destinations.size - 2].id else null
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

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
