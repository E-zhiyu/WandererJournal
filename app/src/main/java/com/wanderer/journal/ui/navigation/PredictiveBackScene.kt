package com.wanderer.journal.ui.navigation

import androidx.activity.BackEventCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope
import com.wanderer.journal.auxiliary.classes.Radius

/** 手势进行到底时，当前界面最多缩小到多少 */
internal const val MIN_SCALE = 0.85f

/**
 * 上一级界面遮罩的初始不透明度（手势刚开始时最暗）。
 *
 * 遮罩由两段组成（见 [scrimAt] 与 `PredictiveBackHost` 里的飞出动画）：
 * 手势阶段从 [BACKGROUND_SCRIM_ALPHA] 缓降到一半，松手飞出阶段再平滑淡到完全透明。
 * 觉得太深/太浅就调这里。
 */
internal const val BACKGROUND_SCRIM_ALPHA = 0.8f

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
internal const val FALLBACK_EDGE = BackEventCompat.EDGE_LEFT

/**
 * 手势阶段（progress 0 → 1）遮罩应有的不透明度：从 [BACKGROUND_SCRIM_ALPHA] 缓降到它的一半。
 *
 * 只降一半是有意为之：手指抬起后 progress 就不动了，剩下的那一半交给飞出动画淡掉，
 * 才不会出现「飞出结束时遮罩还挂着、背景突然跳亮」。
 */
internal fun scrimAt(progress: Float) = BACKGROUND_SCRIM_ALPHA * (1f - progress * 0.5f)

/** 界面开始缩小后加在四角的圆角，跟着界面一起缩放 */
private val RevealCornerShape = RoundedCornerShape(Radius.XLarge)

/**
 * 预测性返回手势的实时状态。
 *
 * 写入方只有两个：[PredictiveBackHost] 里的返回回调（跟随系统给的手势进度），
 * 以及它启动的飞出/回弹动画。读取方是 [PredictiveBackScene] 的绘制阶段——
 * 所有字段都在 `graphicsLayer` 的 lambda 里读，因此每帧只重绘、不触发重组。
 */
@Stable
internal class PredictiveBackSceneState {

    /** 是否正在露出上一层：手势进行中为 true，松手飞出期间仍为 true，出栈复位后为 false */
    var revealing by mutableStateOf(false)

    /** 缩小进度，0 = 原样，1 = 缩小到 [MIN_SCALE] */
    var progress by mutableFloatStateOf(0f)

    /** 飞出进度，0 = 原位，1 = 完全移出屏幕 */
    var exitFraction by mutableFloatStateOf(0f)

    /** 锚点 Y 在内容高度中的比例（跟随手指） */
    var pivotYFraction by mutableFloatStateOf(0.5f)

    /** 手势起始边缘，决定锚点与飞出方向 */
    var swipeEdge by mutableIntStateOf(FALLBACK_EDGE)

    /**
     * 上一层界面黑色遮罩的不透明度。
     *
     * 不能直接用 `BACKGROUND_SCRIM_ALPHA * (1 - progress)` 现算：progress 只反映「手势进度」，
     * 而手指松手后 progress 可能停在 0.2~0.8 的中间值不再变化，此时若再按 progress 取值，
     * 遮罩就会一直停在半透明，直到动画结束的瞬间**突兀地亮一下**。
     * 所以这里用独立状态：手势阶段跟随 progress，飞出阶段与 [exitFraction] 一起渐变到 0。
     */
    var scrimAlpha by mutableFloatStateOf(0f)

    /** 一次性复位，所有写入都落在同一帧 */
    fun reset() {
        revealing = false
        progress = 0f
        exitFraction = 0f
        scrimAlpha = 0f
    }
}

