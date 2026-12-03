package com.wanderer.journal.ui.navigation

import androidx.activity.BackEventCompat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope
import com.wanderer.journal.auxiliary.classes.Radius
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin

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
 * 预测性返回手势的实时状态。
 */
@Stable
internal class PredictiveBackSceneState {

    /** 是否正在露出上一层：手势进行中为 true，松手飞出期间仍为 true，出栈复位后为 false */
    var revealing by mutableStateOf(false)

    /** 缩小进度，0 = 原样，1 = 缩小到 [MIN_SCALE] */
    var progress by mutableFloatStateOf(0f)

    /** 飞出 / 归位进度，0 = 原位，1 = 已经完全离开（飞到屏外，或缩回格子里） */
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

    /**
     * 栈顶这一层退场时是不是「缩小归位」而不是「飞出屏幕」。
     *
     * 由场景在每次组合后写入（[PredictiveBackSceneState] 只描述状态，不描述界面），
     * 返回回调据此决定松手后播哪一种动画。
     */
    var sharedHome by mutableStateOf(false)

    /**
     * 栈顶这一层是不是「伸展」型共享元素（[SharedElementFit.Stretch]）。
     *
     * 退场时用它可以选对时长：伸展要演三段，比图片缩回格子长一点。
     * 同样由场景在每次组合后写入。
     */
    var sharedStretch by mutableStateOf(false)

    /**
     * 这一次「手势缩小 / 退场」作用在哪一层（它的 `contentKey`）。
     *
     * 必须钉在**具体的那一层**上，而不是「栈顶」：出栈之后栈顶立刻换成下一层，
     * 若按栈顶判断，刚露出来的界面会继承上一次退场的 [progress] / [exitFraction]，
     * 被缩得很小、甚至挪到屏幕外（黑屏）。
     */
    var transformingKey: Any? by mutableStateOf(null)

    /**
     * 栈顶那一层的 `contentKey`，由场景在每次组合后写入。
     *
     * 返回回调在手势开始时用它「钉住」要动的那一层（[transformingKey]）。
     * 刻意不是快照状态：它只在事件回调里读，不需要触发重组。
     */
    var topContentKey: Any? = null

    /**
     * 一次性复位，所有写入都落在同一帧。
     *
     * **只能在退场的那一层已经离开场景之后调用**：退出动画结束时那一层正停在
     * 「已经飞出屏幕 / 已经缩回格子」的姿态上，此刻把 [exitFraction] 归零，它会在被移除前
     * 用原姿态再画一帧——那就是退出动画播完后闪一下原界面的成因。
     */
    fun reset() {
        revealing = false
        progress = 0f
        exitFraction = 0f
        scrimAlpha = 0f
        pushFraction = 1f
        transformingKey = null
    }
}

/**
 * 预测性返回专用场景：把返回栈里的最后两层（上一层 + 当前层）画在**同一个**场景里。
 *
 * @param transforming 这一层场景是不是「正在缩小飞出」的那一层（手势进行中 / 飞出动画中）。
 * @param enterKey 需要播「从右侧滑入」的那个界面的 `contentKey`；其它界面（已经在栈里的）
 *   直接停在原位。只在栈刚变的那一帧有值。
 * @param sharedEnter 本次入栈是共享元素转场：新层不滑入，而是让「窗口」从源矩形长到整屏。
 * @param transition 栈顶这一层的共享元素转场；null = 普通转场。退场时据此缩小归位。
 */
