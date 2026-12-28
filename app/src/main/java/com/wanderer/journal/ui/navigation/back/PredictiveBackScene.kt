package com.wanderer.journal.ui.navigation.back

import androidx.activity.BackEventCompat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.rememberLifecycleOwner
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope
import com.wanderer.journal.auxiliary.classes.Radius
import com.wanderer.journal.ui.navigation.LocalOutgoingTransition
import com.wanderer.journal.ui.navigation.LocalSharedElementTransition
import com.wanderer.journal.ui.navigation.SHARED_ELEMENT_DURATION
import com.wanderer.journal.ui.navigation.SharedElementTarget
import com.wanderer.journal.ui.navigation.SharedElementTransition
import kotlin.math.PI
import kotlin.math.sin

/**
 * 当前这一层是否仍处于入栈转场动画中。
 *
 * 界面可以借此把耗时的内容渲染推迟到转场动画结束之后，
 * 避免重内容组合阻塞转场动画的每一帧。
 */
internal val LocalScreenEntering = compositionLocalOf { false }

/** 入栈时当前层从右侧滑入的时长 */
internal const val PUSH_DURATION = 250

/**
 * 入栈时旧界面同时向左让出的距离（占屏宽的比例）。
 */
private const val PUSH_OUT_SCREEN_FRACTION = 1f / 3f

/** 手势进行到底时，当前界面最多缩小到多少 */
internal const val MIN_SCALE = 0.85f

/**
 * 上一级界面遮罩的初始不透明度（手势刚开始时最暗）。
 */
internal const val BACKGROUND_SCRIM_ALPHA = 0.8f

/**
 * 没有手势方向信息时使用的边缘。
 */
internal const val FALLBACK_EDGE = BackEventCompat.EDGE_LEFT

/**
 * 手势阶段（progress 0 → 1）遮罩应有的不透明度：从 [BACKGROUND_SCRIM_ALPHA] 缓降到它的一半。
 */
internal fun scrimAt(progress: Float) = BACKGROUND_SCRIM_ALPHA * (1f - progress * 0.5f)

/**
 * 归位进度（`0 = 还在原位`，`1 = 已经落到格子上`）的时间曲线。
 *
 * 退场动画本身是「越走越快」的（原本朝屏幕外飞出去，加速才利落），而「归位」要的是
 * 减速落地，否则最后十几毫秒会「啪」地被吸进格子里。这里补一条 easeOut（抛物线）。
 */
internal fun landingBlend(exitFraction: Float): Float {
    val remaining = 1f - exitFraction.coerceIn(0f, 1f)
    return 1f - remaining * remaining
}

/** 界面开始缩小后加在四角的圆角，跟着界面一起缩放 */
private val RevealCornerShape = RoundedCornerShape(Radius.XLarge)

/**
 * 回退时始终显示真实的上一级。固定场景 key，按 contentKey 保留仍在场景里的页面。
 * 始终只组合最后两层，手势进度变化无需重新创建场景。
 */
internal class PredictiveBackSceneStrategy<T : Any>(
    private val state: PredictiveBackSceneState,
    private val pushed: Boolean,
    private val transition: SharedElementTransition?,
    private val origin: SharedElementTarget?,
) : SceneStrategy<T> {
    override fun SceneStrategyScope<T>.calculateScene(entries: List<NavEntry<T>>): Scene<T> {
        val entering = pushed && entries.size >= 2
        return PredictiveBackScene(
            entries = entries.takeLast(2),
            state = state,
            enterKey = if (entering) entries.last().contentKey else null,
            transition = transition,
            origin = if (entering) origin else null,
        )
    }
}

internal data class PredictiveBackScene<T : Any>(
    override val entries: List<NavEntry<T>>,
    private val state: PredictiveBackSceneState,
    private val enterKey: Any?,
    private val transition: SharedElementTransition?,
    private val origin: SharedElementTarget?,
) : Scene<T> {
    override val key: Any = "predictive-back"

    // 禁用 NavDisplay 内建返回处理，各系统版本都由 Host 接管普通页面的返回。
    override val previousEntries: List<NavEntry<T>> = emptyList()

    override val content: @Composable () -> Unit = {
        // 出栈后等旧层离开组合再复位，避免最后一帧恢复原姿态而闪烁。
        SideEffect {
            if (state.settling && entries.none { it.contentKey == state.transformingKey }) {
                state.reset()
            }
        }

        // 两层直接在 graphicsLayer 读取同一份进度，无需为每层再启动收集协程。
        val enter = remember(enterKey) { Animatable(if (enterKey == null) 1f else 0f) }
        var entering by remember(enter) { mutableStateOf(enterKey != null) }
        val revealing = state.revealing
        if (entering) {
            LaunchedEffect(enter, revealing) {
                if (revealing) {
                    // 入场期间立即返回，交还图层变换给手势，避免两段位移叠加。
                    enter.snapTo(1f)
                } else {
                    enter.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            if (origin != null) SHARED_ELEMENT_DURATION else PUSH_DURATION,
                            easing = FastOutSlowInEasing,
                        ),
                    )
                }
                entering = false
            }
        }

        Box(Modifier.fillMaxSize().clipToBounds()) {
            entries.forEachIndexed { index, entry ->
                key(entry.contentKey) {
                    val isTop = index == entries.lastIndex
                    EntryLayer(
                        entry = entry,
                        isTop = isTop,
                        entering = entering && !revealing,
                        revealing = revealing,
                        enterProgress = { enter.value },
                        state = state,
                        transition = transition,
                        origin = origin,
                    )
                }
            }
        }
    }
}

