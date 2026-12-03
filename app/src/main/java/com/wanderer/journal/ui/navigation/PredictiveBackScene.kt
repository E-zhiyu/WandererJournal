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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope
import com.wanderer.journal.auxiliary.classes.Radius
import kotlinx.coroutines.launch
import kotlin.math.max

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
 * @param homeExit 栈顶这一层是以共享元素入场的，退场时要「缩小归位」而不是飞出屏幕
 *   （见 [SharedElementReturn]）。
 */
internal class PredictiveBackScene<T : Any>(
    override val key: Any,
    override val entries: List<NavEntry<T>>,
    private val state: PredictiveBackSceneState,
    private val transforming: Boolean,
    private val enterKey: Any?,
    private val sharedEnter: Boolean,
    private val homeExit: Boolean,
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
                        homeExit = homeExit,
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
    homeExit: Boolean,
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

    // 「缩小归位」是否成立：栈顶那一层是以共享元素入场的，而且列表页记下了落点。
    // 落点为空（例如已经翻到别的图）时退回普通的飞出动画。
    val shrinkingHome = homeExit && SharedElementReturn.bounds != null
    val returnTarget = if (isTop && shrinkingHome) SharedElementReturn.bounds else null
    val returnAspect = if (returnTarget != null) SharedElementReturn.aspect else 0f

    // 这一层在窗口里的位置：落点是窗口坐标，换算成这一层的局部坐标要减掉它
    var layerOrigin by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (returnTarget != null) {
                    Modifier.onGloballyPositioned { layerOrigin = it.positionInRoot() }
                } else {
                    Modifier
                }
            )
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

                if (returnTarget != null) {
                    // 缩小归位：整页按统一比例缩小、平移到那一格上（不做圆角、不向侧面飞出）。
                    // 可见范围由下面 drawWithContent 里的窗口裁出来。
                    val geometry = returnGeometry(
                        viewport = size,
                        cell = returnTarget.translate(-layerOrigin.x, -layerOrigin.y),
                        aspect = returnAspect,
                        // 手势阶段跟手、松手后接着走完，合成同一个退场进度
                        fraction = leavingFraction(progress, exit),
                    )
                    // 以左上角为原点缩放，位置才好直接算：p' = 位移 + 缩放 * p
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = geometry.scale
                    scaleY = geometry.scale
                    translationX = geometry.translationX
                    translationY = geometry.translationY
                    return@graphicsLayer
                }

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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (returnTarget != null) {
                        // 缩小归位时整页是「统一比例缩小」的：缩到那一格的宽度时，页面还比
                        // 那一格高出一截，不裁就会压到上下相邻的格子上。这里把可见范围裁成
                        // 「整屏 → 那一格」这个窗口（局部坐标下居中，随整页一起被缩放）。
                        Modifier.drawWithContent {
                            val geometry = returnGeometry(
                                viewport = size,
                                cell = returnTarget.translate(-layerOrigin.x, -layerOrigin.y),
                                aspect = returnAspect,
                                fraction = leavingFraction(state.progress, state.exitFraction),
                            )
                            val windowWidth = geometry.windowWidth / geometry.scale
                            val windowHeight = geometry.windowHeight / geometry.scale
                            clipRect(
                                left = (size.width - windowWidth) / 2f,
                                top = (size.height - windowHeight) / 2f,
                                right = (size.width + windowWidth) / 2f,
                                bottom = (size.height + windowHeight) / 2f,
                            ) {
                                this@drawWithContent.drawContent()
                            }
                        }
                    } else {
                        Modifier
                    }
                )
        ) {
            entry.Content()
        }

        // 遮罩：盖在非栈顶层上面（也就是被露出来的上一层），随手势进度变淡。
        // 结构上一直存在，只有需要的时候才真的画，避免栈变化时增删节点。
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    if (isTop || !transforming) return@drawBehind
                    // 缩小归位时这一层不是「被压着等上面飞走」，而是上面自己要回到格子里：
                    // 遮罩跟着归位进度退干净，格子从暗到亮，落地时正好是列表本来的亮度。
                    val alpha = if (shrinkingHome) {
                        BACKGROUND_SCRIM_ALPHA *
                                (1f - leavingFraction(state.progress, state.exitFraction))
                    } else {
                        state.scrimAlpha
                    }
                    drawScrim(alpha)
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
 * 退场进度（0 = 还在原位，1 = 已经完全离开）。
 *
 * [progress] 是手势进度（手指拖到哪儿界面就到哪儿）；松手之后 [exitFraction]
 * 从 0 走到 1，这一段要把界面从「松手那一刻的样子」接着送到终点——
 * 所以是「从 progress 补到 1」，两个进度直接用 `max` 拼会在松手后的前一半
 * 时间里原地不动，最后几十毫秒再一口气冲过去。
 */