internal class PredictiveBackScene<T : Any>(
    override val key: Any,
    override val entries: List<NavEntry<T>>,
    private val state: PredictiveBackSceneState,
    private val transforming: Boolean,
    private val enterKey: Any?,
    private val sharedEnter: Boolean,
    private val transition: SharedElementTransition?,
) : Scene<T> {

    /**
     * 场景自己已经把整个栈画完了，不需要 `NavDisplay` 再为「按一次返回之后的样子」
     * 另算一个场景（那份额外的场景只服务于它自带的预测性返回）。
     */
    override val previousEntries: List<NavEntry<T>> = emptyList()

    override val content: @Composable () -> Unit = {
        // 告诉返回回调：这一次退场该缩回落点，还是飞出屏幕。
        // 放在组合之后（SideEffect）写，读的是「静止状态」下就已经确定的值。
        SideEffect {
            val home = transition?.homeTarget()
            state.sharedHome = home != null
            state.sharedStretch = home?.fit == SharedElementFit.Stretch

            // 记下栈顶是谁：手势开始时要靠它钉住「动哪一层」。
            state.topContentKey = entries.lastOrNull()?.contentKey

            // 兜底：返回回调没来得及钉住（例如场景比手势晚一帧组合）时，按当前栈顶补一次。
            // 只在为 null 时写，写完就不会再改，不会引起循环。
            if (state.revealing && state.transformingKey == null) {
                state.transformingKey = state.topContentKey
            }

            // 正在退场的那一层已经不在这个场景里了 → 这一次退场结束，可以安全复位。
            // 复位放在这里（而不是出栈那一刻），是为了让最后一帧动画真的被画出来：
            // 出栈只是改了返回栈，旧界面要到这一帧重组时才从这个场景里移除，
            // 提前一帧复位会让它带着「原姿态」再画一帧，也就是退出后闪一下原界面。
            val leavingKey = state.transformingKey
            if (state.revealing && leavingKey != null &&
                entries.none { it.contentKey == leavingKey }
            ) {
                state.reset()
            }
        }

        CompositionLocalProvider(LocalSharedElementTransition provides transition) {
            Box(modifier = Modifier.fillMaxSize().clipToBounds()) {
                entries.forEachIndexed { index, entry ->
                    // 按 contentKey 固定槽位：栈变化时同一层不会被重建，只会被重新排布
                    key(entry.contentKey) {
                        EntryLayer(
                            entry = entry,
                            isTop = index == entries.lastIndex,
                            enterFromRight = entry.contentKey == enterKey,
                            state = state,
                            sharedEnter = sharedEnter,
                            transition = if (index == entries.lastIndex) transition else null,
                        )
                    }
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
                sharedEnter == other.sharedEnter &&
                transition === other.transition
    }

    override fun hashCode(): Int {
        var result = key.hashCode()
        result = result * 31 + entries.hashCode()
        result = result * 31 + transforming.hashCode()
        result = result * 31 + enterKey.hashCode()
        result = result * 31 + sharedEnter.hashCode()
        result = result * 31 + System.identityHashCode(transition)
        return result
    }

    override fun toString(): String =
        "PredictiveBackScene(entries=${entries.map { it.contentKey }}, " +
                "transforming=$transforming, enterKey=$enterKey, sharedEnter=$sharedEnter)"
}

/**
 * 场景里的一层。
 *
 * 谁参与手势变换（缩小 / 位移 / 圆角）由 [PredictiveBackSceneState.transformingKey] 决定——
 * 不是「栈顶」：退场动画播完出栈时栈顶会立刻换成下一层，而正在离场的那一层还要再画一帧。
 * 下层原样铺满、必要时压一层遮罩。
 * 所有会随手指变化的值都在绘制阶段读 [PredictiveBackSceneState]，手指移动只重绘、不重组。
 */
@Composable
private fun <T : Any> EntryLayer(
    entry: NavEntry<T>,
    isTop: Boolean,
    enterFromRight: Boolean,
    state: PredictiveBackSceneState,
    sharedEnter: Boolean,
    transition: SharedElementTransition?,
) {
    // 入栈进度：0 = 起点（普通转场时整个在右侧屏外，共享元素转场时正好落在源矩形上），
    // 1 = 停到位。只有「刚入栈的那一层」会从 0 开始播；其余层一进来就是 1。
    // 用 remember 记住：栈之后再有变化（手势、再入栈）也不会重置它。
    val enter = remember { Animatable(if (enterFromRight) 0f else 1f) }

    // 入栈时长跟着贴合方式走：Cover 是图片弹开，Stretch 要演完「伸展 → 交接 → 补满」三段
    val stretchEnter = remember(transition) {
        transition?.originTarget()?.fit == SharedElementFit.Stretch
    }
    val enterDuration =
        if (stretchEnter) STRETCH_ELEMENT_DURATION else SHARED_ELEMENT_DURATION

    LaunchedEffect(enter) {
        if (!enterFromRight) return@LaunchedEffect
        try {
            // 先落地再把每一帧上报：否则动画第一帧可能读到旧的 1，
            // 下层会晚一帧才开始画 / 才开始左移。
            state.pushFraction = 0f
            launch { snapshotFlow { enter.value }.collect { state.pushFraction = it } }
            enter.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    // 共享元素转场：这一层不是滑进来，而是「长」出来，时长要和窗口动画一致
                    if (sharedEnter) enterDuration else PUSH_DURATION,
                    // 伸展转场的节奏全写在几何里（伸展 / 交接 / 补满各占一段），
                    // 时间轴本身必须匀速——再叠一层缓动会把中段压成一跳。
                    easing = if (sharedEnter && stretchEnter) {
                        LinearEasing
                    } else {
                        FastOutSlowInEasing
                    },
                ),
            )
        } finally {
            // 动画走完，或者动画还没走完这一层就被出栈（协程被取消），
            // 都要把进度收回到 1，否则场景会一直以为「还有界面在滑入」。
            state.pushFraction = 1f
        }
    }

    // 这一层在窗口里的位置：落点是根坐标，换算成这一层的局部坐标要减掉它
    var layerOrigin by remember { mutableStateOf(Offset.Zero) }

    val density = LocalDensity.current
    val revealRadiusPx = with(density) { Radius.XLarge.toPx() }
    val homeRadiusPx = with(density) { Radius.Small.toPx() }

    /** 伸展转场里「入口组件」的默认底色：和列表卡片一致，第一帧才能和它严丝合缝 */
    val defaultSurface = MaterialTheme.colorScheme.surfaceContainerHighest

    /**
     * 这一帧的共享元素几何；null = 这一帧不做共享元素变换（走普通转场）。
     *
     * 只在绘制阶段调用：里面读的都是快照状态（窗口进度、落点），
     * 手指移动 / 列表滚动只会重绘，不会重组。
     */
    val geometryOf: (Size) -> LayerGeometry? = { viewport ->
        // 入场：这一层正从源矩形长到整屏；退场：这一层正是要被收回的那一层。
        // 两者都不按「栈顶」判断，出栈那一刻栈顶就换人了。
        val entering = sharedEnter && enter.value < 1f
        val leaving = state.revealing && entry.contentKey == state.transformingKey
        val target = when {
            transition == null || !(entering || leaving) -> null
            // 「还在入场」用起点，否则用落点：后者会在翻页时被目标界面改成新的元素
            entering -> transition.originTarget()
            else -> transition.homeTarget()
        }
        if (target == null) {
            null
        } else if (target.fit == SharedElementFit.Stretch) {
            // 伸展转场：整层不做缩放，姿态全部交给「容器矩形 + 内容自己的缩放」表达。
            // 起点姿态取自手势（静止时它就是整屏本身），松手后容器从这个姿态收回落点。
            val pose = gesturePose(viewport, state.progress, state.swipeEdge, state.pivotYFraction)
            stretchGeometry(
                viewport = viewport,
                row = target.bounds.translate(-layerOrigin.x, -layerOrigin.y),
                rowCorner = with(density) { target.corner.toPx() },
                openCenter = pose.center - layerOrigin,
                openScale = pose.scale,
                // 静止时整屏是直角；手势缩小时才带圆角，与手势阶段的观感对齐
                openRadius = if (state.progress > 0f) revealRadiusPx * pose.scale else 0f,
                // 0 = 收在落点上，1 = 完全摊开。入栈从 0 走到 1，退场从 1 走回 0
                openness = if (entering) enter.value else 1f - state.exitFraction.coerceIn(0f, 1f),
                surface = if (target.surface != Color.Unspecified) target.surface else defaultSurface,
            )
        } else {
            // 手势阶段保持原来的「锚点 + 线性缩小」，松手后才混合到落点
            val pose = if (entering) null else {
                gesturePose(viewport, state.progress, state.swipeEdge, state.pivotYFraction)
            }
            val exit = landingBlend(state.exitFraction)
            val radius = when {
                // 从格子里长出来：圆角由大收到格子的小圆角，像一张卡片被举起来摊开。
                // 中间最圆、两头最尖（全屏时必须是直角，否则会裁掉屏幕四角）。
                entering -> {
                    val toCell = 1f - enter.value
                    revealRadiusPx * sin(PI.toFloat() * toCell) + homeRadiusPx * toCell
                }
                // 静止时必须是直角
                state.progress <= 0f && exit <= 0f -> 0f
                // 手势阶段是 [RevealCornerShape] 的大圆角，归位时收到格子的小圆角
                else -> revealRadiusPx + (homeRadiusPx - revealRadiusPx) * exit
            }
            coverGeometry(
                viewport = viewport,
                cell = target.bounds.translate(-layerOrigin.x, -layerOrigin.y),
                aspect = target.aspect,
                fromScale = pose?.scale ?: 1f,
                fromCenter = pose?.center
                    ?: Offset(viewport.width / 2f, viewport.height / 2f),
                // 入场：enter 0 → 1 就是「从格子长到整屏」，归位进度正好相反
                t = if (entering) 1f - enter.value else landingBlend(state.exitFraction),
                radius = radius,
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { layerOrigin = it.positionInRoot() }
            .graphicsLayer {
                // 每一帧都从「不变换」起算：graphicsLayer 的属性会跨帧保留，
                // 少写一个就会沿用上一帧的值（例如退场结束后残留的缩小比例）。
                transformOrigin = TransformOrigin.Center
                scaleX = 1f
                scaleY = 1f
                translationX = 0f
                translationY = 0f
                clip = false
                shape = RectangleShape
                alpha = 1f

                // 普通入栈：整层从右侧滑入。共享元素转场不滑——展开交给窗口几何
                val slideIn = if (sharedEnter) 0f else (1f - enter.value) * size.width

                // 这一次「缩小 / 飞出」作用在这一层吗？
                // 认的是 contentKey，不是「栈顶」：退场动画播完出栈后，栈顶立刻换成下一层，
                // 按栈顶判断会让新露出来的界面接着读 exitFraction / progress，
                // 被一起挪到屏幕外（黑屏）。同理，正在离场的那一层也不会因为「不再是栈顶」
                // 而提前恢复原姿态——那正是退出后闪一帧原界面的原因。
                val leaving = state.revealing && entry.contentKey == state.transformingKey

                val geometry = geometryOf(size)
                if (geometry != null) {
                    // 以左上角为原点缩放，位置才好直接算：p' = 位移 + 缩放 * p
                    // （伸展转场的 scale 恒为 1：它的姿态由容器矩形和内容缩放表达）
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = geometry.scale
                    scaleY = geometry.scale
                    translationX = geometry.translationX
                    translationY = geometry.translationY
                    clip = false
                    return@graphicsLayer
                }

                if (!leaving) {
                    // 入栈时旧界面跟着向左让出 1/3 屏宽，和新界面的右滑入配成一对。
                    // 只在入栈动画进行中生效：动画一结束它就被完全盖住了，让位看不见；
                    // 但必须归位——否则手势开始时它重新露出来，右边会缺掉 1/3。
                    // 共享元素转场时不让出：那一层要原地待着，当展开的底。
                    val pushOut =
                        if (!isTop && !sharedEnter && state.pushFraction < 1f) {
                            -state.pushFraction * size.width * PUSH_OUT_SCREEN_FRACTION
                        } else {
                            0f
                        }
                    translationX = slideIn + pushOut
                    return@graphicsLayer
                }

                val progress = state.progress
                val scale = 1f - progress * (1f - MIN_SCALE)
                scaleX = scale
                scaleY = scale
                translationX = slideIn + if (state.swipeEdge == BackEventCompat.EDGE_LEFT) {
                    state.exitFraction * size.width
                } else {
                    -state.exitFraction * size.width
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
                    if (transition != null) {
                        // 共享元素的「容器」：画面本身铺满整层，只把可见范围裁成
                        // 「整屏 ↔ 落点矩形」之间的那个窗口，随整层一起被缩放。
                        // 伸展转场里，容器还会先垫一层入口组件的底色，再在新界面上盖一层
                        // 会淡出的底色——那就是「入口组件淡出、新界面淡入」的视觉交接。
                        Modifier.drawWithContent {
                            val geometry = geometryOf(size)
                            if (geometry == null) {
                                drawContent()
                            } else {
                                val localRadius = geometry.cornerRadius / geometry.scale
                                val path = Path().apply {
                                    addRoundRect(
                                        RoundRect(geometry.clip, CornerRadius(localRadius))
                                    )
                                }
                                clipPath(path) {
                                    // 1. 容器底色：入口组件本人。它一直铺到容器边缘，
                                    //    所以新界面还没铺满的那几帧，边缘也是入口组件的颜色，
                                    //    不会漏出下一级界面。
                                    if (geometry.surface != Color.Unspecified) {
                                        drawRect(
                                            color = geometry.surface,
                                            topLeft = geometry.clip.topLeft,
                                            size = geometry.clip.size,
                                        )
                                    }
                                    // 2. 新界面：藏在这一层底下自己放大（伸展转场里会小于容器）
                                    withTransform({
                                        scale(
                                            scaleX = geometry.contentScale,
                                            scaleY = geometry.contentScale,
                                            pivot = geometry.contentPivot,
                                        )
                                    }) {
                                        this@drawWithContent.drawContent()
                                    }
                                    // 3. 盖上去的底色：从 1 淡到 0，交接就发生在这段
                                    if (geometry.veil > 0f) {
                                        drawRect(
                                            color = geometry.surface,
                                            topLeft = geometry.clip.topLeft,
                                            size = geometry.clip.size,
                                            alpha = geometry.veil.coerceIn(0f, 1f),
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Modifier
                    }
                )
        ) {
            entry.Content()
        }

        // 遮罩：盖在「正在被露出来的那一层」上面（也就是正在缩小离场的那一层的下面）。
        // 结构上一直存在，只有需要的时候才真的画，避免栈变化时增删节点。
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    // 正在离场的那一层自己不需要压暗，压的是它下面的人
                    if (state.revealing && entry.contentKey == state.transformingKey) {
                        return@drawBehind
                    }
                    // 归位时上面那层不再是「飞走」，而是自己缩回格子里：
                    // 遮罩跟着退干净，格子从暗到亮，落地时正好是列表本来的亮度
                    // （退场动画的驱动方在 [PredictiveBackHost] 里同步写好 scrimAlpha）。
                    drawScrim(state.scrimAlpha)
                }
        )
    }
}

/** 画上一层界面的压暗遮罩。alpha 为 0 时直接跳过，不产生绘制指令。 */
private fun DrawScope.drawScrim(alpha: Float) {
    if (alpha <= 0f) return
    drawRect(color = Color.Black, alpha = alpha.coerceIn(0f, 1f))
}

/** 手势姿态：整层缩到 [scale]，并且层中心停在 [center]（根坐标）。 */
private class GesturePose(val scale: Float, val center: Offset)

/**
 * 算出「缩小 + 锚点跟随手指」的姿态。
 *
 * 锚点是手势起手的**对侧边缘 + 手指所在 Y**：缩放原点放在那里，界面就朝那个角收。
 */
private fun gesturePose(
    viewport: Size,
    progress: Float,
    edge: Int,
    pivotYFraction: Float,
): GesturePose {
    val scale = 1f - progress.coerceIn(0f, 1f) * (1f - MIN_SCALE)
    // 原点不动，层中心就会朝原点收：center = origin + (viewportCenter - origin) * scale
    val originX = if (edge == BackEventCompat.EDGE_LEFT) viewport.width else 0f
    val originY = viewport.height * pivotYFraction
    return GesturePose(
        scale = scale,
        center = Offset(
            x = originX + (viewport.width / 2f - originX) * scale,
            y = originY + (viewport.height / 2f - originY) * scale,
        ),
    )
}

/**
 * 一帧「容器 + 内容」的几何。都是这一层的局部坐标（这一层铺满全屏、左上角为原点）。
 */
private class LayerGeometry(
    /** 整层的缩放比例（伸展转场里恒为 1：姿态由 [clip] 与 [contentScale] 表达） */
    val scale: Float,
    /** 缩放原点在左上角时的平移量 */
    val translationX: Float,
    val translationY: Float,
    /** 可见范围（局部坐标，未缩放）：容器之外的内容一律裁掉 */
    val clip: Rect,
    /** 容器圆角（世界坐标，绘制时要除以 [scale] 换成局部单位） */
    val cornerRadius: Float,
    /** 内容自身的缩放：伸展转场里「新界面自己放大」的那一层 */
    val contentScale: Float = 1f,
    /** 内容缩放的锚点（局部坐标） */
    val contentPivot: Offset = Offset.Zero,
    /** 盖在内容上的容器底色不透明度：1 = 入口组件还在、新界面完全看不见 */
    val veil: Float = 0f,
    /** 容器底色（入口组件的颜色）；[Color.Unspecified] 表示不画容器 */
    val surface: Color = Color.Unspecified,
)

/**
 * 把「整屏」和「格子」按 [t] 混合成一帧几何（[SharedElementFit.Cover]）。
 *
 * 做法：整页**统一比例**缩小（不改变宽高比，画面不会被压扁），同时把一个可见窗口
 * 从起点尺寸收到格子本身；窗口和内容都以「起点中心 → 格子中心」这条线移动，
 * 所以窗口在局部坐标里始终居中，裁起来只是一个居中的矩形。
 *
 * @param fromScale / [fromCenter] 起点姿态：静止时是 1 / 整屏中心（入场）；
 *   手势松手时是当时的缩放与锚点（保证动画从手指离开的那一帧接着走，不跳）。
 * @param t 0 = 起点姿态，1 = 完全落到格子上。
 */
private fun coverGeometry(
    viewport: Size,
    cell: Rect,
    aspect: Float,
    fromScale: Float,
    fromCenter: Offset,
    t: Float,
    radius: Float,
): LayerGeometry {
    val blend = t.coerceIn(0f, 1f)
    val endScale = homeScale(viewport, cell, aspect)
    val scale = (fromScale + (endScale - fromScale) * blend).coerceAtLeast(1e-3f)
    val centerX = fromCenter.x + (cell.center.x - fromCenter.x) * blend
    val centerY = fromCenter.y + (cell.center.y - fromCenter.y) * blend
    val windowWidth =
        (viewport.width * fromScale + (cell.width - viewport.width * fromScale) * blend) / scale
    val windowHeight =
        (viewport.height * fromScale + (cell.height - viewport.height * fromScale) * blend) / scale
    return LayerGeometry(
        scale = scale,
        translationX = centerX - scale * viewport.width / 2f,
        translationY = centerY - scale * viewport.height / 2f,
        clip = Rect(
            offset = Offset(
                (viewport.width - windowWidth) / 2f,
                (viewport.height - windowHeight) / 2f,
            ),
            size = Size(windowWidth, windowHeight),
        ),
        cornerRadius = radius,
    )
}

/**
 * 伸展转场的三段节奏（都以 [openness] 计，0 = 收在落点上，1 = 完全摊开）。
 *
 * 三段首尾相接：容器摊平的那一刻，正是底色淡完、新界面完全显形的那一刻，
 * 之后只剩新界面自己继续放大。
 */

/** 容器长到「完全摊开」的进度 */
private const val STRETCH_OPEN_END = 0.60f

/** 「入口组件淡出、新界面淡入」的开始 / 结束进度：交接在容器摊平之后才收尾 */
private const val STRETCH_FADE_START = 0.45f
private const val STRETCH_FADE_END = 0.82f

/** 新界面刚显形时的缩放，之后继续放大到 1 */
private const val STRETCH_CONTENT_FROM = 0.70f

/**
 * 「一条长条 → 一整页」的一帧几何（[SharedElementFit.Stretch]）。
 *
 * 三件事同时进行，合起来就是入场的三段：
 * 1. [clip]：容器矩形从落点长到 [open]。**宽和高的插值互相独立**，所以一条宽而扁的
 *    长条是被真正「拉开」成整页的，而不是等比缩放成一个小方块；
 * 2. [LayerGeometry.veil]：容器底色盖在新界面上的不透明度。前 40% 一直是 1（只看得到
 *    入口组件），到容器摊平时淡到 0——这就是视觉交接；
 * 3. [LayerGeometry.contentScale]：新界面自己一直在放大（只是前半段被盖住看不见），
 *    容器摊平时到 0.9 左右，最后一段补满。
 *
 * 退场是同一套几何倒着走：[openness] 从 1 回到 0，新界面先缩小、变回底色、再缩回长条。
 *
 * @param row 落点矩形（局部坐标）
 * @param openCenter / [openScale] 「完全摊开」时整页的中心与缩放：静止时是整屏本身，
 *   手势松手时是手指留下的那一张小一号的界面，保证动画从那一帧接着走。
 * @param rowCorner / [openRadius] 长条的圆角 / 摊平后的圆角（世界坐标）。
 */
private fun stretchGeometry(
    viewport: Size,
    row: Rect,
    rowCorner: Float,
    openCenter: Offset,
    openScale: Float,
    openRadius: Float,
    openness: Float,
    surface: Color,
): LayerGeometry {
    val open = openness.coerceIn(0f, 1f)
    // 「完全摊开」时整页占的矩形
    val openRect = Rect(
        offset = Offset(
            openCenter.x - viewport.width * openScale / 2f,
            openCenter.y - viewport.height * openScale / 2f,
        ),
        size = Size(viewport.width * openScale, viewport.height * openScale),
    )
    // 1. 容器：宽、高各自独立插值，长条因此能被「拉开」
    val grow = smoothStep((open / STRETCH_OPEN_END).coerceIn(0f, 1f))
    val clip = lerpRect(row, openRect, grow)
    val corner = rowCorner + (openRadius - rowCorner) * grow
    // 2. 新界面自己的放大：走到摊平时还差最后一截，留给交接之后补满
    val contentScale = STRETCH_CONTENT_FROM + (openScale - STRETCH_CONTENT_FROM) * open
    // 3. 视觉交接：底色从 1 淡到 0。放在容器基本摊平之后，才是一场「淡入淡出」，
    //    而不是「容器一边长、内容一边被裁出来」
    val fade = ((open - STRETCH_FADE_START) / (STRETCH_FADE_END - STRETCH_FADE_START))
        .coerceIn(0f, 1f)
    return LayerGeometry(
        // 姿态已经全在容器矩形里了，整层不再缩放
        scale = 1f,
        translationX = 0f,
        translationY = 0f,
        clip = clip,
        cornerRadius = corner,
        contentScale = contentScale,
        contentPivot = openCenter,
        veil = 1f - fade,
        surface = surface,
    )
}

/** 宽高各自插值：长条拉成整页靠的就是这个（统一缩放做不到）。 */
private fun lerpRect(from: Rect, to: Rect, fraction: Float): Rect = Rect(
    left = from.left + (to.left - from.left) * fraction,
    top = from.top + (to.top - from.top) * fraction,
    right = from.right + (to.right - from.right) * fraction,
    bottom = from.bottom + (to.bottom - from.bottom) * fraction,
)

/** 平滑起步、平滑收尾的插值（两端导数为 0，接在别的动画后面不会「一顿」）。 */
private fun smoothStep(x: Float): Float = x * x * (3f - 2f * x)

/**
 * 落点处整页要缩到多小（[SharedElementFit.Cover]）。
 *
 * 让内容**刚好铺满**那一格。铺满（而不是完整放进去）是为了和列表里缩略图的
 * `ContentScale.Crop` 对齐——最后一帧和缩略图重合，出栈时才不会跳一下。
 * 所以要按图片比例算：先把图片按 `Fit` 摆到整页上，再看它要放大多少倍才能盖住那一格。
 *
 * @param aspect 图片宽高比；<= 0 表示还不知道，退化成「宽度对齐」。
 */
private fun homeScale(
    viewport: Size,
    cell: Rect,
    aspect: Float,
): Float {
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
        val top = entries.lastOrNull()
        val pushedNow = entries.size >= 2 && pushed()
        // 转场按「次」声明（点这一格和点那一格落点不同），所以优先取栈深登记，
        // 没有再退回界面自己静态声明的（[NavTransitionKeys.SHARED_ELEMENT]）。
        val transition = if (entries.size >= 2) {
            NavTransitions.at(entries.size) ?: top?.declaredSharedElement()
        } else {
            null
        }
        return PredictiveBackScene(
            key = SCENE_KEY,
            entries = if (entries.size >= 2) entries.takeLast(2) else entries.takeLast(1),
            state = state,
            transforming = state.revealing,
            enterKey = if (pushedNow) top?.contentKey else null,
            // 只有「刚入栈的那一层」才播入场；栈底那层没有上一层，谈不上转场
            sharedEnter = pushedNow && transition != null,
            transition = transition,
        )
    }
}

/**
 * 场景 key。故意是常量：`NavDisplay` 的 `AnimatedContent` 用它区分场景槽位，
 * 固定下来才能让各层界面的组合与显示列表在栈变化时被复用而不是重建。
 */
private const val SCENE_KEY = "predictive-back"