/** 静止时保留布局和滚动位置，暂停隐藏页面的生命周期感知收集。 */
internal fun layerLifecycle(isTop: Boolean, visible: Boolean): Lifecycle.State = when {
    isTop -> Lifecycle.State.RESUMED
    visible -> Lifecycle.State.STARTED
    else -> Lifecycle.State.CREATED
}

@Composable
private fun <T : Any> EntryLayer(
    entry: NavEntry<T>,
    isTop: Boolean,
    entering: Boolean,
    revealing: Boolean,
    enterProgress: () -> Float,
    state: PredictiveBackSceneState,
    transition: SharedElementTransition?,
    origin: SharedElementTarget?,
) {
    val visible = isTop || entering || revealing
    val owner = rememberLifecycleOwner(maxLifecycle = layerLifecycle(isTop, visible))
    var layerOrigin by remember { mutableStateOf(Offset.Zero) }
    val geometry = remember { SharedLayerGeometry() }
    val contentKey = entry.contentKey

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (isTop && transition != null) {
                    Modifier.onGloballyPositioned { layerOrigin = it.positionInRoot() }
                } else Modifier
            )
            .drawWithContent {
                // 在绘制阶段直接响应首个手势事件，不必等生命周期调整完成。
                if (isTop || entering || state.revealing) drawContent()
            }
            .graphicsLayer {
                transformOrigin = TransformOrigin.Center
                scaleX = 1f
                scaleY = 1f
                translationX = 0f
                translationY = 0f
                clip = false
                shape = RectangleShape

                // 判定离场层始终用手势开始时的 key，避免新栈顶继承上一层的退出进度。
                val leaving = state.transformingKey == contentKey
                // 共享元素展开时，底层不让位，也不订阅每帧入场进度。
                if (!leaving && !isTop && origin != null) return@graphicsLayer
                val push = if (entering && !state.revealing) enterProgress() else 1f
                val target = when {
                    leaving -> state.exitTarget
                    isTop && push < 1f -> origin
                    else -> null
                }
                if (!leaving && target == null) {
                    // 包括起点无效的共享元素：新页滑入，原页同步向左让出 1/3 屏。
                    if (push < 1f) {
                        translationX = if (isTop) (1f - push) * size.width
                        else -push * size.width * PUSH_OUT_SCREEN_FRACTION
                    }
                    return@graphicsLayer
                }
                val progress = if (leaving) state.progress else 0f
                val scale = 1f - progress * (1f - MIN_SCALE)
                val leftEdge = state.swipeEdge == BackEventCompat.EDGE_LEFT
                val pivotX = if (leftEdge) 1f else 0f

                if (target != null) {
                    val t = if (leaving) state.exitFraction else 1f - push
                    geometry.update(size, layerOrigin, target, scale, pivotX, state.pivotYFraction, t)
                    val reveal = Radius.XLarge.toPx()
                    val home = Radius.Small.toPx()
                    val radius = when {
                        !leaving -> reveal * sin(PI.toFloat() * t) + home * t
                        progress == 0f && t == 0f -> 0f
                        else -> reveal * scale * (1f - t) + home * t
                    }
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = geometry.scale
                    scaleY = geometry.scale
                    translationX = geometry.translationX
                    translationY = geometry.translationY
                    clip = true
                    shape = SharedWindow(
                        geometry.windowWidth,
                        geometry.windowHeight,
                        radius / geometry.scale,
                    )
                } else {
                    scaleX = scale
                    scaleY = scale
                    translationX = state.exitFraction * (if (leftEdge) size.width else -size.width)
                    transformOrigin = TransformOrigin(pivotX, state.pivotYFraction)
                    clip = progress > 0f
                    if (clip) shape = RevealCornerShape
                }
            }
    ) {
        // 让导航条目自己的生命周期继续受父级约束，不替换对话框使用的返回分发器。
        CompositionLocalProvider(
            LocalLifecycleOwner provides owner,
            LocalIsTopNavScreen provides isTop,
            LocalScreenEntering provides (isTop && entering),
            LocalSharedElementTransition provides (if (isTop) transition else null),
            LocalOutgoingTransition provides (if (!isTop) transition else null),
        ) {
            entry.Content()
        }

        if (!isTop) {
            Box(Modifier.fillMaxSize().drawBehind {
                val alpha = state.scrimAlpha
                if (alpha > 0f) drawRect(Color.Black, alpha = alpha.coerceIn(0f, 1f))
            })
        }
    }
}
