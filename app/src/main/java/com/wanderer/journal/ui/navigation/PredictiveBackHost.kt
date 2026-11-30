package com.wanderer.journal.ui.navigation

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.os.Build
import androidx.activity.BackEventCompat
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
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
 * 效果：
 * 1. 从一侧边缘触发返回手势时，当前界面以**对侧边缘 + 手指所在 Y 坐标**为锚点线性缩小、
 *    带上 [Radius.XLarge] 的圆角，露出下一层的界面；
 * 2. 手指上下移动时锚点跟随手指，缩小的界面呈现出跟随手指 Y 轴的观感；
 * 3. 松手返回时，缩小的界面从手指的对侧快速平移飞出，随后完成返回；
 * 4. 点击顶栏返回箭头同样会播放飞出动画（顶栏回调应使用 [rememberAnimatedNavigateBack]）。
 *
 * 实现要点：
 * - 手势必须自己接管（[OnBackPressedCallback]）才能拿到 `touchY`，
 *   `PredictiveBackHandler` 只暴露 progress，无法实现锚点跟随；
 * - 回调注册在 `content()`（即 NavHost 与各目的地）**之后**：返回回调按照注册顺序后进先出，
 *   我们的回调注册得最晚，因此会先于 NavHost 自带的手势处理收到事件，终于能自己驱动动画；
 * - 缩放作用在包含 NavHost 的图层上，锚点由 `TransformOrigin` 提供，
 *   圆角必须用 `clip` 加在缩放图层**内部**，才能跟着界面一起缩放；
 * - 上一级界面用快照绘制在底层（见 [PredictiveBackSnapshots]）。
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

    /** 缩小进度，0 = 原样，1 = 缩小到 [MIN_SCALE]，圆角大小同样跟随该进度 */
    var progress by remember { mutableFloatStateOf(0f) }

    /** 飞出进度，0 = 原位，1 = 完全移出屏幕 */
    var exitFraction by remember { mutableFloatStateOf(0f) }

    /** 锚点 Y 在内容高度中的比例（跟随手指） */
    var pivotYFraction by remember { mutableFloatStateOf(0.5f) }

    /** 手势起始边缘，决定锚点与飞出方向 */
    var swipeEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }

    /** 底层要显示的上一级界面快照 */
    var background by remember { mutableStateOf<Bitmap?>(null) }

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
        // 底层：上一级界面
        background?.let {
            Image(
                bitmap = it.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize(),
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
        val callback = remember(dispatcherOwner, navController, view) {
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
                }

                override fun handleOnBackProgressed(backEvent: BackEventCompat) {
                    if (exiting || background == null) return
                    updateAnchor(backEvent)
                    progress = backEvent.progress
                }

                override fun handleOnBackCancelled() {
                    if (exiting || background == null) return
                    val from = progress
                    scope.launch {
                        animate(
                            initialValue = from,
                            targetValue = 0f,
                            animationSpec = tween(CANCEL_DURATION, easing = FastOutSlowInEasing),
                        ) { value, _ -> progress = value }
                        background = null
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
                        swipeEdge = BackEventCompat.EDGE_LEFT
                        pivotYFraction = 0.5f
                        progress = 0f
                        exitFraction = 0f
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
                 */
                private suspend fun playExitAndPop() {
                    val startedFromRest = progress < 0.05f
                    animate(
                        initialValue = 0f,
                        targetValue = 1f,
                        animationSpec = tween(EXIT_DURATION, easing = FastOutLinearInEasing),
                    ) { value, _ ->
                        exitFraction = value
                        // 点返回箭头时没有手势进度，这里补上缩放，动作与手势松手一致
                        if (startedFromRest) progress = value
                    }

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
                    swipeEdge = backEvent.swipeEdge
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

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