/**
 * 预测性返回专用场景：可以在同一个场景里同时渲染「上一层」和「当前层」。
 *
 * 这是「露出上一级界面」能作为**真实 Composable** 实现的关键。Navigation 3 的
 * [Scene] 本来就允许一个场景里放多个 [NavEntry]（官方注释称之为 multi-pane），而
 * `NavDisplay` 只在场景切换时才用 `AnimatedContent` 同时渲染新旧两个场景；
 * 把两层塞进同一个场景，就等于让 `NavDisplay` 自己在正常渲染流程里把上一层画出来。
 *
 * 这样做带来了两个别处拿不到的好处：
 * 1. 上一层界面走的是同一套 `NavEntryDecorator`（SaveableStateHolder / ViewModelStore），
 *    所以它的滚动位置、输入框内容、ViewModel 数据与离开时完全一致，而不是一张可能过期的位图；
 * 2. 出栈那一刻，上一层会从本场景搬到「新的单层场景」里，而 [Scene] 的内容包裹在
 *    `SceneSetupNavEntryDecorator` 的 `movableContentOf` 槽位里——搬的是**同一份组合树**，
 *    既不会因为同一 contentKey 被组合两次而崩溃（`SaveableStateHolder` 的 key 唯一性约束），
 *    也不需要从头重组一遍（那会空屏一两百毫秒）。
 *
 * 只有 [entries] 长度为 2 时才是「露出手势」状态：此时
 * `entries[0]` 是上一层（铺满、压一层黑色遮罩），`entries[1]` 是当前层（缩小、飞出）。
 * 长度为 1 时就是普通场景，直接渲染唯一那一层，不做任何变换。
 */
internal class PredictiveBackScene<T : Any>(
    override val key: Any,
    override val entries: List<NavEntry<T>>,
    override val previousEntries: List<NavEntry<T>>,
    private val state: PredictiveBackSceneState,
) : Scene<T> {

    /**
     * 场景内容。
     *
     * 注意这里**不读任何非 stable 状态**（`entries` 在场景重建时才会变），
     * 手势过程中的缩放 / 位移 / 遮罩全部在 `graphicsLayer` 的 lambda 里读 [state]，
     * 于是每次手指移动只重绘、不重组。
     */
    override val content: @Composable () -> Unit = {
        val background = entries.getOrNull(entries.lastIndex - 1)
        val foreground = entries.last()

        if (background == null) {
            // 普通场景：只有一个界面，不需要任何额外的图层与遮罩
            foreground.Content()
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                // 底层：上一层界面 + 随返回进度褪去的黑色遮罩
                Box(modifier = Modifier.fillMaxSize()) {
                    background.Content()
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = state.scrimAlpha }
                            .background(Color.Black)
                    )
                }

                // 当前层：按手势进度缩小、松手后飞出
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val progress = state.progress
                            val exit = state.exitFraction
                            val scale = 1f - progress * (1f - MIN_SCALE)
                            scaleX = scale
                            scaleY = scale
                            translationX = if (state.swipeEdge == BackEventCompat.EDGE_LEFT) {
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
                    foreground.Content()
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
            previousEntries == other.previousEntries
    }

    override fun hashCode(): Int {
        return key.hashCode() * 31 + entries.hashCode() * 31 + previousEntries.hashCode() * 31
    }

    override fun toString(): String =
        "PredictiveBackScene(key=$key, entries=${entries.map { it.contentKey }})"
}

/**
 * 生成 [PredictiveBackScene] 的策略。
 *
 * 平时它就是「单层场景」，与 `SinglePaneSceneStrategy` 的行为一致；只有当
 * [PredictiveBackSceneState.revealing] 为 true（手势已经开始）时才把上一层一起纳入场景。
 *
 * 场景的 [Scene.key] 始终取栈顶界面的 `contentKey`，所以「露出上一层」不会让
 * `NavDisplay` 认为换了一个场景、也就不会播任何过渡动画——缩小、位移全是本场景自己画的。
 *
 * ### 策略实例为什么要在手势开始时换一个新的
 *
 * `rememberSceneState` 用 `remember(sceneStrategies.toList(), decoratedEntries)` 缓存场景，
 * 也就是说场景只在「策略列表变了」或「返回栈变了」时才会重算——而手势开始并不改变返回栈。
 * 于是让 [PredictiveBackHost] 用 `remember(state, state.revealing)` 创建策略：
 * 手势一开始就换一个**新的实例**，`remember` 的 key 随之变化，场景才会重算、
 * 上一层才会进入场景。换实例这件事本身就是「请重算场景」的信号。
 */
internal class PredictiveBackSceneStrategy<T : Any>(
    private val state: PredictiveBackSceneState,
) : SceneStrategy<T> {

    override fun SceneStrategyScope<T>.calculateScene(entries: List<NavEntry<T>>): Scene<T> {
        val visible = if (state.revealing && entries.size >= 2) {
            entries.takeLast(2)
        } else {
            entries.takeLast(1)
        }
        return PredictiveBackScene(
            key = entries.last().contentKey,
            entries = visible,
            previousEntries = entries.dropLast(1),
            state = state,
        )
    }
}
