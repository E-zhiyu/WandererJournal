package com.wanderer.journal.ui.navigation

import android.annotation.SuppressLint
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.navigation3.runtime.NavEntry

/**
 * 共享元素转场（`SharedTransitionLayout`）在这套导航里的接线。
 *
 * 常规用法是把 `NavDisplay` 包进 `SharedTransitionLayout`，然后从
 * `LocalNavAnimatedContentScope` 拿 `AnimatedVisibilityScope`——
 * 但本项目为了让「上一层常驻、不重建」，场景的 key 是常量，`NavDisplay` 内部的
 * `AnimatedContent` 因此从不播过渡，那一层也就永远停在「可见且已稳定」的状态：
 * 两个同名共享元素都算「目标」，框架无法判断谁该长成谁。
 *
 * 所以这里不借用 `NavDisplay` 的作用域，而是给每个需要参与共享元素的界面自建一条
 * 只提供播放进度的 `Transition`（见 [rememberSharedElementScope]），
 * 由界面自己决定「我现在是可见还是已经退场」。
 */

/**
 * 共享元素「展开 / 收起」的时长。
 *
 * 同时用于：共享元素自身的位置动画（[rememberSharedElementScope] 的过渡时长）
 * 与共享元素入场时这一层的淡入时长——两者必须一致，否则图像已经到位、背景还在淡。
 */
const val SHARED_ELEMENT_DURATION = 300

/**
 * 由 `SharedTransitionLayout` 提供的转场作用域。
 *
 * 不在 `SharedTransitionLayout` 里（例如 `@Preview`）时是 null，
 * 界面应当自行跳过共享元素修饰符。
 */
val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }

/**
 * `NavEntry.metadata` 的键：这个页面是以共享元素转场入场的。
 *
 * 有它时，场景不会让这一层从右侧滑入（那会和「图像从缩略图长到全屏」打架），
 * 而是让这一层淡入、把展开交给共享元素动画；同时下一层也不再向左让出 1/3。
 */
const val SHARED_ELEMENT_PUSH = "shared-element-push"

/** 这个界面是不是以共享元素转场入场的（由 [SHARED_ELEMENT_PUSH] 标记）。 */
internal fun NavEntry<*>.isSharedElementPush(): Boolean = metadata[SHARED_ELEMENT_PUSH] == true

/**
 * 「缩小归位」的落点：以共享元素入场的界面在退场时，整页收缩回出发时那个矩形。
 *
 * 出发的界面（例如媒体网格里的方格）在打开详情页时把自己的矩形记在这里，
 * [PredictiveBackScene] 在退场动画里据此把整页缩小、平移到这个矩形上，
 * 而不是像平时那样向手势对侧飞出屏幕。
 *
 * 生命周期跟着详情页走：详情页离开组合时清空，之后（回到列表、再退列表）
 * 一切照常走普通的预测性返回动画。
 */
object SharedElementReturn {

    /** 落点矩形（窗口 / 根坐标）；null = 当前没有需要「归位」的界面 */
    var bounds: Rect? by mutableStateOf(null)

    /**
     * 内容（图片）的宽高比；<= 0 表示未知。
     *
     * 归位的终点要和落点处缩略图的观感一致（缩略图是 `ContentScale.Crop`）：
     * 只有知道图片比例，才能算出「缩小到多少时图片刚好铺满那一格」，
     * 否则最后一帧会和缩略图对不上，出栈时跳一下。
     */
    var aspect: Float by mutableFloatStateOf(0f)

    /** 清空落点，回到普通的退场动画 */
    fun clear() {
        bounds = null
        aspect = 0f
    }
}

/**
 * 只提供播放进度的 [AnimatedVisibilityScope]。
 *
 * `sharedBounds`（以及它带来的 `resizeMode` 缩放）必须挂在一个 [AnimatedVisibilityScope] 上，
 * 由那条过渡决定共享元素从哪一刻开始动、动多久；而本项目的页面由场景自己组合，
 * 外面没有 `AnimatedVisibility` 包着。这里直接用 [updateTransition] 造一条**只有状态、
 * 没有视觉效果**的过渡：不透明度、位移一概不动，只负责给共享元素的 bounds 动画计时。
 *
 * @param visible 这个共享元素此刻是否「在场」。由 false 变 true 表示它正入场
 *   （bounds 会从同 key 的上一次位置动到当前位置），反之表示退场。
 * @param animateOnFirstComposition 首次组合时是否播一次入场。
 *   列表里的缩略图一开始就在场（false），全屏大图则是「一出现就要从缩略图长出来」（true）。
 */
@SuppressLint("UnusedTransitionTargetStateParameter")
@Composable
fun rememberSharedElementScope(
    visible: Boolean = true,
    animateOnFirstComposition: Boolean = false,
): AnimatedVisibilityScope {
    val target = if (visible) EnterExitState.Visible else EnterExitState.PostExit
    val transitionState = remember {
        MutableTransitionState(
            if (animateOnFirstComposition) EnterExitState.PreEnter else target
        )
    }
    transitionState.targetState = target

    val transition = rememberTransition(
        transitionState = transitionState,
        label = "shared-element"
    )
    // Transition 的时长是由它的子动画决定的。这条过渡上只有共享元素自己的 bounds 动画
    // （由 `sharedBounds` 后挂上来），没有子动画时整段过渡会被压缩到一两帧里跑完——
    // 所以挂一个只有时长意义的哑子动画，把过渡时长钉在 [SHARED_ELEMENT_DURATION]。
    transition.animateFloat(
        transitionSpec = { tween(SHARED_ELEMENT_DURATION) },
        label = "shared-element-duration",
    ) { 0f }
    return remember(transition) { FixedVisibilityScope(transition) }
}

/**
 * 只有 [AnimatedVisibilityScope.transition] 有意义的作用域。
 *
 * [AnimatedVisibilityScope.animateEnterExit] 保持接口默认实现（什么都不做）：
 * 共享元素的进/出场完全由 bounds 动画表达，不需要额外的淡入淡出。
 */
private class FixedVisibilityScope(
    override val transition: Transition<EnterExitState>,
) : AnimatedVisibilityScope