private fun leavingFraction(progress: Float, exitFraction: Float): Float {
    val from = progress.coerceIn(0f, 1f)
    return from + (1f - from) * exitFraction.coerceIn(0f, 1f)
}

/**
 * 一帧「缩小归位」的几何。都是这一层的局部坐标（这一层铺满全屏、左上角为原点）。
 */private class ReturnGeometry(
    /** 整页的缩放比例 */
    val scale: Float,
    /** 缩放原点在左上角时的平移量 */
    val translationX: Float,
    val translationY: Float,
    /** 可见窗口的尺寸（还没被缩放）：从整屏收到那一格 */
    val windowWidth: Float,
    val windowHeight: Float,
)

/**
 * 算出「缩小归位」到 [fraction]（0 = 还在全屏原位，1 = 已经落到格子上）时的几何。
 *
 * 做法：整页**统一比例**缩小（不改变宽高比，画面不会被压扁），同时把一个可见窗口
 * 从整屏收到目标格子上；窗口和内容都以「屏幕中心 → 格子中心」这条线移动，
 * 所以窗口在局部坐标里始终居中，裁起来只是一个居中的矩形。
 */
private fun returnGeometry(viewport: Size, cell: Rect, aspect: Float, fraction: Float): ReturnGeometry {
    // 退场动画本身的曲线是「越走越快」的（原作是朝屏幕外飞出去，加速才利落）；
    // 而「归位」要的是减速落地，否则最后十几毫秒会「啪」地被吸进格子里。
    // 这里对进度补一条 easeOut（抛物线），跟手阶段也会因此更跟手。
    val remaining = 1f - fraction.coerceIn(0f, 1f)
    val progress = 1f - remaining * remaining

    val scale = 1f + (returnScale(viewport, aspect, cell) - 1f) * progress
    val windowWidth = viewport.width + (cell.width - viewport.width) * progress
    val windowHeight = viewport.height + (cell.height - viewport.height) * progress
    val centerX = viewport.width / 2f + (cell.center.x - viewport.width / 2f) * progress
    val centerY = viewport.height / 2f + (cell.center.y - viewport.height / 2f) * progress
    return ReturnGeometry(
        scale = scale,
        translationX = centerX - scale * viewport.width / 2f,
        translationY = centerY - scale * viewport.height / 2f,
        windowWidth = windowWidth,
        windowHeight = windowHeight,
    )
}

/**
 * 归位终点处整页要缩到多小：让图片**刚好铺满**那一格。
 *
 * 铺满（而不是完整放进去）是为了和列表里缩略图的 `ContentScale.Crop` 对齐——
 * 最后一帧和缩略图重合，出栈时才不会跳一下。所以要按图片比例算：
 * 先把图片按 `Fit` 摆到整页上，再看它要放大多少倍才能盖住那一格。
 *
 * @param aspect 图片宽高比；<= 0 表示还不知道，退化成「宽度对齐」。
 */
private fun returnScale(viewport: Size, aspect: Float, cell: Rect): Float {
    if (viewport.width <= 0f || viewport.height <= 0f) return 1f
    if (cell.width <= 0f || cell.height <= 0f) return 1f
    if (aspect <= 0f) return (cell.width / viewport.width).coerceIn(0.02f, 1f)
    // 图片按 Fit 铺在整页上时占的尺寸
    val fitWidth = if (aspect > viewport.width / viewport.height) {
        viewport.width
    } else {
        viewport.height * aspect
    }
    val fitHeight = fitWidth / aspect
    return max(cell.width / fitWidth, cell.height / fitHeight).coerceIn(0.02f, 1f)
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
            // 以共享元素入场的那一层，退场时回到它出发的那个矩形（见 [SharedElementReturn]）
            homeExit = entries.size >= 2 && entries.last().isSharedElementPush(),
        )
    }
}

/**
 * 场景 key。故意是常量：`NavDisplay` 的 `AnimatedContent` 用它区分场景槽位，
 * 固定下来才能让各层界面的组合与显示列表在栈变化时被复用而不是重建。
 */
private const val SCENE_KEY = "predictive-back"

// TODO:进入全屏大图界面时，初始位置的图片会被异常裁切，并且会在背景中露出上一级界面。该BUG仅会在处于初始位置的媒体时触发
// TODO:预测性返回动画的跟随手势缩放不需要修改，只需要将飞出动画改为缩小并复位的动画
// TODO:仅有初始位置的媒体可以正常触发缩小复位动画，其他位置的媒体退出时仍然使用的是普通的返回动画，应该改为所有媒体都能使用缩小复位动画，并且复位到的位置应该与该媒体实际所处的位置相同
