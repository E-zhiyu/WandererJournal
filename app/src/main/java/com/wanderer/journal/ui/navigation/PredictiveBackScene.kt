package com.wanderer.journal.ui.navigation

import androidx.activity.BackEventCompat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope
import com.wanderer.journal.auxiliary.classes.Radius
import kotlinx.coroutines.launch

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

/** 界面开始缩小后加在四角的圆角，跟着界面一起缩放 */
private val RevealCornerShape = RoundedCornerShape(Radius.XLarge)

/**
 * 预测性返回手势的实时状态。
 */
@Stable
internal class PredictiveBackSceneState {

    /** 是否正在露出上一层：手势进行中为 true，松手飞出期间仍为 true，出栈复位后为 false */
    var revealing by mutableStateOf(false)

    /** 缩小进度，0 = 原样，1 = 缩小到 [MIN_SCALE] */
    var progress by mutableFloatStateOf(0f)

    /** 飞出进度，0 = 原位，1 = 完全移出屏幕 */
    var exitFraction by mutableFloatStateOf(0f)

    /**
     * 入栈动画的进度：0 = 刚入栈的界面整个还在右侧屏外，1 = 已经停到位（没有动画在进行）。
     */
    var pushFraction by mutableFloatStateOf(1f)

    /** 锚点 Y 在内容高度中的比例（跟随手指） */
    var pivotYFraction by mutableFloatStateOf(0.5f)

    /** 手势起始边缘，决定锚点与飞出方向 */
    var swipeEdge by mutableIntStateOf(FALLBACK_EDGE)

    /**
     * 上一层界面黑色遮罩的不透明度。
     */
    var scrimAlpha by mutableFloatStateOf(0f)

    /** 一次性复位，所有写入都落在同一帧 */
    fun reset() {
        revealing = false
        progress = 0f
        exitFraction = 0f
        scrimAlpha = 0f
        pushFraction = 1f
    }
}

/**
 * 预测性返回专用场景：把返回栈里的最后两层（上一层 + 当前层）画在**同一个**场景里。
 *
 * @param transforming 这一层场景是不是「正在缩小飞出」的那一层（手势进行中 / 飞出动画中）。
 * @param enterKey 需要播「从右侧滑入」的那个界面的 `contentKey`；其它界面（已经在栈里的）
 *   直接停在原位。只在栈刚变的那一帧有值。
 * @param sharedEnter 本次入栈是共享元素转场（见 [SHARED_ELEMENT_PUSH]）：新层不滑入而是淡入，
 *   下一层也不再向左让出，把「展开」整个交给共享元素动画。
 */
internal class PredictiveBackScene<T : Any>(
    override val key: Any,
    override val entries: List<NavEntry<T>>,
    private val state: PredictiveBackSceneState,
    private val transforming: Boolean,
    private val enterKey: Any?,
    private val sharedEnter: Boolean,
) : Scene<T> {

    /**
     * 场景自己已经把整个栈画完了，不需要 `NavDisplay` 再为「按一次返回之后的样子」
     * 另算一个场景（那份额外的场景只服务于它自带的预测性返回）。
     */
    override val previousEntries: List<NavEntry<T>> = emptyList()

    override val content: @Composable () -> Unit = {
        Box(modifier = Modifier.fillMaxSize()) {
            entries.forEachIndexed { index, entry ->
                // 按 contentKey 固定槽位：栈变化时同一层不会被重建，只会被重新排布
                key(entry.contentKey) {
                    EntryLayer(
                        entry = entry,
                        isTop = index == entries.lastIndex,
                        enterFromRight = entry.contentKey == enterKey,
                        state = state,
                        transforming = transforming,
                        sharedEnter = sharedEnter,
                    )
                }
            }
        }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null || this::class != other::class) return false

        other as PredictiveBackScene<*>

        return key == other.key &&
                entries == other.entries &&
                transforming == other.transforming &&
                enterKey == other.enterKey &&
                sharedEnter == other.sharedEnter
    }

    override fun hashCode(): Int {
        val result = (((key.hashCode() * 31 + entries.hashCode()) * 31 + transforming.hashCode()) * 31) + enterKey.hashCode()
        return result * 31 + sharedEnter.hashCode()
    }

    override fun toString(): String =
        "PredictiveBackScene(entries=${entries.map { it.contentKey }}, " +
                "transforming=$transforming, enterKey=$enterKey, sharedEnter=$sharedEnter)"
}

/**
 * 场景里的一层。
 *
 * 栈顶那一层参与手势变换（缩小 / 位移 / 圆角），下层原样铺满、必要时压一层遮罩。
 * 所有会随手指变化的值都在绘制阶段读 [PredictiveBackSceneState]，手指移动只重绘、不重组。
 */
@Composable
private fun <T : Any> EntryLayer(
    entry: NavEntry<T>,
    isTop: Boolean,
    enterFromRight: Boolean,
    state: PredictiveBackSceneState,
    transforming: Boolean,
    sharedEnter: Boolean,
) {
    // 入栈进度：0 = 整个在右侧屏外，1 = 停到位。
    // 只有「刚入栈的那一层」会从 0 开始播；其余层一进来就是 1，不会多播动画。
    // 用 remember 记住：栈之后再有变化（手势、再入栈）也不会重置它。
    val enter = remember { Animatable(if (enterFromRight) 0f else 1f) }
    LaunchedEffect(enter) {
        if (!enterFromRight) return@LaunchedEffect
        try {
            // 先落地再把每一帧上报：否则动画第一帧可能读到旧的 1，
            // 下层会晚一帧才开始画 / 才开始左移。
            state.pushFraction = 0f
            // 每一帧都把进度上报给场景。下面那一层要靠它判断「自己是否还露在外面」
            // （pushFraction < 1 就得画）。
            launch { snapshotFlow { enter.value }.collect { state.pushFraction = it } }
            enter.animateTo(
                targetValue = 1f,
                // 共享元素转场：这一层只是淡入，时长要和共享元素的展开对齐
                animationSpec = tween(
                    if (sharedEnter) SHARED_ELEMENT_DURATION else PUSH_DURATION,
                    easing = FastOutSlowInEasing,
                ),
            )
        } finally {
            // 动画走完，或者动画还没走完这一层就被出栈（协程被取消），
            // 都要把进度收回到 1，否则场景会一直以为「还有界面在滑入」，下层白白一直画。
            state.pushFraction = 1f
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                // 共享元素入场：缩略图自己会「长成」全屏大图，这一层再横着滑进来就打架了，
                // 改成原地淡入——展开的位移全部由共享元素负责。
                //
                // 用三次方而不是线性：共享元素在展开过程中由框架画在 overlay 里，遮住了下面
                // 这一层；但 overlay 只覆盖「已经长到的那块矩形」，这一层里全屏尺寸的原图会从
                // 矩形外面漏出来，形成重影。把淡入压到后段，漏出来的部分几乎看不见，等矩形
                // 长满全屏时这一层也正好完全显形，交接处不会跳。
                val slideIn = if (sharedEnter) 0f else (1f - enter.value) * size.width
                if (sharedEnter) alpha = enter.value * enter.value * enter.value
                // 入栈时旧界面跟着向左让出 1/3 屏宽，和新界面的右滑入配成一对。
                // 只在入栈动画进行中生效：动画一结束它就被完全盖住了，归位看不见；
                // 但必须归位——否则手势开始时它重新露出来，右边会缺掉 1/3。
                // 共享元素转场时不让出：那一层要原地待着，当缩略图的底。
                val pushOut =
                    if (!isTop && !transforming && !sharedEnter && state.pushFraction < 1f) {
                        -state.pushFraction * size.width * PUSH_OUT_SCREEN_FRACTION
                    } else {
                        0f
                    }
                if (!isTop || !transforming) {
                    translationX = slideIn + pushOut
                    return@graphicsLayer
                }
                val progress = state.progress
                val exit = state.exitFraction
                val scale = 1f - progress * (1f - MIN_SCALE)
                scaleX = scale
                scaleY = scale
                translationX = slideIn + if (state.swipeEdge == BackEventCompat.EDGE_LEFT) {
                    exit * size.width
                } else {
                    -exit * size.width
                }
                // 锚点：手势起始的对侧边缘 + 手指所在的 Y
                transformOrigin = TransformOrigin(
                    if (state.swipeEdge == BackEventCompat.EDGE_LEFT) 1f else 0f,
                    state.pivotYFraction,
                )
                // 圆角只在开始返回后出现：静止时仍是直角（不会裁掉屏幕四角），
                // 缩小后才是 [RevealCornerShape]，并且和界面一起缩放
                clip = progress > 0f
                shape = if (progress > 0f) RevealCornerShape else RectangleShape
            }
    ) {
        entry.Content()

        // 遮罩：盖在非栈顶层上面（也就是被露出来的上一层），随手势进度变淡。
        // 结构上一直存在，只有需要的时候才真的画，避免栈变化时增删节点。
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    if (!isTop && transforming) drawScrim(state.scrimAlpha)
                }
        )
    }
}

/** 画上一层界面的压暗遮罩。alpha 为 0 时直接跳过，不产生绘制指令。 */
private fun DrawScope.drawScrim(alpha: Float) {
    if (alpha <= 0f) return
    drawRect(color = Color.Black, alpha = alpha.coerceIn(0f, 1f))
}

/**
 * 生成 [PredictiveBackScene] 的策略。
 *
 * 只要返回栈里还有上一层，就把最后两层一起交给场景；场景的 key 是常量，
 * 所以这不会引起任何重建（详见 [PredictiveBackScene] 的说明）。
 *
 * @param pushed 读取「本次栈变化是不是入栈」（由 [PredictiveBackHost] 按栈深度变化判断）。
 *   用函数读取而不是构造参数，是因为策略实例在手势开始时才换新的，
 *   而入栈信息每帧都可能变，直接传值会读到上一帧的旧值。
 */
internal class PredictiveBackSceneStrategy<T : Any>(
    private val state: PredictiveBackSceneState,
    private val pushed: () -> Boolean,
) : SceneStrategy<T> {

    override fun SceneStrategyScope<T>.calculateScene(entries: List<NavEntry<T>>): Scene<T> {
        return PredictiveBackScene(
            key = SCENE_KEY,
            entries = if (entries.size >= 2) entries.takeLast(2) else entries.takeLast(1),
            state = state,
            transforming = state.revealing,
            enterKey = if (entries.size >= 2 && pushed()) entries.last().contentKey else null,
            // 只有「刚入栈的那一层」才可能用共享元素入场；栈底那层没有上一层，谈不上转场
            sharedEnter = entries.size >= 2 && pushed() && entries.last().isSharedElementPush(),
        )
    }
}

/**
 * 场景 key。故意是常量：`NavDisplay` 的 `AnimatedContent` 用它区分场景槽位，
 * 固定下来才能让各层界面的组合与显示列表在栈变化时被复用而不是重建。
 */
private const val SCENE_KEY = "predictive-back"
